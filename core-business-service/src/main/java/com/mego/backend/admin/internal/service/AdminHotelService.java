package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminHotelDto;
import com.mego.backend.admin.internal.dto.AdminHotelStatusRequest;
import com.mego.backend.hotel.HotelChangedEvent;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.entity.HotelImage;
import com.mego.backend.hotel.internal.repository.HotelImageRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminHotelService {

    private final HotelRepository hotelRepository;
    private final HotelImageRepository hotelImageRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final AdminAuditLogService auditLogService;
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<AdminHotelDto> getAllHotels(String status, String city, String search) {
        return listHotels(search, status);
    }

    @Transactional
    public AdminHotelDto updateHotelStatus(Long id, AdminHotelStatusRequest req, String adminEmail) {
        return updateStatus(id, req);
    }

    @Transactional(readOnly = true)
    public List<AdminHotelDto> listHotels(String search, String status) {
        List<Hotel> all = hotelRepository.findAll();

        return all.stream()
                .filter(h -> {
                    String s = h.getApprovalStatus() == ApprovalStatus.APPROVED ? "live" :
                            (h.getApprovalStatus() == ApprovalStatus.REJECTED || h.getApprovalStatus() == ApprovalStatus.SUSPENDED ? "suspended" : "pending_review");
                    if (status != null && !status.equalsIgnoreCase("all") && !s.equalsIgnoreCase(status)) {
                        return false;
                    }
                    if (search != null && !search.trim().isEmpty()) {
                        String kw = search.trim().toLowerCase();
                        boolean matchName = h.getName() != null && h.getName().toLowerCase().contains(kw);
                        boolean matchAddress = h.getAddress() != null && h.getAddress().toLowerCase().contains(kw);
                        boolean matchCode = ("HTL-" + h.getId()).toLowerCase().contains(kw);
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
        Hotel h = hotelRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel", "id", id));

        String newStatus = req.getStatus() != null ? req.getStatus().toLowerCase() : "live";
        if ("live".equals(newStatus)) {
            h.setApprovalStatus(ApprovalStatus.APPROVED);
            h.setActive(true);
            h.setRejectReason(null);
            auditLogService.record("Super Admin", "Phê duyệt mở bán khách sạn", "Hotel", "HTL-" + h.getId(), "Khách sạn " + h.getName() + " đã được cấp phép live trên sàn", "192.168.1.100", "success");
        } else if ("suspended".equals(newStatus)) {
            h.setApprovalStatus(ApprovalStatus.SUSPENDED);
            h.setActive(false);
            h.setRejectReason(req.getReason());
            auditLogService.record("Super Admin", "Tạm ngừng mở bán khách sạn", "Hotel", "HTL-" + h.getId(), "Lý do: " + req.getReason(), "192.168.1.100", "warning");
        } else {
            h.setApprovalStatus(ApprovalStatus.PENDING);
        }

        hotelRepository.save(h);
        eventPublisher.publishEvent(new HotelChangedEvent(h.getId(), HotelChangedEvent.ChangeType.STATUS_CHANGED));
        return toDto(h);
    }

    private AdminHotelDto toDto(Hotel h) {
        String s = h.getApprovalStatus() == ApprovalStatus.APPROVED ? "live" :
                (h.getApprovalStatus() == ApprovalStatus.REJECTED || h.getApprovalStatus() == ApprovalStatus.SUSPENDED ? "suspended" : "pending_review");

        String sLabel = "Chờ duyệt mở bán";
        String sColor = "bg-blue-50 text-blue-700 border-blue-200";
        if ("live".equals(s)) {
            sLabel = "Đang hiển thị Live";
            sColor = "bg-emerald-50 text-emerald-700 border-emerald-200";
        } else if ("suspended".equals(s)) {
            sLabel = "Tạm ngừng mở bán";
            sColor = "bg-rose-50 text-rose-700 border-rose-200";
        }

        PartnerProfile partner = partnerProfileRepository.findById(h.getPartnerProfileId()).orElse(null);
        List<RoomType> roomTypes = roomTypeRepository.findByHotelId(h.getId());
        int totalKeys = roomTypes.stream().mapToInt(RoomType::getTotalRooms).sum();

        List<HotelImage> images = hotelImageRepository.findByHotelIdOrderBySortOrderAscIdAsc(h.getId());
        String hero = !images.isEmpty() ? images.get(0).getUrl() : "https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=1000";
        String foyer = images.size() > 1 ? images.get(1).getUrl() : hero;
        String room = images.size() > 2 ? images.get(2).getUrl() : hero;

        return AdminHotelDto.builder()
                .id(h.getId().toString())
                .code("#HTL-" + String.format("%04d", h.getId()))
                .name(h.getName())
                .starRating(h.getStarRating())
                .category(h.getStarRating() >= 5 ? "Resort nghỉ dưỡng 5 sao" : "Khách sạn cao cấp " + h.getStarRating() + " sao")
                .address(h.getAddress() != null ? h.getAddress() : "Việt Nam")
                .partnerName(partner != null ? partner.getBusinessName() : "Đối tác MeGo")
                .partnerPhone(partner != null ? partner.getContactPhone() : "0905.123.456")
                .roomTypesCount(roomTypes.size() > 0 ? roomTypes.size() : 4)
                .totalKeys(totalKeys > 0 ? totalKeys : 80)
                .status(s)
                .statusLabel(sLabel)
                .statusBadgeColor(sColor)
                .description(h.getDescription() != null ? h.getDescription() : "Cơ sở lưu trú tiêu chuẩn cao cấp.")
                .heroImage(hero)
                .foyerImage(foyer)
                .roomImage(room)
                .build();
    }
}

