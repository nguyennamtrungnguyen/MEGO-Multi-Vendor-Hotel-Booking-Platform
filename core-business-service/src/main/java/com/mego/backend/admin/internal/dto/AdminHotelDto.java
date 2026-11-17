package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminHotelDto {
    private String id;
    private String code;
    private String name;
    private String slug;
    private String propertyType; // hotel, resort, villa, apartment, homestay
    private int starRating;
    private String category;
    private String destinationName;
    private String province;
    private String address;
    private Double distanceToCenterKm;
    private Double latitude;
    private Double longitude;
    private String description;
    private String submittedAt;

    // Partner info
    private String partnerId;
    private String partnerCode;
    private String partnerName; // Tên đơn vị kinh doanh
    private String repName;     // Người đại diện
    private String partnerEmail;
    private String partnerPhone;
    private String taxCode;
    private String bankName;
    private String bankAccount;
    private String partnerStatus;

    // Rooms summary & detail
    private int roomTypesCount;
    private int totalKeys;
    private List<RoomTypeSummary> roomTypes;

    // Status: PENDING, APPROVED, NEEDS_REVISION, REJECTED (tương thích live / pending_review / suspended)
    private String status;
    private String approvalStatus; // PENDING, APPROVED, NEEDS_REVISION, REJECTED
    private String statusLabel;
    private String statusBadgeColor;
    private String rejectReason;
    private boolean active;

    // Images
    private String heroImage;
    private String foyerImage;
    private String roomImage;
    private List<ImageItem> images;

    // Amenities
    private List<AmenityItem> amenities;

    // Policy
    private PolicyInfo policy;

    // Legal documents (từ PartnerProfile / PartnerApplication)
    private List<LegalDocItem> documents;

    // Audit / Review timeline
    private List<HistoryItem> history;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RoomTypeSummary {
        private String id;
        private String name;
        private double areaM2;
        private int maxAdults;
        private int maxChildren;
        private String bedType;
        private double basePrice;
        private int totalRooms;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ImageItem {
        private String id;
        private String url;
        private String caption;
        private String category; // Ảnh đại diện, Bên ngoài, Sảnh lễ tân, Phòng nghỉ, Nhà hàng, Hồ bơi & Tiện ích
        private boolean primary;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AmenityItem {
        private String id;
        private String name;
        private String category; // Tiện nghi chung, Ăn uống, Giải trí, Thể thao & Sức khỏe, Dịch vụ lễ tân
        private String icon;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PolicyInfo {
        private String checkInFrom;
        private String checkInUntil;
        private String checkOutUntil;
        private int freeCancelBeforeHours;
        private double cancellationFeePercent;
        private boolean refundable;
        private boolean allowPayAtHotel;
        private boolean requireManualCancelApproval;
        private String childPolicy;
        private String petPolicy;
        private String otherRules;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class LegalDocItem {
        private String id;
        private String title;
        private String docType;
        private String filename;
        private String fileFormat;
        private String size;
        private String uploadedAt;
        private String url;
        private String verifyStatus; // unchecked, valid, invalid, need_revision
        private String adminNote;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class HistoryItem {
        private String id;
        private String timestamp;
        private String actor;
        private String action;
        private String fromStatus;
        private String toStatus;
        private String note;
        private String badgeType; // info, success, warning, danger
    }
}
