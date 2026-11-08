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
    private String taxCode;
    private String idCardNumber;
    private String idCardDate;
    private String phone;
    private String email;
    private String address;
    private int roomCount;
    private String priceRange;
    private String channelManager;
    private String bankAccount;
    private String bankName;
    private String bankAccountOwner;
    private double legalScore;
    private String legalCount;
    private String submittedAt;
    private String status; // pending, verifying, need_docs, approved, rejected
    private String statusLabel;
    private String statusBadgeColor;
    private String priorityNote;
    private String warningText;
    private List<ImageItem> images;
    private List<DocumentItem> documents;

    public String getName() {
        return hotelName != null ? hotelName : companyName;
    }

    public String getRegion() {
        return address != null ? address : "Toàn quốc";
    }

    public String getContactPerson() {
        return repName != null ? repName : "";
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ImageItem {
        private String title;
        private String url;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DocumentItem {
        private String title;
        private String filename;
        private String size;
        /** Link tải giấy tờ thật (/uploads/...) */
        private String url;
    }
}
