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

    public void setBackfillThrottleMs(long backfillThrottleMs) {
        this.backfillThrottleMs = backfillThrottleMs;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartupBackfillIfEmpty() {
        if (!backfillOnStartup) {
            return;
        }
        try {
            long existingCount = pgHotelVectorDao.count();
            if (existingCount == 0) {
                log.info("[HotelVectorSyncService] Bảng `hotel_vector_chunks` trống, tiến hành backfill có throttle từ core-business-service...");
                int synced = backfillAllHotelsFromCore();
                log.info("[HotelVectorSyncService] Backfill khởi động hoàn tất: {} khách sạn.", synced);
            } else {
                log.info("[HotelVectorSyncService] PostgreSQL pgvector sẵn sàng với {} vector chunks.", existingCount);
            }
        } catch (Exception ex) {
            log.warn("[HotelVectorSyncService] Không thể chạy backfill lúc khởi động (sẽ đồng bộ qua sự kiện hoặc API): {}", ex.getMessage());
        }
    }

    /**
     * Backfill toàn bộ khách sạn đang hoạt động từ `core-business-service` có Throttle chống Rate Limit Gemini.
     */
    public int backfillAllHotelsFromCore() {
        List<CoreHotelDto> hotels = coreBusinessClient.fetchAllHotels();
        if (hotels.isEmpty()) {
            log.warn("[HotelVectorSyncService] Không lấy được khách sạn nào từ Core để backfill.");
            return 0;
        }

        int syncedHotels = 0;
        for (CoreHotelDto hotel : hotels) {
            try {
                int embeddedChunks = syncHotelDto(hotel, true);
                syncedHotels++;
                log.debug("[HotelVectorSyncService] Đã đồng bộ hotelId={} ({} chunks mới gọi embedding)", hotel.getId(), embeddedChunks);
            } catch (Exception ex) {
                log.error("[HotelVectorSyncService] Lỗi backfill hotelId={}: {}", hotel.getId(), ex.getMessage());
            }
        }
        log.info("[HotelVectorSyncService] Đã backfill thành công {}/{} khách sạn vào PostgreSQL pgvector.",
                syncedHotels, hotels.size());
        return syncedHotels;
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

    private void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}

