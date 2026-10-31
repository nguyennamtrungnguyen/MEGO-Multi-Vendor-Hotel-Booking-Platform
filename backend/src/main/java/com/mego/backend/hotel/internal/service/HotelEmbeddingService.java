package com.mego.backend.hotel.internal.service;

import com.mego.backend.hotel.HotelChangedEvent;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.*;
import com.mego.backend.hotel.internal.repository.HotelEmbeddingDao;
import com.mego.backend.hotel.internal.repository.HotelPolicyRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ lập chỉ mục Vector Embedding cho khách sạn vào bảng MariaDB `hotel_embeddings`.
 * Hỗ trợ phân đoạn tài liệu (Document Chunking: Profile, Policies, Amenities, Room Catalog)
 * và tối ưu chi phí AI nhờ kiểm tra Content Hash SHA-256 trước khi gọi Gemini API.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HotelEmbeddingService {

    public static final String DOC_TYPE_PROFILE = "HOTEL_PROFILE";
    public static final String DOC_TYPE_POLICIES = "HOTEL_POLICIES";
    public static final String DOC_TYPE_AMENITIES = "HOTEL_AMENITIES";
    public static final String DOC_TYPE_ROOM_CATALOG = "ROOM_CATALOG";

    private final HotelRepository hotelRepository;
    private final HotelPolicyRepository policyRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final EmbeddingService embeddingService;
    private final HotelEmbeddingDao hotelEmbeddingDao;

    /**
     * Khởi động: Kiểm tra bảng `hotel_embeddings` và tự động đánh chỉ mục nếu chưa có dữ liệu.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            hotelEmbeddingDao.ensureTableExists();
            long count = hotelEmbeddingDao.count();
            if (count == 0 && hotelRepository.count() > 0) {
                log.info("[HotelEmbeddingService] Bảng `hotel_embeddings` rỗng, bắt đầu đánh chỉ mục Vector toàn bộ khách sạn...");
                indexAllHotels();
            } else {
                log.info("[HotelEmbeddingService] MariaDB Vector Database sẵn sàng với {} vector chunks.", count);
            }
        } catch (Exception ex) {
            log.warn("[HotelEmbeddingService] Khởi tạo startup: {}", ex.getMessage());
        }
    }

    /**
     * Lắng nghe sự kiện thay đổi dữ liệu khách sạn bất đồng bộ sau khi Transaction hoàn tất.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleHotelChanged(HotelChangedEvent event) {
        if (event == null || event.hotelId() == null) return;
        log.info("[HotelEmbeddingService] Nhận sự kiện thay đổi khách sạn: id={}, type={}", event.hotelId(), event.type());

        try {
            if (event.type() == HotelChangedEvent.ChangeType.DELETED) {
                hotelEmbeddingDao.deleteByHotelId(event.hotelId());
                log.info("[HotelEmbeddingService] Đã xóa embeddings của khách sạn {}", event.hotelId());
            } else {
                indexSingleHotel(event.hotelId());
            }
        } catch (Exception ex) {
            log.error("[HotelEmbeddingService] Xử lý sự kiện khách sạn {} thất bại: {}", event.hotelId(), ex.getMessage());
        }
    }

    /**
     * Lập chỉ mục Vector cho tất cả khách sạn đang hoạt động và đã được phê duyệt.
     */
    @Transactional(readOnly = true)
    public int indexAllHotels() {
        List<Hotel> hotels = hotelRepository.findAllActiveByStatusWithDetails(ApprovalStatus.APPROVED);
        int totalIndexed = 0;

        for (Hotel hotel : hotels) {
            try {
                indexHotelInstance(hotel);
                totalIndexed++;
            } catch (Exception ex) {
                log.error("[HotelEmbeddingService] Lỗi đánh chỉ mục khách sạn {}: {}", hotel.getName(), ex.getMessage());
            }
        }
        log.info("[HotelEmbeddingService] Hoàn tất đánh chỉ mục cho {}/{} khách sạn.", totalIndexed, hotels.size());
        return totalIndexed;
    }

    /**
     * Lập chỉ mục Vector cho 1 khách sạn cụ thể theo từng Chunk tài liệu độc lập.
     */
    @Transactional(readOnly = true)
    public void indexSingleHotel(Long hotelId) {
        Hotel hotel = hotelRepository.findByIdWithDetails(hotelId).orElse(null);
        if (hotel == null) {
            hotelEmbeddingDao.deleteByHotelId(hotelId);
            return;
        }

        if (!hotel.isActive() || hotel.getApprovalStatus() != ApprovalStatus.APPROVED) {
            // Khách sạn ngừng hoạt động hoặc chưa duyệt -> xóa embeddings khỏi tìm kiếm công khai
            hotelEmbeddingDao.deleteByHotelId(hotelId);
            return;
        }

        indexHotelInstance(hotel);
    }

    private void indexHotelInstance(Hotel hotel) {
        Long hotelId = hotel.getId();
        HotelPolicy policy = policyRepository.findByHotelId(hotelId).orElse(null);
        List<RoomType> rooms = roomTypeRepository.findByHotelId(hotelId);

        // Chunk 1: Hồ sơ tổng quan (Profile)
        String profileText = buildProfileChunk(hotel);
        indexChunk(hotelId, DOC_TYPE_PROFILE, profileText);

        // Chunk 2: Chính sách (Policies)
        if (policy != null) {
            String policyText = buildPoliciesChunk(hotel, policy);
            indexChunk(hotelId, DOC_TYPE_POLICIES, policyText);
        }

        // Chunk 3: Tiện nghi & Dịch vụ (Amenities)
        String amenitiesText = buildAmenitiesChunk(hotel);
        if (!amenitiesText.isBlank()) {
            indexChunk(hotelId, DOC_TYPE_AMENITIES, amenitiesText);
        }

        // Chunk 4: Danh mục phòng (Room Catalog - Thông tin tĩnh, không chứa tồn kho biến động)
        if (rooms != null && !rooms.isEmpty()) {
            String roomText = buildRoomCatalogChunk(hotel, rooms);
            indexChunk(hotelId, DOC_TYPE_ROOM_CATALOG, roomText);
        }
    }

    /**
     * Đánh chỉ mục 1 chunk nội dung cụ thể:
     * - Kiểm tra Content Hash, nếu nội dung chưa đổi thì BỎ QUA không gọi Gemini API.
     * - Nếu có thay đổi hoặc mới, tạo embedding và lưu vào MariaDB.
     */
    private void indexChunk(Long hotelId, String docType, String content) {
        if (content == null || content.isBlank()) return;

        String contentHash = GeminiEmbeddingService.computeSha256(content);
        Optional<String> existingHash = hotelEmbeddingDao.findContentHash(hotelId, docType);

        if (existingHash.isPresent() && existingHash.get().equals(contentHash)) {
            log.debug("[HotelEmbeddingService] Chunk {} của hotel {} không thay đổi, bỏ qua sinh vector.", docType, hotelId);
            return;
        }

        log.info("[HotelEmbeddingService] Đang tạo vector cho hotelId={}, chunk={}", hotelId, docType);
        List<Double> vector = embeddingService.embedText(content);

        if (!embeddingService.validateDimensions(vector)) {
            log.warn("[HotelEmbeddingService] Kích thước vector không hợp lệ ({}), bỏ qua chunk {}", vector.size(), docType);
            return;
        }

        hotelEmbeddingDao.upsertEmbedding(
                hotelId,
                docType,
                content,
                vector,
                embeddingService.getModelName(),
                embeddingService.getDimensions(),
                contentHash
        );
    }

    // ─── Xây dựng các Chunk nội dung đặc trưng ──────────────────────────────

    private String buildProfileChunk(Hotel hotel) {
        StringBuilder sb = new StringBuilder();
        sb.append("Khách sạn: ").append(hotel.getName()).append(". ");
        sb.append("Tiêu chuẩn: ").append(hotel.getStarRating()).append(" sao. ");

        if (hotel.getDestination() != null) {
            sb.append("Điểm đến: ").append(hotel.getDestination().getName());
            if (hotel.getDestination().getProvince() != null) {
                sb.append(", tỉnh/thành ").append(hotel.getDestination().getProvince());
            }
            sb.append(". ");
        }

        if (hotel.getAddress() != null) {
            sb.append("Địa chỉ: ").append(hotel.getAddress()).append(". ");
        }

        if (hotel.getDistanceToCenterKm() != null) {
            sb.append("Cách trung tâm khoảng ").append(hotel.getDistanceToCenterKm()).append(" km. ");
        }

        if (hotel.getDescription() != null && !hotel.getDescription().isBlank()) {
            sb.append("Giới thiệu: ").append(hotel.getDescription());
        }

        return sb.toString().trim();
    }

    private String buildPoliciesChunk(Hotel hotel, HotelPolicy policy) {
        StringBuilder sb = new StringBuilder();
        sb.append("Chính sách khách sạn ").append(hotel.getName()).append(": ");

        if (policy.getCheckInFrom() != null) {
            sb.append("Nhận phòng từ ").append(policy.getCheckInFrom()).append(". ");
        }
        if (policy.getCheckOutUntil() != null) {
            sb.append("Trả phòng trước ").append(policy.getCheckOutUntil()).append(". ");
        }

        if (policy.getFreeCancelBeforeHours() > 0) {
            sb.append("Hủy phòng miễn phí trước ").append(policy.getFreeCancelBeforeHours()).append(" giờ. ");
        }

        if (policy.getChildPolicy() != null && !policy.getChildPolicy().isBlank()) {
            sb.append("Chính sách trẻ em: ").append(policy.getChildPolicy()).append(". ");
        }

        if (policy.getPetPolicy() != null && !policy.getPetPolicy().isBlank()) {
            sb.append("Chính sách thú cưng: ").append(policy.getPetPolicy()).append(". ");
        }

        if (policy.getOtherRules() != null && !policy.getOtherRules().isBlank()) {
            sb.append("Quy định khác: ").append(policy.getOtherRules());
        }

        return sb.toString().trim();
    }

    private String buildAmenitiesChunk(Hotel hotel) {
        if (hotel.getAmenities() == null || hotel.getAmenities().isEmpty()) {
            return "";
        }
        String amenityNames = hotel.getAmenities().stream()
                .map(Amenity::getName)
                .collect(Collectors.joining(", "));

        return "Tiện nghi và dịch vụ tại " + hotel.getName() + " bao gồm: " + amenityNames + ".";
    }

    private String buildRoomCatalogChunk(Hotel hotel, List<RoomType> rooms) {
        StringBuilder sb = new StringBuilder();
        sb.append("Danh mục các loại phòng tại ").append(hotel.getName()).append(": ");

        for (RoomType room : rooms) {
            if (!room.isActive()) continue;
            sb.append("- Hạng phòng ").append(room.getName()).append(": ");
            if (room.getBedType() != null) sb.append(room.getBedType()).append(", ");
            if (room.getAreaM2() != null) sb.append(room.getAreaM2()).append(" m², ");
            sb.append("sức chứa tối đa ").append(room.getMaxAdults()).append(" người lớn");
            if (room.getMaxChildren() > 0) {
                sb.append(" và ").append(room.getMaxChildren()).append(" trẻ em");
            }
            if (room.getDescription() != null && !room.getDescription().isBlank()) {
                String cleanDesc = room.getDescription().contains("|")
                        ? room.getDescription().split("\\|", 2)[0]
                        : room.getDescription();
                sb.append(". Mô tả: ").append(cleanDesc.trim());
            }
            sb.append(". ");
        }

        return sb.toString().trim();
    }
}
