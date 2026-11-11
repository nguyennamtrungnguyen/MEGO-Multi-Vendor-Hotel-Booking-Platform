package com.mego.backend.partner.internal.service;

import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.hotel.HotelChangedEvent;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.Amenity;
import com.mego.backend.hotel.internal.entity.Destination;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.entity.HotelImage;
import com.mego.backend.hotel.internal.entity.HotelPolicy;
import com.mego.backend.hotel.internal.repository.AmenityRepository;
import com.mego.backend.hotel.internal.repository.DestinationRepository;
import com.mego.backend.hotel.internal.repository.HotelImageRepository;
import com.mego.backend.hotel.internal.repository.HotelPolicyRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerHotelService {

    private final HotelRepository hotelRepository;
    private final HotelPolicyRepository hotelPolicyRepository;
    private final HotelImageRepository hotelImageRepository;
    private final AmenityRepository amenityRepository;
    private final DestinationRepository destinationRepository;
    private final PartnerAuthHelper authHelper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<HotelSummaryDto> listMyHotels() {
        List<Hotel> hotels = authHelper.getPartnerHotels();
        return hotels.stream().map(h -> HotelSummaryDto.builder()
                .id(h.getId())
                .name(h.getName())
                .slug(h.getSlug())
                .starRating(h.getStarRating())
                .destinationName(h.getDestination() != null ? h.getDestination().getName() : null)
                .approvalStatus(mapApprovalStatus(h.getApprovalStatus()))
                .active(h.isActive())
                .build()
        ).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public HotelDto getHotel(Long hotelId) {
        authHelper.assertOwnsHotel(hotelId);
        Hotel h = hotelRepository.findById(hotelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel", "id", hotelId));

        return toHotelDto(h);
    }

    @Transactional
    public HotelDto updateHotel(Long hotelId, HotelUpdateRequest req) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        authHelper.assertOwnsHotel(hotelId);
        Hotel h = hotelRepository.findById(hotelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel", "id", hotelId));

        if (req.getName() != null) h.setName(req.getName());
        if (req.getAddress() != null) h.setAddress(req.getAddress());
        if (req.getLatitude() != null) h.setLatitude(req.getLatitude());
        if (req.getLongitude() != null) h.setLongitude(req.getLongitude());
        if (req.getStarRating() > 0) h.setStarRating(req.getStarRating());
        if (req.getDescription() != null) h.setDescription(req.getDescription());
        if (req.getCheckInTime() != null) h.setCheckInTime(req.getCheckInTime());
        if (req.getCheckOutTime() != null) h.setCheckOutTime(req.getCheckOutTime());
        if (req.getDistanceToCenterKm() != null) h.setDistanceToCenterKm(req.getDistanceToCenterKm());

        if (req.getDestinationId() != null) {
            Destination d = destinationRepository.findById(req.getDestinationId()).orElse(null);
            if (d != null) h.setDestination(d);
        }

        hotelRepository.save(h);
        eventPublisher.publishEvent(new HotelChangedEvent(h.getId(), HotelChangedEvent.ChangeType.UPDATED));
        return toHotelDto(h);
    }

    @Transactional
    public HotelDto updateAmenities(Long hotelId, List<Long> amenityIds) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        authHelper.assertOwnsHotel(hotelId);
        Hotel h = hotelRepository.findById(hotelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel", "id", hotelId));

        List<Amenity> amenities = amenityRepository.findAllById(amenityIds != null ? amenityIds : List.of());
        h.setAmenities(new HashSet<>(amenities));
        hotelRepository.save(h);
        eventPublisher.publishEvent(new HotelChangedEvent(h.getId(), HotelChangedEvent.ChangeType.UPDATED));
        return toHotelDto(h);
    }

    @Transactional
    public HotelDto updateImages(Long hotelId, List<HotelImageRequest> imageRequests) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        authHelper.assertOwnsHotel(hotelId);
        Hotel h = hotelRepository.findById(hotelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel", "id", hotelId));

        // Delete old images
        List<HotelImage> oldImages = hotelImageRepository.findByHotelIdOrderBySortOrderAscIdAsc(hotelId);
        hotelImageRepository.deleteAll(oldImages);

        // Add new images
        if (imageRequests != null) {
            for (HotelImageRequest req : imageRequests) {
                HotelImage img = HotelImage.builder()
                        .hotel(h)
                        .url(req.getUrl())
                        .caption(req.getCaption())
                        .primaryImage(req.isPrimary())
                        .sortOrder(req.getSortOrder())
                        .build();
                hotelImageRepository.save(img);
            }
        }

        return toHotelDto(h);
    }

    @Transactional(readOnly = true)
    public HotelPolicyDto getPolicy(Long hotelId) {
        authHelper.assertOwnsHotel(hotelId);
        return hotelPolicyRepository.findByHotelId(hotelId)
                .map(this::toPolicyDto)
                .orElseGet(() -> HotelPolicyDto.builder()
                        .checkInFrom("14:00")
                        .checkInUntil("23:00")
                        .checkOutUntil("12:00")
                        .freeCancelBeforeHours(24)
                        .cancellationFeePercent(new java.math.BigDecimal("100.00"))
                        .refundable(true)
                        .allowPayAtHotel(true)
                        .requireManualCancelApproval(false)
                        .build());
    }

    @Transactional
    public HotelPolicyDto updatePolicy(Long hotelId, HotelPolicyDto req) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        authHelper.assertOwnsHotel(hotelId);
        Hotel h = hotelRepository.findById(hotelId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel", "id", hotelId));

        HotelPolicy p = hotelPolicyRepository.findByHotelId(hotelId)
                .orElseGet(() -> HotelPolicy.builder().hotel(h).build());

        if (req.getCheckInFrom() != null && !req.getCheckInFrom().isEmpty()) {
            p.setCheckInFrom(parseTime(req.getCheckInFrom()));
        }
        if (req.getCheckInUntil() != null && !req.getCheckInUntil().isEmpty()) {
            p.setCheckInUntil(parseTime(req.getCheckInUntil()));
        }
        if (req.getCheckOutUntil() != null && !req.getCheckOutUntil().isEmpty()) {
            p.setCheckOutUntil(parseTime(req.getCheckOutUntil()));
        }
        if (req.getFreeCancelBeforeHours() != null) {
            p.setFreeCancelBeforeHours(req.getFreeCancelBeforeHours());
        }
        if (req.getCancellationFeePercent() != null) {
            p.setCancellationFeePercent(req.getCancellationFeePercent());
        }
        p.setRefundable(req.isRefundable());
        p.setAllowPayAtHotel(req.isAllowPayAtHotel());
        p.setRequireManualCancelApproval(req.isRequireManualCancelApproval());
        p.setChildPolicy(req.getChildPolicy());
        p.setPetPolicy(req.getPetPolicy());
        p.setOtherRules(req.getOtherRules());

        hotelPolicyRepository.save(p);
        eventPublisher.publishEvent(new HotelChangedEvent(hotelId, HotelChangedEvent.ChangeType.UPDATED));
        return toPolicyDto(p);
    }

    private LocalTime parseTime(String str) {
        try {
            if (str.length() == 5) return LocalTime.parse(str + ":00");
            return LocalTime.parse(str);
        } catch (Exception e) {
            return LocalTime.of(14, 0);
        }
    }

    private HotelDto toHotelDto(Hotel h) {
        List<HotelImage> images = hotelImageRepository.findByHotelIdOrderBySortOrderAscIdAsc(h.getId());
        List<HotelImageDto> imageDtos = images.stream().map(img -> HotelImageDto.builder()
                .id(img.getId())
                .url(img.getUrl())
                .caption(img.getCaption())
                .primary(img.isPrimaryImage())
                .sortOrder(img.getSortOrder())
                .build()
        ).collect(Collectors.toList());

        List<Long> amenityIds = h.getAmenities() != null
                ? h.getAmenities().stream().map(Amenity::getId).collect(Collectors.toList())
                : new ArrayList<>();

        return HotelDto.builder()
                .id(h.getId())
                .partnerProfileId(h.getPartnerProfileId())
                .destinationId(h.getDestination() != null ? h.getDestination().getId() : null)
                .name(h.getName())
                .slug(h.getSlug())
                .address(h.getAddress())
                .latitude(h.getLatitude())
                .longitude(h.getLongitude())
                .starRating(h.getStarRating())
                .description(h.getDescription())
                .checkInTime(h.getCheckInTime())
                .checkOutTime(h.getCheckOutTime())
                .distanceToCenterKm(h.getDistanceToCenterKm())
                .approvalStatus(mapApprovalStatus(h.getApprovalStatus()))
                .rejectReason(h.getRejectReason())
                .active(h.isActive())
                .avgRating(h.getAvgRating())
                .reviewCount(h.getReviewCount())
                .amenityIds(amenityIds)
                .images(imageDtos)
                .build();
    }

    private HotelPolicyDto toPolicyDto(HotelPolicy p) {
        return HotelPolicyDto.builder()
                .checkInFrom(p.getCheckInFrom() != null ? p.getCheckInFrom().toString().substring(0, 5) : "14:00")
                .checkInUntil(p.getCheckInUntil() != null ? p.getCheckInUntil().toString().substring(0, 5) : "23:00")
                .checkOutUntil(p.getCheckOutUntil() != null ? p.getCheckOutUntil().toString().substring(0, 5) : "12:00")
                .freeCancelBeforeHours(p.getFreeCancelBeforeHours())
                .cancellationFeePercent(p.getCancellationFeePercent())
                .refundable(p.isRefundable())
                .allowPayAtHotel(p.isAllowPayAtHotel())
                .requireManualCancelApproval(p.isRequireManualCancelApproval())
                .childPolicy(p.getChildPolicy())
                .petPolicy(p.getPetPolicy())
                .otherRules(p.getOtherRules())
                .build();
    }

    private PartnerApprovalStatus mapApprovalStatus(ApprovalStatus s) {
        if (s == null) return PartnerApprovalStatus.PENDING;
        try {
            return PartnerApprovalStatus.valueOf(s.name());
        } catch (Exception e) {
            return PartnerApprovalStatus.PENDING;
        }
    }
}
