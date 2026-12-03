package com.mego.ai.service;



import com.mego.ai.consumer.*;
import com.mego.ai.repository.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import com.mego.ai.client.*;
import com.mego.ai.config.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chia dữ liệu của mỗi khách sạn thành đúng 4 chunk ngữ nghĩa độc lập:
 * 1. HOTEL_PROFILE
 * 2. AMENITIES_AND_SERVICES
 * 3. ROOM_CATALOG (chỉ chứa thông tin tĩnh của hạng phòng, KHÔNG chứa tồn kho/giá theo ngày biến động)
 * 4. HOTEL_POLICIES
 */
@Component
public class HotelChunkBuilder {

    public static final String CHUNK_HOTEL_PROFILE = "HOTEL_PROFILE";
    public static final String CHUNK_AMENITIES_AND_SERVICES = "AMENITIES_AND_SERVICES";
    public static final String CHUNK_ROOM_CATALOG = "ROOM_CATALOG";
    public static final String CHUNK_HOTEL_POLICIES = "HOTEL_POLICIES";

    public record HotelChunkPayload(
            Long hotelId,
            String chunkType,
            String contentText,
            String contentHash,
            String hotelName,
            String hotelSlug,
            String city,
            int starRating,
            BigDecimal minPrice
    ) {}

    /**
     * Chia thông tin của một khách sạn thành 4 phần (chunk) ngữ nghĩa riêng biệt kèm mã băm SHA-256.
     */
    public Map<String, HotelChunkPayload> buildFourChunks(CoreHotelDto hotel) {
        if (hotel == null || hotel.getId() == null) {
            return Map.of();
        }

        BigDecimal minPrice = resolveMinPrice(hotel.getRooms());
        String city = hotel.getDestinationName() != null ? hotel.getDestinationName() : "Đà Nẵng";

        Map<String, HotelChunkPayload> chunks = new LinkedHashMap<>();

        String profileText = buildProfileChunk(hotel);
        chunks.put(CHUNK_HOTEL_PROFILE, toPayload(hotel, CHUNK_HOTEL_PROFILE, profileText, city, minPrice));

        String amenitiesText = buildAmenitiesChunk(hotel);
        chunks.put(CHUNK_AMENITIES_AND_SERVICES, toPayload(hotel, CHUNK_AMENITIES_AND_SERVICES, amenitiesText, city, minPrice));

        String roomCatalogText = buildRoomCatalogChunk(hotel);
        chunks.put(CHUNK_ROOM_CATALOG, toPayload(hotel, CHUNK_ROOM_CATALOG, roomCatalogText, city, minPrice));

        String policiesText = buildPoliciesChunk(hotel);
        chunks.put(CHUNK_HOTEL_POLICIES, toPayload(hotel, CHUNK_HOTEL_POLICIES, policiesText, city, minPrice));

        return chunks;
    }

    /**
     * Đóng gói nội dung văn bản của một chunk cùng metadata khách sạn và mã băm SHA-256 vào HotelChunkPayload.
     */
    private HotelChunkPayload toPayload(
            CoreHotelDto hotel,
            String chunkType,
            String text,
            String city,
            BigDecimal minPrice
    ) {
        String safeText = (text != null) ? text.trim() : "";
        return new HotelChunkPayload(
                hotel.getId(),
                chunkType,
                safeText,
                GeminiEmbeddingClient.computeSha256(safeText),
                hotel.getName(),
                hotel.getSlug(),
                city,
                hotel.getStarRating() > 0 ? hotel.getStarRating() : 5,
                minPrice
        );
    }

