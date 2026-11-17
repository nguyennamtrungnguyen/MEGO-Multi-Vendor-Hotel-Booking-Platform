package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPartnerDto {
    private String id;
    private String code;
    private String hotelName;
    private String category;
    private String repName;
    private String companyName;
    private String businessType;
    private String taxCode;
    private String idCardNumber;
    private String idCardDate;
    private String idCardIssuePlace;
    private String phone;
    private String email;
    private String address;
    private String province;
    private int roomCount;
    private String priceRange;
    private String channelManager;
    private String website;
    private String establishedDate;
    private String bankAccount;
    private String bankName;
    private String bankAccountOwner;
    private String bankBranch;
    private String payoutCycle;
    private Double commissionRate;
    private String assignedAdmin;
    private double legalScore;
    private String legalCount;
    private String submittedAt;
    private String slaDueAt;
    private Integer slaHoursLeft;
    private Boolean isOverdue;
    private String status; // PENDING, VERIFYING, NEEDS_REVISION, APPROVED, REJECTED
    private String statusLabel;
    private String statusBadgeColor;
    private String priorityNote;
    private String warningText;
    private String rejectReason;
    private List<ImageItem> images;
    private List<DocumentItem> documents;
    private List<HistoryItem> history;

    public String getName() {
        return hotelName != null ? hotelName : companyName;
    }

    public String getRegion() {
        return province != null ? province : (address != null ? address : "Toàn quốc");
    }

    public String getContactPerson() {
        return repName != null ? repName : "";
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ImageItem {
        private String id;
        private String title;
        private String url;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DocumentItem {
        private String id;
        private String category;
        private String title;
        private String filename;
        private String size;
        private String fileFormat;
        private String uploadedAt;
        private String status; // UNCHECKED, VALID, INVALID, NEEDS_REVISION
        private Boolean required;
        private String adminNote;
        /** Link tải giấy tờ thật (/uploads/...) hoặc link preview */
        private String url;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class HistoryItem {
        private String id;
        private String timestamp;
        private String actorName;
        private String actorRole;
        private String action;
        private String previousStatus;
        private String newStatus;
        private String note;
        private String reason;
    }
}
