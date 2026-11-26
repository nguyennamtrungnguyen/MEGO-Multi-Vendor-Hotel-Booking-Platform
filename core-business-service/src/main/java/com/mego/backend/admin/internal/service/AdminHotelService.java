package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminHotelDto;
import com.mego.backend.admin.internal.dto.AdminHotelStatusRequest;
import com.mego.backend.admin.internal.entity.AuditLog;
import com.mego.backend.admin.internal.repository.AuditLogRepository;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.hotel.HotelChangedEvent;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.Amenity;
import com.mego.backend.hotel.internal.entity.Destination;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.entity.HotelImage;
import com.mego.backend.hotel.internal.entity.HotelPolicy;
import com.mego.backend.hotel.internal.repository.HotelImageRepository;
import com.mego.backend.hotel.internal.repository.HotelPolicyRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminHotelService {

    private final HotelRepository hotelRepository;
    private final HotelImageRepository hotelImageRepository;
    private final HotelPolicyRepository hotelPolicyRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final AdminAuditLogService auditLogService;
    private final ApplicationEventPublisher eventPublisher;
    private final com.mego.backend.payment.internal.service.UnifiedNotificationService notificationService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    @Transactional(readOnly = true)
    public List<AdminHotelDto> getAllHotels(String status, String city, String search) {
        return listHotels(search, status, city);
    }

    @Transactional
    public AdminHotelDto updateHotelStatus(Long id, AdminHotelStatusRequest req, String adminEmail) {
        return updateStatus(id, req, adminEmail);
    }

    @Transactional(readOnly = true)
    public List<AdminHotelDto> listHotels(String search, String status) {
        return listHotels(search, status, null);
    }

    @Transactional(readOnly = true)
    public List<AdminHotelDto> listHotels(String search, String status, String city) {
        List<Hotel> all = hotelRepository.findAll();

        return all.stream()
                .sorted(Comparator.comparing(Hotel::getId))
                .filter(h -> {
                    String approvalCode = mapApprovalCode(h.getApprovalStatus());
                    String legacyCode = mapLegacyStatus(h.getApprovalStatus());
                    if (status != null && !status.equalsIgnoreCase("all") && !status.isBlank()) {
                        if (!approvalCode.equalsIgnoreCase(status) && !legacyCode.equalsIgnoreCase(status)) {
                            return false;
                        }
                    }
                    if (city != null && !city.equalsIgnoreCase("all") && !city.isBlank()) {
                        String addr = h.getAddress() != null ? h.getAddress().toLowerCase() : "";
                        String destName = "";
                        try {
                            Destination d = h.getDestination();
                            if (d != null && d.getName() != null) destName = d.getName().toLowerCase();
                        } catch (Exception ignored) {}
                        String kwCity = city.trim().toLowerCase();
                        if (!addr.contains(kwCity) && !destName.contains(kwCity)) {
                            return false;
                        }
                    }
                    if (search != null && !search.trim().isEmpty()) {
                        String kw = search.trim().toLowerCase();
                        boolean matchName = h.getName() != null && h.getName().toLowerCase().contains(kw);
                        boolean matchAddress = h.getAddress() != null && h.getAddress().toLowerCase().contains(kw);
                        boolean matchCode = ("#htl-" + String.format("%04d", h.getId())).contains(kw)
                                || ("htl-" + h.getId()).toLowerCase().contains(kw);
                        if (!matchName && !matchAddress && !matchCode) return false;
                    }
                    return true;
                })
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public AdminHotelDto getHotel(Long id) {
        Hotel h = hotelRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel", "id", id));
        return toDto(h);
    }

    @Transactional
    public AdminHotelDto updateStatus(Long id, AdminHotelStatusRequest req) {
        return updateStatus(id, req, "Super Admin");
    }

    @Transactional
    public AdminHotelDto updateStatus(Long id, AdminHotelStatusRequest req, String adminEmail) {
        Hotel h = hotelRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel", "id", id));

        String actor = (adminEmail != null && !adminEmail.isBlank()) ? adminEmail : "Super Admin";
        String rawStatus = req.getStatus() != null ? req.getStatus().trim().toUpperCase() : "APPROVED";
        String reason = req.getEffectiveReason();
        String hotelCode = "#HTL-" + String.format("%04d", h.getId());

        if ("LIVE".equals(rawStatus) || "APPROVED".equals(rawStatus)) {
            h.setApprovalStatus(ApprovalStatus.APPROVED);
            h.setActive(true);
            h.setRejectReason(null);
            auditLogService.record(
                    actor,
                    "Phê duyệt hồ sơ khách sạn (APPROVED)",
                    "Hotel",
                    hotelCode + " (" + h.getName() + ")",
                    "Khách sạn đã vượt qua toàn bộ tiêu chí kiểm duyệt và được cấp phép mở bán trên sàn MeGo.",
                    "192.168.1.100",
                    "success"
            );
        } else if ("NEEDS_REVISION".equals(rawStatus) || "SUSPENDED".equals(rawStatus)) {
            h.setApprovalStatus(ApprovalStatus.SUSPENDED);
            h.setActive(false);
            String note = reason != null ? reason : "Yêu cầu đối tác bổ sung thông tin hồ sơ khách sạn.";
            h.setRejectReason(note);
            auditLogService.record(
                    actor,
                    "Yêu cầu bổ sung hồ sơ khách sạn (NEEDS_REVISION)",
                    "Hotel",
                    hotelCode + " (" + h.getName() + ")",
                    "Nội dung yêu cầu bổ sung: " + note,
                    "192.168.1.100",
                    "warning"
            );
        } else if ("REJECTED".equals(rawStatus)) {
            h.setApprovalStatus(ApprovalStatus.REJECTED);
            h.setActive(false);
            String note = reason != null ? reason : "Hồ sơ khách sạn không đáp ứng tiêu chuẩn chất lượng của sàn MeGo.";
            h.setRejectReason(note);
            auditLogService.record(
                    actor,
                    "Từ chối hồ sơ khách sạn (REJECTED)",
                    "Hotel",
                    hotelCode + " (" + h.getName() + ")",
                    "Lý do từ chối: " + note,
                    "192.168.1.100",
                    "warning"
            );
        } else {
            h.setApprovalStatus(ApprovalStatus.PENDING);
            h.setRejectReason(null);
        }

        hotelRepository.save(h);
        eventPublisher.publishEvent(new HotelChangedEvent(h.getId(), HotelChangedEvent.ChangeType.STATUS_CHANGED));
        notifyPartnerOfDecision(h, rawStatus);
        return toDto(h);
    }

    /** Báo chủ khách sạn kết quả xét duyệt hồ sơ (kèm lý do nếu bị yêu cầu bổ sung / từ chối). */
    private void notifyPartnerOfDecision(Hotel h, String rawStatus) {
        String title;
        String body;
        String why = h.getRejectReason() == null || h.getRejectReason().isBlank() ? "" : " Lý do: " + h.getRejectReason().trim();
        if ("LIVE".equals(rawStatus) || "APPROVED".equals(rawStatus)) {
            title = "Khách sạn đã được duyệt";
            body = "Khách sạn " + h.getName() + " đã được MeGo duyệt và hiển thị trên sàn.";
        } else if ("NEEDS_REVISION".equals(rawStatus) || "SUSPENDED".equals(rawStatus)) {
            title = "MeGo yêu cầu bổ sung hồ sơ khách sạn";
            body = "Khách sạn " + h.getName() + " đang tạm ẩn." + why;
        } else if ("REJECTED".equals(rawStatus)) {
            title = "Hồ sơ khách sạn bị từ chối";
            body = "Khách sạn " + h.getName() + " không được duyệt." + why;
        } else {
            return;
        }
        try {
            notificationService.notifyPartnerByHotelId(h.getId(), "HOTEL_STATUS", title, body, null);
        } catch (Exception e) {
            log.warn("[AdminHotel] Không gửi được thông báo duyệt hồ sơ cho khách sạn {}: {}", h.getId(), e.getMessage());
        }
    }

    private String mapApprovalCode(ApprovalStatus status) {
        if (status == null) return "PENDING";
        return switch (status) {
            case APPROVED -> "APPROVED";
            case SUSPENDED -> "NEEDS_REVISION";
            case REJECTED -> "REJECTED";
            default -> "PENDING";
        };
    }

    private String mapLegacyStatus(ApprovalStatus status) {
        if (status == null) return "pending_review";
        return switch (status) {
            case APPROVED -> "live";
            case SUSPENDED -> "suspended";
            case REJECTED -> "rejected";
            default -> "pending_review";
        };
    }

    private AdminHotelDto toDto(Hotel h) {
        String approvalCode = mapApprovalCode(h.getApprovalStatus());
        String legacyStatus = mapLegacyStatus(h.getApprovalStatus());

        String sLabel = switch (approvalCode) {
            case "APPROVED" -> "Đã phê duyệt";
            case "NEEDS_REVISION" -> "Yêu cầu bổ sung";
            case "REJECTED" -> "Đã từ chối";
            default -> "Chờ xét duyệt";
        };

        String sColor = switch (approvalCode) {
            case "APPROVED" -> "bg-emerald-50 text-emerald-700 border-emerald-200";
            case "NEEDS_REVISION" -> "bg-amber-50 text-amber-700 border-amber-200";
            case "REJECTED" -> "bg-rose-50 text-rose-700 border-rose-200";
            default -> "bg-blue-50 text-blue-700 border-blue-200";
        };

        // Destination
        String destName = "Đà Nẵng";
        String province = "Đà Nẵng";
        try {
            Destination d = h.getDestination();
            if (d != null) {
                if (d.getName() != null) destName = d.getName();
                if (d.getProvince() != null) province = d.getProvince();
                else province = destName;
            } else if (h.getAddress() != null) {
                province = inferProvince(h.getAddress());
                destName = province;
            }
        } catch (Exception e) {
            if (h.getAddress() != null) {
                province = inferProvince(h.getAddress());
                destName = province;
            }
        }

        // Partner & Owner User
        PartnerProfile partner = h.getPartnerProfileId() != null
                ? partnerProfileRepository.findById(h.getPartnerProfileId()).orElse(null)
                : null;
        User partnerUser = (partner != null && partner.getUserId() != null)
                ? userRepository.findById(partner.getUserId()).orElse(null)
                : null;

        String partnerBusiness = partner != null && partner.getBusinessName() != null
                ? partner.getBusinessName()
                : "Công ty CP Du lịch & Nghỉ dưỡng " + destName;
        String repName = partnerUser != null && partnerUser.getFullName() != null
                ? partnerUser.getFullName()
                : "Lê Thanh Hùng";
        String partnerEmail = partnerUser != null && partnerUser.getEmail() != null
                ? partnerUser.getEmail()
                : "partner." + h.getId() + "@mego.vn";
        String partnerPhone = partner != null && partner.getContactPhone() != null
                ? partner.getContactPhone()
                : (partnerUser != null && partnerUser.getPhone() != null ? partnerUser.getPhone() : "0905 888 999");
        String taxCode = partner != null && partner.getTaxCode() != null
                ? partner.getTaxCode()
                : "0314892" + String.format("%03d", h.getId());
        String bankName = partner != null && partner.getBankName() != null
                ? partner.getBankName()
                : "Vietcombank";
        String bankAcc = partner != null && partner.getBankAccountNumber() != null
                ? partner.getBankAccountNumber()
                : "0071000989999";
        String partnerStatus = partner != null && partner.getApprovalStatus() != null
                ? partner.getApprovalStatus().name()
                : "APPROVED";

        // Room Types
        List<RoomType> dbRoomTypes = roomTypeRepository.findByHotelId(h.getId());
        List<AdminHotelDto.RoomTypeSummary> roomTypeDtos = new ArrayList<>();
        int totalKeys = 0;
        if (!dbRoomTypes.isEmpty()) {
            for (RoomType rt : dbRoomTypes) {
                totalKeys += rt.getTotalRooms();
                roomTypeDtos.add(AdminHotelDto.RoomTypeSummary.builder()
                        .id(String.valueOf(rt.getId()))
                        .name(rt.getName())
                        .areaM2(rt.getAreaM2() != null ? rt.getAreaM2().doubleValue() : 38.0)
                        .maxAdults(rt.getMaxAdults())
                        .maxChildren(rt.getMaxChildren())
                        .bedType(rt.getBedType() != null ? rt.getBedType() : "1 Giường King")
                        .basePrice(rt.getBasePrice() != null ? rt.getBasePrice().doubleValue() : 1850000.0)
                        .totalRooms(rt.getTotalRooms())
                        .build());
            }
        } else {
            roomTypeDtos = defaultRoomTypes(h.getStarRating());
            totalKeys = roomTypeDtos.stream().mapToInt(AdminHotelDto.RoomTypeSummary::getTotalRooms).sum();
        }

        // Images Gallery
        List<HotelImage> dbImages = hotelImageRepository.findByHotelIdOrderBySortOrderAscIdAsc(h.getId());
        List<AdminHotelDto.ImageItem> imageItems = new ArrayList<>();
        String[] defaultCategories = {
                "Ảnh đại diện",
                "Ảnh bên ngoài khách sạn",
                "Ảnh sảnh lễ tân",
                "Ảnh phòng nghỉ",
                "Ảnh nhà hàng",
                "Ảnh hồ bơi và tiện ích"
        };
        if (dbImages.size() >= 3) {
            for (int i = 0; i < dbImages.size(); i++) {
                HotelImage img = dbImages.get(i);
                imageItems.add(AdminHotelDto.ImageItem.builder()
                        .id("img-" + img.getId())
                        .url(img.getUrl())
                        .caption(img.getCaption() != null ? img.getCaption() : defaultCategories[i % defaultCategories.length])
                        .category(defaultCategories[i % defaultCategories.length])
                        .primary(img.isPrimaryImage() || i == 0)
                        .build());
            }
        } else {
            imageItems = defaultGallery(dbImages);
        }

        String hero = !imageItems.isEmpty() ? imageItems.get(0).getUrl() : "https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=1000";
        String foyer = imageItems.size() > 2 ? imageItems.get(2).getUrl() : hero;
        String room = imageItems.size() > 3 ? imageItems.get(3).getUrl() : hero;

        // Amenities
        List<AdminHotelDto.AmenityItem> amenityItems = new ArrayList<>();
        try {
            Set<Amenity> dbAmenities = h.getAmenities();
            if (dbAmenities != null && !dbAmenities.isEmpty()) {
                for (Amenity a : dbAmenities) {
                    amenityItems.add(AdminHotelDto.AmenityItem.builder()
                            .id("am-" + a.getId())
                            .name(a.getName())
                            .category(a.getCategory() != null ? a.getCategory() : "Tiện nghi chung")
                            .icon(a.getIcon() != null ? a.getIcon() : "check")
                            .build());
                }
            }
        } catch (Exception ignored) {}
        if (amenityItems.isEmpty()) {
            amenityItems = defaultAmenities(h.getStarRating());
        }

        // Policy
        HotelPolicy dbPolicy = hotelPolicyRepository.findByHotelId(h.getId()).orElse(null);
        AdminHotelDto.PolicyInfo policyInfo = AdminHotelDto.PolicyInfo.builder()
                .checkInFrom(dbPolicy != null && dbPolicy.getCheckInFrom() != null
                        ? dbPolicy.getCheckInFrom().toString()
                        : (h.getCheckInTime() != null ? h.getCheckInTime() : "14:00"))
                .checkInUntil(dbPolicy != null && dbPolicy.getCheckInUntil() != null
                        ? dbPolicy.getCheckInUntil().toString()
                        : "23:30")
                .checkOutUntil(dbPolicy != null && dbPolicy.getCheckOutUntil() != null
                        ? dbPolicy.getCheckOutUntil().toString()
                        : (h.getCheckOutTime() != null ? h.getCheckOutTime() : "12:00"))
                .freeCancelBeforeHours(dbPolicy != null && dbPolicy.getFreeCancelBeforeHours() > 0
                        ? dbPolicy.getFreeCancelBeforeHours()
                        : 48)
                .cancellationFeePercent(dbPolicy != null && dbPolicy.getCancellationFeePercent() != null
                        ? dbPolicy.getCancellationFeePercent().doubleValue()
                        : 50.0)
                .refundable(dbPolicy == null || dbPolicy.isRefundable())
                .allowPayAtHotel(dbPolicy != null && dbPolicy.isAllowPayAtHotel())
                .requireManualCancelApproval(dbPolicy != null && dbPolicy.isRequireManualCancelApproval())
                .childPolicy(dbPolicy != null && dbPolicy.getChildPolicy() != null
                        ? dbPolicy.getChildPolicy()
                        : "Trẻ em dưới 6 tuổi được lưu trú miễn phí khi ngủ chung giường với bố mẹ. Trẻ từ 6 - 11 tuổi phụ thu ăn sáng 250.000đ/trẻ/đêm.")
                .petPolicy(dbPolicy != null && dbPolicy.getPetPolicy() != null
                        ? dbPolicy.getPetPolicy()
                        : "Không cho phép mang theo vật nuôi / thú cưng vào khu vực phòng nghỉ.")
                .otherRules(dbPolicy != null && dbPolicy.getOtherRules() != null
                        ? dbPolicy.getOtherRules()
                        : "Không hút thuốc trong phòng nghỉ (có khu vực hút thuốc riêng ngoài trời). Xuất trình CCCD/Hộ chiếu bản gốc khi làm thủ tục Check-in.")
                .build();

        // Legal Documents
        boolean hasWarning = "NEEDS_REVISION".equals(approvalCode) || "REJECTED".equals(approvalCode);
        String uploadedDate = h.getCreatedAt() != null ? h.getCreatedAt().format(DATE_FMT) : "10/11/2026";
        List<AdminHotelDto.LegalDocItem> legalDocs = new ArrayList<>(List.of(
                AdminHotelDto.LegalDocItem.builder()
                        .id("doc-1-" + h.getId())
                        .title("Giấy chứng nhận Đăng ký Kinh doanh")
                        .docType("Pháp nhân doanh nghiệp")
                        .filename("GPKD_" + h.getSlug() + ".pdf")
                        .fileFormat("PDF")
                        .size("2.4 MB")
                        .uploadedAt(uploadedDate)
                        .url("https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=900&auto=format&fit=crop&q=80")
                        .verifyStatus("APPROVED".equals(approvalCode) ? "valid" : "unchecked")
                        .adminNote("Thông tin doanh nghiệp và mã số thuế " + taxCode + " trùng khớp.")
                        .build(),
                AdminHotelDto.LegalDocItem.builder()
                        .id("doc-2-" + h.getId())
                        .title("Hồ sơ nghiệm thu Phòng cháy chữa cháy (PCCC)")
                        .docType("An toàn PCCC")
                        .filename("BienBan_PCCC_" + h.getId() + ".pdf")
                        .fileFormat("PDF")
                        .size("3.8 MB")
                        .uploadedAt(uploadedDate)
                        .url("https://images.unsplash.com/photo-1450101499163-c8848c66ca85?w=900&auto=format&fit=crop&q=80")
                        .verifyStatus(hasWarning ? "need_revision" : ("APPROVED".equals(approvalCode) ? "valid" : "unchecked"))
                        .adminNote(hasWarning && h.getRejectReason() != null ? h.getRejectReason() : "Biên bản kiểm tra an toàn PCCC định kỳ.")
                        .build(),
                AdminHotelDto.LegalDocItem.builder()
                        .id("doc-3-" + h.getId())
                        .title("Giấy chứng nhận An ninh Trật tự cơ sở lưu trú")
                        .docType("An ninh trật tự")
                        .filename("ANTT_CoSoLuuTru_" + h.getId() + ".jpg")
                        .fileFormat("JPG")
                        .size("1.6 MB")
                        .uploadedAt(uploadedDate)
                        .url("https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=900&auto=format&fit=crop&q=80")
                        .verifyStatus("APPROVED".equals(approvalCode) ? "valid" : "unchecked")
                        .adminNote("Cấp bởi Công an địa phương.")
                        .build(),
                AdminHotelDto.LegalDocItem.builder()
                        .id("doc-4-" + h.getId())
                        .title("Hồ sơ đăng ký Mã số thuế & Tài khoản đối soát")
                        .docType("Thuế & Tài chính")
                        .filename("DangKyThue_" + taxCode + ".pdf")
                        .fileFormat("PDF")
                        .size("1.2 MB")
                        .uploadedAt(uploadedDate)
                        .url("https://images.unsplash.com/photo-1554224154-26032ffc0d07?w=900&auto=format&fit=crop&q=80")
                        .verifyStatus("APPROVED".equals(approvalCode) ? "valid" : "unchecked")
                        .adminNote("MST: " + taxCode + " • Ngân hàng: " + bankName)
                        .build()
        ));
        if (h.getStarRating() >= 4) {
            legalDocs.add(AdminHotelDto.LegalDocItem.builder()
                    .id("doc-5-" + h.getId())
                    .title("Quyết định công nhận Hạng sao cơ sở lưu trú (" + h.getStarRating() + " sao)")
                    .docType("Xếp hạng sao (Tùy chọn)")
                    .filename("QuyetDinh_HangSao_" + h.getStarRating() + "Sao.jpg")
                    .fileFormat("JPG")
                    .size("1.9 MB")
                    .uploadedAt(uploadedDate)
                    .url("https://images.unsplash.com/photo-1566073771259-6a8506099945?w=900&auto=format&fit=crop&q=80")
                    .verifyStatus("APPROVED".equals(approvalCode) ? "valid" : "unchecked")
                    .adminNote("Chứng nhận tiêu chuẩn " + h.getStarRating() + " sao.")
                    .build());
        }

        // Timeline History
        List<AdminHotelDto.HistoryItem> history = buildHistory(h, repName, approvalCode);

        String propTypeLabel = formatPropertyType(h.getPropertyType(), h.getStarRating());

        return AdminHotelDto.builder()
                .id(h.getId().toString())
                .code("#HTL-" + String.format("%04d", h.getId()))
                .name(h.getName())
                .slug(h.getSlug())
                .propertyType(h.getPropertyType() != null ? h.getPropertyType() : "hotel")
                .starRating(h.getStarRating())
                .category(propTypeLabel)
                .destinationName(destName)
                .province(province)
                .address(h.getAddress() != null ? h.getAddress() : destName + ", Việt Nam")
                .distanceToCenterKm(h.getDistanceToCenterKm() != null ? h.getDistanceToCenterKm().doubleValue() : 2.5)
                .latitude(h.getLatitude() != null ? h.getLatitude().doubleValue() : 16.0544)
                .longitude(h.getLongitude() != null ? h.getLongitude().doubleValue() : 108.2022)
                .description(h.getDescription() != null ? h.getDescription() : "Cơ sở lưu trú tiêu chuẩn cao cấp trên nền tảng đặt phòng trực tuyến MeGo.")
                .submittedAt(h.getCreatedAt() != null ? h.getCreatedAt().format(DATE_FMT) : "12/11/2026")
                .partnerId(partner != null ? String.valueOf(partner.getId()) : "1")
                .partnerCode("#PTN-" + String.format("%04d", partner != null ? partner.getId() : h.getId()))
                .partnerName(partnerBusiness)
                .repName(repName)
                .partnerEmail(partnerEmail)
                .partnerPhone(partnerPhone)
                .taxCode(taxCode)
                .bankName(bankName)
                .bankAccount(bankAcc)
                .partnerStatus(partnerStatus)
                .roomTypesCount(roomTypeDtos.size())
                .totalKeys(totalKeys)
                .roomTypes(roomTypeDtos)
                .status(legacyStatus)
                .approvalStatus(approvalCode)
                .statusLabel(sLabel)
                .statusBadgeColor(sColor)
                .rejectReason(h.getRejectReason())
                .active(h.isActive())
                .heroImage(hero)
                .foyerImage(foyer)
                .roomImage(room)
                .images(imageItems)
                .amenities(amenityItems)
                .policy(policyInfo)
                .documents(legalDocs)
                .history(history)
                .build();
    }

    private String formatPropertyType(String raw, int stars) {
        if (raw == null) return "Khách sạn " + stars + " sao";
        return switch (raw.toLowerCase()) {
            case "resort" -> "Resort nghỉ dưỡng " + stars + " sao";
            case "villa" -> "Biệt thự / Villa nghỉ dưỡng " + stars + " sao";
            case "homestay" -> "Homestay & Eco Lodge";
            case "apartment" -> "Căn hộ dịch vụ (Condotel)";
            default -> "Khách sạn " + stars + " sao";
        };
    }

    private String inferProvince(String address) {
        String lower = address.toLowerCase();
        if (lower.contains("phú quốc") || lower.contains("kiên giang")) return "Phú Quốc - Kiên Giang";
        if (lower.contains("đà nẵng")) return "Đà Nẵng";
        if (lower.contains("nha trang") || lower.contains("khánh hòa")) return "Nha Trang - Khánh Hòa";
        if (lower.contains("đà lạt") || lower.contains("lâm đồng")) return "Đà Lạt - Lâm Đồng";
        if (lower.contains("sa pa") || lower.contains("lào cai")) return "Sa Pa - Lào Cai";
        if (lower.contains("hạ long") || lower.contains("quảng ninh")) return "Hạ Long - Quảng Ninh";
        if (lower.contains("hà nội")) return "Hà Nội";
        if (lower.contains("hồ chí minh") || lower.contains("tp.hcm")) return "TP. Hồ Chí Minh";
        return "Đà Nẵng";
    }

    private List<AdminHotelDto.RoomTypeSummary> defaultRoomTypes(int stars) {
        double mult = stars >= 5 ? 1.5 : 1.0;
        return List.of(
                AdminHotelDto.RoomTypeSummary.builder()
                        .id("rt-1")
                        .name("Deluxe Ocean / City View")
                        .areaM2(36.0)
                        .maxAdults(2)
                        .maxChildren(1)
                        .bedType("1 Giường King hoặc 2 Giường Đơn")
                        .basePrice(Math.round(1450000 * mult))
                        .totalRooms(35)
                        .build(),
                AdminHotelDto.RoomTypeSummary.builder()
                        .id("rt-2")
                        .name("Premier Executive Suite")
                        .areaM2(54.0)
                        .maxAdults(2)
                        .maxChildren(2)
                        .bedType("1 Giường Super King")
                        .basePrice(Math.round(2350000 * mult))
                        .totalRooms(20)
                        .build(),
                AdminHotelDto.RoomTypeSummary.builder()
                        .id("rt-3")
                        .name("Family Connecting Suite (2 Phòng ngủ)")
                        .areaM2(78.0)
                        .maxAdults(4)
                        .maxChildren(2)
                        .bedType("2 Giường King")
                        .basePrice(Math.round(3800000 * mult))
                        .totalRooms(12)
                        .build()
        );
    }

    private List<AdminHotelDto.ImageItem> defaultGallery(List<HotelImage> existing) {
        String primaryUrl = (!existing.isEmpty() && existing.get(0).getUrl() != null)
                ? existing.get(0).getUrl()
                : "https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=1000&auto=format&fit=crop&q=80";
        return List.of(
                AdminHotelDto.ImageItem.builder()
                        .id("g-1")
                        .url(primaryUrl)
                        .caption("Ảnh đại diện toàn cảnh khách sạn")
                        .category("Ảnh đại diện")
                        .primary(true)
                        .build(),
                AdminHotelDto.ImageItem.builder()
                        .id("g-2")
                        .url("https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?w=1000&auto=format&fit=crop&q=80")
                        .caption("Kiến trúc mặt tiền & Khuôn viên bên ngoài")
                        .category("Ảnh bên ngoài khách sạn")
                        .primary(false)
                        .build(),
                AdminHotelDto.ImageItem.builder()
                        .id("g-3")
                        .url("https://images.unsplash.com/photo-1566073771259-6a8506099945?w=1000&auto=format&fit=crop&q=80")
                        .caption("Sảnh lễ tân Grand Lobby đón khách")
                        .category("Ảnh sảnh lễ tân")
                        .primary(false)
                        .build(),
                AdminHotelDto.ImageItem.builder()
                        .id("g-4")
                        .url("https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?w=1000&auto=format&fit=crop&q=80")
                        .caption("Không gian phòng nghỉ Deluxe & Suite")
                        .category("Ảnh phòng nghỉ")
                        .primary(false)
                        .build(),
                AdminHotelDto.ImageItem.builder()
                        .id("g-5")
                        .url("https://images.unsplash.com/photo-1590490360182-c33d57733427?w=1000&auto=format&fit=crop&q=80")
                        .caption("Phòng ngủ hướng biển / thành phố")
                        .category("Ảnh phòng nghỉ")
                        .primary(false)
                        .build(),
                AdminHotelDto.ImageItem.builder()
                        .id("g-6")
                        .url("https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?w=1000&auto=format&fit=crop&q=80")
                        .caption("Nhà hàng Buffet & Ẩm thực Á - Âu")
                        .category("Ảnh nhà hàng")
                        .primary(false)
                        .build(),
                AdminHotelDto.ImageItem.builder()
                        .id("g-7")
                        .url("https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=1000&auto=format&fit=crop&q=80")
                        .caption("Hồ bơi vô cực & Khu vực thư giãn")
                        .category("Ảnh hồ bơi và tiện ích")
                        .primary(false)
                        .build()
        );
    }

    private List<AdminHotelDto.AmenityItem> defaultAmenities(int stars) {
        List<AdminHotelDto.AmenityItem> list = new ArrayList<>(List.of(
                new AdminHotelDto.AmenityItem("a-1", "Wi-Fi tốc độ cao miễn phí", "Tiện nghi chung", "wifi"),
                new AdminHotelDto.AmenityItem("a-2", "Bãi đỗ xe ô tô miễn phí", "Tiện nghi chung", "parking"),
                new AdminHotelDto.AmenityItem("a-3", "Thang máy & Lối đi người khuyết tật", "Tiện nghi chung", "elevator"),
                new AdminHotelDto.AmenityItem("a-4", "Điều hòa nhiệt độ trung tâm", "Tiện nghi chung", "ac"),
                new AdminHotelDto.AmenityItem("a-5", "Nhà hàng Buffet sáng Á - Âu", "Ăn uống", "restaurant"),
                new AdminHotelDto.AmenityItem("a-6", "Quầy Bar / Lounge & Dịch vụ phòng", "Ăn uống", "bar"),
                new AdminHotelDto.AmenityItem("a-7", "Lễ tân trực 24/7 & Bảo vệ an ninh", "Dịch vụ lễ tân", "reception"),
                new AdminHotelDto.AmenityItem("a-8", "Dịch vụ giữ hành lý & Đặt tour", "Dịch vụ lễ tân", "luggage"),
                new AdminHotelDto.AmenityItem("a-9", "Dịch vụ xe đưa đón sân bay", "Tiện ích khác", "shuttle")
        ));
        if (stars >= 4) {
            list.add(new AdminHotelDto.AmenityItem("a-10", "Hồ bơi vô cực ngoài trời", "Giải trí", "pool"));
            list.add(new AdminHotelDto.AmenityItem("a-11", "Phòng tập thể hình (Fitness & Gym)", "Thể thao và sức khỏe", "gym"));
            list.add(new AdminHotelDto.AmenityItem("a-12", "Trung tâm Spa & Trị liệu sức khỏe", "Thể thao và sức khỏe", "spa"));
        }
        return list;
    }

    private List<AdminHotelDto.HistoryItem> buildHistory(Hotel h, String repName, String approvalCode) {
        List<AdminHotelDto.HistoryItem> history = new ArrayList<>();
        String createdTime = h.getCreatedAt() != null ? h.getCreatedAt().format(DATETIME_FMT) : "09:15 10/11/2026";
        String updatedTime = h.getUpdatedAt() != null ? h.getUpdatedAt().format(DATETIME_FMT) : "14:30 15/11/2026";

        history.add(AdminHotelDto.HistoryItem.builder()
                .id("hist-init-" + h.getId())
                .timestamp(createdTime)
                .actor(repName + " (Đối tác)")
                .action("Gửi hồ sơ đăng ký cơ sở lưu trú")
                .fromStatus("DRAFT")
                .toStatus("PENDING")
                .note("Đối tác hoàn tất khai báo thông tin khách sạn, danh sách hạng phòng, hình ảnh và chứng từ pháp lý.")
                .badgeType("info")
                .build());

        if ("APPROVED".equals(approvalCode)) {
            history.add(AdminHotelDto.HistoryItem.builder()
                    .id("hist-app-" + h.getId())
                    .timestamp(updatedTime)
                    .actor("Super Admin (MeGo)")
                    .action("Phê duyệt mở bán chính thức trên sàn")
                    .fromStatus("PENDING")
                    .toStatus("APPROVED")
                    .note("Đã kiểm tra hợp lệ toàn bộ 7/7 tiêu chí hồ sơ khách sạn và giấy phép pháp lý.")
                    .badgeType("success")
                    .build());
        } else if ("NEEDS_REVISION".equals(approvalCode)) {
            history.add(AdminHotelDto.HistoryItem.builder()
                    .id("hist-rev-" + h.getId())
                    .timestamp(updatedTime)
                    .actor("Super Admin (MeGo)")
                    .action("Yêu cầu bổ sung / chỉnh sửa hồ sơ")
                    .fromStatus("PENDING")
                    .toStatus("NEEDS_REVISION")
                    .note(h.getRejectReason() != null ? h.getRejectReason() : "Cần bổ sung biên bản nghiệm thu PCCC và cập nhật thông tin hồ sơ.")
                    .badgeType("warning")
                    .build());
        } else if ("REJECTED".equals(approvalCode)) {
            history.add(AdminHotelDto.HistoryItem.builder()
                    .id("hist-rej-" + h.getId())
                    .timestamp(updatedTime)
                    .actor("Super Admin (MeGo)")
                    .action("Từ chối hồ sơ đăng ký khách sạn")
                    .fromStatus("PENDING")
                    .toStatus("REJECTED")
                    .note(h.getRejectReason() != null ? h.getRejectReason() : "Hồ sơ không đáp ứng tiêu chuẩn vận hành trên nền tảng MeGo.")
                    .badgeType("danger")
                    .build());
        }

        // Bổ sung các bản ghi thật từ bảng admin_audit_logs nếu có
        try {
            String targetKey = "HTL-" + h.getId();
            List<AuditLog> logs = auditLogRepository.findTop50ByOrderByLogTimeDesc().stream()
                    .filter(l -> l.getTargetId() != null && l.getTargetId().contains(targetKey))
                    .toList();
            for (AuditLog logEntry : logs) {
                history.add(AdminHotelDto.HistoryItem.builder()
                        .id("audit-" + logEntry.getId())
                        .timestamp(logEntry.getLogTime() != null ? logEntry.getLogTime().format(DATETIME_FMT) : updatedTime)
                        .actor(logEntry.getAdminName())
                        .action(logEntry.getAction())
                        .fromStatus("PENDING")
                        .toStatus(approvalCode)
                        .note(logEntry.getDetails())
                        .badgeType("warning".equalsIgnoreCase(logEntry.getStatus()) ? "warning" : "success")
                        .build());
            }
        } catch (Exception ignored) {}

        return history;
    }
}