    /**
     * Tìm mức giá cơ bản thấp nhất trong danh sách các hạng phòng của khách sạn.
     */
    private BigDecimal resolveMinPrice(List<CoreHotelDto.CoreRoomDto> rooms) {
        if (rooms == null || rooms.isEmpty()) {
            return BigDecimal.valueOf(1450000);
        }
        return rooms.stream()
                .map(CoreHotelDto.CoreRoomDto::getBasePrice)
                .filter(p -> p != null && p.compareTo(BigDecimal.ZERO) > 0)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.valueOf(1450000));
    }

    /**
     * Xây dựng nội dung văn bản cho chunk hồ sơ tổng quan khách sạn (tên, hạng sao, điểm đến, địa chỉ, mô tả).
     */
    public String buildProfileChunk(CoreHotelDto hotel) {
        StringBuilder sb = new StringBuilder();
        sb.append("Khách sạn: ").append(hotel.getName()).append(". ");
        sb.append("Tiêu chuẩn: ").append(hotel.getStarRating()).append(" sao. ");

        if (hotel.getDestinationName() != null && !hotel.getDestinationName().isBlank()) {
            sb.append("Điểm đến: ").append(hotel.getDestinationName());
            if (hotel.getProvince() != null && !hotel.getProvince().isBlank()) {
                sb.append(", tỉnh/thành ").append(hotel.getProvince());
            }
            sb.append(". ");
        }

        if (hotel.getAddress() != null && !hotel.getAddress().isBlank()) {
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

    /**
     * Xây dựng nội dung văn bản cho chunk danh sách tiện nghi và dịch vụ của khách sạn.
     */
    public String buildAmenitiesChunk(CoreHotelDto hotel) {
        List<String> amenities = hotel.getAmenities();
        if (amenities == null || amenities.isEmpty()) {
            return "Tiện nghi và dịch vụ tại " + hotel.getName()
                    + " bao gồm: Hồ bơi vô cực, Ăn sáng buffet, Wi-Fi tốc độ cao, Spa & Gym, Đưa đón sân bay.";
        }
        return "Tiện nghi và dịch vụ tại " + hotel.getName() + " bao gồm: " + String.join(", ", amenities) + ".";
    }

    /**
     * Xây dựng nội dung văn bản cho chunk danh mục các loại phòng tĩnh (diện tích, giường, sức chứa).
     */
    public String buildRoomCatalogChunk(CoreHotelDto hotel) {
        StringBuilder sb = new StringBuilder();
        sb.append("Danh mục các loại phòng tại ").append(hotel.getName()).append(": ");

        List<CoreHotelDto.CoreRoomDto> rooms = hotel.getRooms();
        if (rooms == null || rooms.isEmpty()) {
            sb.append("Đầy đủ các hạng phòng tiêu chuẩn Deluxe, Suite và Villa nghỉ dưỡng.");
            return sb.toString().trim();
        }

        for (CoreHotelDto.CoreRoomDto room : rooms) {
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
                sb.append(". Mã/Mô tả: ").append(cleanDesc.trim());
            }
            sb.append(". ");
        }

        return sb.toString().trim();
    }

    /**
     * Xây dựng nội dung văn bản cho chunk chính sách lưu trú (giờ nhận/trả phòng, hủy miễn phí, trẻ em, thú cưng).
     */
    public String buildPoliciesChunk(CoreHotelDto hotel) {
        StringBuilder sb = new StringBuilder();
        sb.append("Chính sách khách sạn ").append(hotel.getName()).append(": ");

        if (hotel.getCheckInTime() != null && !hotel.getCheckInTime().isBlank()) {
            sb.append("Nhận phòng từ ").append(hotel.getCheckInTime()).append(". ");
        }
        if (hotel.getCheckOutTime() != null && !hotel.getCheckOutTime().isBlank()) {
            sb.append("Trả phòng trước ").append(hotel.getCheckOutTime()).append(". ");
        }
        if (hotel.getFreeCancelHours() != null && hotel.getFreeCancelHours() > 0) {
            sb.append("Hủy phòng miễn phí trước ").append(hotel.getFreeCancelHours()).append(" giờ. ");
        }
        if (hotel.getChildPolicy() != null && !hotel.getChildPolicy().isBlank()) {
            sb.append("Chính sách trẻ em: ").append(hotel.getChildPolicy()).append(". ");
        }
        if (hotel.getPetPolicy() != null && !hotel.getPetPolicy().isBlank()) {
            sb.append("Chính sách thú cưng: ").append(hotel.getPetPolicy()).append(". ");
        }

        return sb.toString().trim();
    }
}

