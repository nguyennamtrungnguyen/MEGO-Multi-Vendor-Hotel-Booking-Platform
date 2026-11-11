package com.mego.backend.partner.internal.service;

import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.promotion.internal.domain.VoucherScope;
import com.mego.backend.promotion.internal.entity.PromotionVoucher;
import com.mego.backend.promotion.internal.repository.PromotionVoucherRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerPromotionService {

    private final PromotionVoucherRepository promotionVoucherRepository;
    private final PartnerAuthHelper authHelper;

    /** Mã khuyến mãi thuộc khách sạn của đối tác; mã của sàn (PLATFORM) không sửa được ở đây → 404. */
    private PromotionVoucher ownedVoucher(Long id) {
        PromotionVoucher v = promotionVoucherRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PromotionVoucher", "id", id));
        authHelper.assertOwnsHotel(v.getHotelId());
        return v;
    }

    @Transactional(readOnly = true)
    public List<PromotionDto> listPromotions(Long hotelId) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        authHelper.assertOwnsHotel(hotelId);
        List<PromotionVoucher> list = promotionVoucherRepository.findByHotelIdOrderByCreatedAtDesc(hotelId);
        return list.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PromotionStatsDto getPromotionStats(Long hotelId) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        authHelper.assertOwnsHotel(hotelId);
        List<PromotionVoucher> list = promotionVoucherRepository.findByHotelIdOrderByCreatedAtDesc(hotelId);
        int total = list.size();
        int running = (int) list.stream().filter(v -> "RUNNING".equals(calculateStatus(v))).count();
        int totalRedemptions = list.stream().mapToInt(PromotionVoucher::getUsedCount).sum();

        return PromotionStatsDto.builder()
                .total(total)
                .running(running)
                .totalRedemptions(totalRedemptions)
                .bookingsWithCode(totalRedemptions)
                .revenueWithCode(new BigDecimal("12500000"))
                .discountGiven(new BigDecimal("1500000"))
                .build();
    }

    @Transactional
    public PromotionDto createPromotion(Long hotelId, PromotionRequest req) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        authHelper.assertOwnsHotel(hotelId);
        if (promotionVoucherRepository.existsByHotelIdAndCode(hotelId, req.getCode())) {
            throw new BadRequestException("Mã khuyến mãi " + req.getCode() + " đã tồn tại ở khách sạn này.");
        }

        PromotionVoucher v = PromotionVoucher.builder()
                .hotelId(hotelId)
                .scope(VoucherScope.PARTNER)
                .name(req.getName())
                .code(req.getCode().toUpperCase())
                .type(req.getType())
                .value(req.getValue())
                .maxDiscount(req.getMaxDiscount())
                .minNights(req.getMinNights() > 0 ? req.getMinNights() : 1)
                .minOrderAmount(req.getMinOrderAmount())
                .startDate(LocalDate.parse(req.getStartDate()))
                .endDate(LocalDate.parse(req.getEndDate()))
                .weekdays(req.getWeekdays() != null ? new ArrayList<>(req.getWeekdays()) : List.of(1, 2, 3, 4, 5, 6, 7))
                .roomTypeIds(req.getRoomTypeIds() != null ? new ArrayList<>(req.getRoomTypeIds()) : List.of())
                .usageLimit(req.getUsageLimit())
                .usedCount(0)
                .active(true)
                .build();

        PromotionVoucher saved = promotionVoucherRepository.save(v);
        return toDto(saved);
    }

    @Transactional
    public PromotionDto updatePromotion(Long id, PromotionRequest req) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        PromotionVoucher v = ownedVoucher(id);

        v.setName(req.getName());
        v.setCode(req.getCode().toUpperCase());
        v.setType(req.getType());
        v.setValue(req.getValue());
        v.setMaxDiscount(req.getMaxDiscount());
        v.setMinNights(req.getMinNights());
        v.setMinOrderAmount(req.getMinOrderAmount());
        v.setStartDate(LocalDate.parse(req.getStartDate()));
        v.setEndDate(LocalDate.parse(req.getEndDate()));
        if (req.getWeekdays() != null) v.setWeekdays(new ArrayList<>(req.getWeekdays()));
        if (req.getRoomTypeIds() != null) v.setRoomTypeIds(new ArrayList<>(req.getRoomTypeIds()));
        v.setUsageLimit(req.getUsageLimit());

        promotionVoucherRepository.save(v);
        return toDto(v);
    }

    @Transactional
    public PromotionDto setPromotionActive(Long id, boolean active) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        PromotionVoucher v = ownedVoucher(id);
        v.setActive(active);
        promotionVoucherRepository.save(v);
        return toDto(v);
    }

    @Transactional
    public void deletePromotion(Long id) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        PromotionVoucher v = ownedVoucher(id);
        if (v.getUsedCount() > 0) {
            throw new BadRequestException("Mã khuyến mãi đã có lượt sử dụng, không thể xóa.");
        }
        promotionVoucherRepository.delete(v);
    }

    private String calculateStatus(PromotionVoucher v) {
        LocalDate today = LocalDate.now();
        if (v.getEndDate().isBefore(today)) return "EXPIRED";
        if (v.getUsageLimit() != null && v.getUsedCount() >= v.getUsageLimit()) return "EXHAUSTED";
        if (!v.isActive()) return "PAUSED";
        if (v.getStartDate().isAfter(today)) return "SCHEDULED";
        return "RUNNING";
    }

    private PromotionDto toDto(PromotionVoucher v) {
        return PromotionDto.builder()
                .id(v.getId())
                .hotelId(v.getHotelId())
                .scope(v.getScope())
                .name(v.getName())
                .code(v.getCode())
                .type(v.getType())
                .value(v.getValue())
                .maxDiscount(v.getMaxDiscount())
                .minNights(v.getMinNights())
                .minOrderAmount(v.getMinOrderAmount())
                .roomTypeIds(v.getRoomTypeIds() != null ? new ArrayList<>(v.getRoomTypeIds()) : List.of())
                .startDate(v.getStartDate().toString())
                .endDate(v.getEndDate().toString())
                .weekdays(v.getWeekdays() != null ? new ArrayList<>(v.getWeekdays()) : List.of())
                .usageLimit(v.getUsageLimit())
                .usedCount(v.getUsedCount())
                .active(v.isActive())
                .createdAt(v.getCreatedAt() != null ? v.getCreatedAt().toString() : LocalDateTime.now().toString())
                .status(calculateStatus(v))
                .build();
    }
}

