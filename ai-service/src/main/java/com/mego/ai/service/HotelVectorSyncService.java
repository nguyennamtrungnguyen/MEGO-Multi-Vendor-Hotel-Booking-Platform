package com.mego.ai.service;



import com.mego.ai.consumer.*;
import com.mego.ai.repository.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import com.mego.ai.client.*;
import com.mego.ai.config.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Dịch vụ đồng bộ và Backfill Vector Embeddings cho khách sạn trên PostgreSQL pgvector.
 * - Chia mỗi khách sạn thành 4 chunk: `HOTEL_PROFILE`, `AMENITIES_AND_SERVICES`, `ROOM_CATALOG`, `HOTEL_POLICIES`.
 * - So sánh mã băm SHA-256 `contentHash` để KHÔNG gọi lại Gemini Embedding API nếu nội dung chunk không thay đổi.
 * - Job Backfill có cơ chế Throttle (`ai.embedding.backfill-throttle-ms`) để tránh vượt quá Rate Limit của Gemini.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HotelVectorSyncService {

    private final CoreBusinessClient coreBusinessClient;
    private final HotelChunkBuilder hotelChunkBuilder;
    private final GeminiEmbeddingClient geminiEmbeddingClient;
    private final PgHotelVectorDao pgHotelVectorDao;

    @Value("${ai.embedding.backfill-throttle-ms:250}")
    private long backfillThrottleMs = 250;

    @Value("${ai.embedding.backfill-on-startup:true}")
    private boolean backfillOnStartup = true;

    /**
     * Cập nhật thời gian nghỉ (throttle) giữa các lần gọi API nhúng để kiểm soát giới hạn tần suất (Rate Limit).
     */
    public void setBackfillThrottleMs(long backfillThrottleMs) {
        this.backfillThrottleMs = backfillThrottleMs;
    }

    /**
     * Tự động kiểm tra và đồng bộ ngầm dữ liệu vector khách sạn ngay khi ứng dụng khởi động xong nếu bảng trống hoặc lệch dữ liệu.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartupBackfillIfEmpty() {
        if (!backfillOnStartup) {
            return;
        }
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                long existingCount = pgHotelVectorDao.count();
                if (existingCount == 0) {
                    log.info("[HotelVectorSyncService] Bảng `hotel_vector_chunks` trống, tiến hành backfill từ core-business-service...");
                    int synced = backfillAllHotelsFromCore();
                    log.info("[HotelVectorSyncService] Backfill khởi động hoàn tất: {} khách sạn.", synced);
                    return;
                }

                // Kiểm tra xem dữ liệu trong pgvector có bị lệch với danh sách khách sạn thực tế trong MariaDB không
                List<CoreHotelDto> coreHotels = coreBusinessClient.fetchAllHotels();
                if (!coreHotels.isEmpty()) {
                    Map<Long, String> storedSlugMap = pgHotelVectorDao.findHotelSlugMap();
                    boolean outOfSync = storedSlugMap.size() != coreHotels.size();
                    if (!outOfSync) {
                        for (CoreHotelDto h : coreHotels) {
                            String storedSlug = storedSlugMap.get(h.getId());
                            if (storedSlug == null || (h.getSlug() != null && !h.getSlug().equals(storedSlug))) {
                                outOfSync = true;
                                break;
                            }
                        }
                    }
                    if (outOfSync) {
                        log.info("[HotelVectorSyncService] Phát hiện dữ liệu pgvector ({} KS) chưa khớp với Core MariaDB ({} KS), tự động đồng bộ lại...",
                                storedSlugMap.size(), coreHotels.size());
                        int synced = syncHotelListBatch(coreHotels);
                        log.info("[HotelVectorSyncService] Đã đồng bộ lại thành công {} khách sạn với MariaDB.", synced);
                        return;
                    }
                }
                log.info("[HotelVectorSyncService] PostgreSQL pgvector sẵn sàng với {} vector chunks.", existingCount);
            } catch (Exception ex) {
                log.warn("[HotelVectorSyncService] Không thể chạy kiểm tra đồng bộ lúc khởi động: {}", ex.getMessage());
            }
        });
    }

    /**
     * Backfill toàn bộ khách sạn đang hoạt động từ `core-business-service` bằng Batch Embedding tốc độ cao
     * và tự động dọn dẹp các vector cũ không còn trong Core.
     */
    public int backfillAllHotelsFromCore() {
        List<CoreHotelDto> hotels = coreBusinessClient.fetchAllHotels();
        if (hotels.isEmpty()) {
            log.warn("[HotelVectorSyncService] Không lấy được khách sạn nào từ Core để backfill.");
            return 0;
        }
        return syncHotelListBatch(hotels);
    }

    /**
     * Gom lô các chunk có nội dung thay đổi (khác SHA-256), gọi Batch Embedding một lần và dọn dẹp các khách sạn cũ đã xóa.
     */
    private int syncHotelListBatch(List<CoreHotelDto> hotels) {
        java.util.Set<Long> activeIds = new java.util.HashSet<>();
        List<HotelChunkBuilder.HotelChunkPayload> pendingPayloads = new java.util.ArrayList<>();

        for (CoreHotelDto hotel : hotels) {
            if (hotel.getId() != null) {
                activeIds.add(hotel.getId());
            }
            Map<String, HotelChunkBuilder.HotelChunkPayload> chunks = hotelChunkBuilder.buildFourChunks(hotel);
            for (HotelChunkBuilder.HotelChunkPayload chunk : chunks.values()) {
                Optional<String> existingHash = pgHotelVectorDao.findContentHash(chunk.hotelId(), chunk.chunkType());
                if (existingHash.isPresent() && existingHash.get().equals(chunk.contentHash())) {
                    continue;
                }
                pendingPayloads.add(chunk);
            }
        }

        if (!pendingPayloads.isEmpty()) {
            List<String> textsToEmbed = pendingPayloads.stream()
                    .map(HotelChunkBuilder.HotelChunkPayload::contentText)
                    .toList();
            List<List<Double>> vectors = geminiEmbeddingClient.embedDocumentsBatch(textsToEmbed);
            for (int i = 0; i < pendingPayloads.size() && i < vectors.size(); i++) {
                List<Double> vec = vectors.get(i);
                if (geminiEmbeddingClient.validateDimensions(vec)) {
                    pgHotelVectorDao.upsertChunk(pendingPayloads.get(i), vec);
                }
            }
        }

        int pruned = pgHotelVectorDao.deleteStaleHotelsNotIn(activeIds);
        log.info("[HotelVectorSyncService] Đồng bộ hoàn tất {} khách sạn ({} chunks nhúng mới, xóa {} khách sạn cũ).",
                hotels.size(), pendingPayloads.size(), pruned);
        return hotels.size();
    }

    /**
     * Đồng bộ 1 khách sạn theo ID (khi nhận sự kiện `HOTEL_CHANGED` từ RabbitMQ).
     */
    public void syncHotelByIdFromCore(Long hotelId, String changeType) {
        if (hotelId == null) return;

        if ("DELETED".equalsIgnoreCase(changeType)) {
            pgHotelVectorDao.deleteByHotelId(hotelId);
            log.info("[HotelVectorSyncService] Đã xóa 4 vector chunks của khách sạn bị xóa hotelId={}", hotelId);
            return;
        }

        Optional<CoreHotelDto> hotelOpt = coreBusinessClient.fetchHotelById(hotelId);
        if (hotelOpt.isEmpty()) {
            // Khách sạn không còn active hoặc chưa được APPROVED -> xóa khỏi vector index công khai
            pgHotelVectorDao.deleteByHotelId(hotelId);
            log.info("[HotelVectorSyncService] Khách sạn hotelId={} không còn khả dụng trên Core, đã xóa khỏi pgvector.", hotelId);
            return;
        }

        syncHotelDto(hotelOpt.get(), false);
    }

    /**
     * Đánh chỉ mục 4 chunk cho 1 khách sạn, trả về số chunk thực sự phải gọi Gemini Embedding API.
     */
    public int syncHotelDto(CoreHotelDto hotel, boolean applyThrottle) {
        Map<String, HotelChunkBuilder.HotelChunkPayload> chunks = hotelChunkBuilder.buildFourChunks(hotel);
        int newlyEmbeddedCount = 0;

        for (HotelChunkBuilder.HotelChunkPayload chunk : chunks.values()) {
            Optional<String> existingHash = pgHotelVectorDao.findContentHash(chunk.hotelId(), chunk.chunkType());
            if (existingHash.isPresent() && existingHash.get().equals(chunk.contentHash())) {
                log.debug("[HotelVectorSyncService] Bỏ qua chunk {} của hotelId={} vì SHA-256 contentHash không đổi.",
                        chunk.chunkType(), chunk.hotelId());
                continue;
            }

            if (applyThrottle && backfillThrottleMs > 0 && newlyEmbeddedCount > 0) {
                sleepQuietly(backfillThrottleMs);
            }

            List<Double> vector = geminiEmbeddingClient.embedDocument(chunk.contentText());
            if (geminiEmbeddingClient.validateDimensions(vector)) {
                pgHotelVectorDao.upsertChunk(chunk, vector);
                newlyEmbeddedCount++;
            }
        }

        if (applyThrottle && backfillThrottleMs > 0 && newlyEmbeddedCount > 0) {
            sleepQuietly(backfillThrottleMs);
        }

        return newlyEmbeddedCount;
    }

    /**
     * Tạm dừng luồng hiện tại trong khoảng mili-giây chỉ định mà không ném ngoại lệ kiểm tra.
     */
    private void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}

