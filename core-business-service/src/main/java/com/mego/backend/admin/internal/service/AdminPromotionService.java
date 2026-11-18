package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminPromotionDto;
import com.mego.backend.admin.internal.dto.AdminPromotionRequest;
import com.mego.backend.promotion.internal.domain.VoucherScope;
import com.mego.backend.promotion.internal.domain.VoucherType;
import com.mego.backend.promotion.internal.entity.PromotionVoucher;
import com.mego.backend.promotion.internal.repository.PromotionVoucherRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminPromotionService {

    private final PromotionVoucherRepository promotionVoucherRepository;
    private final AdminAuditLogService auditLogService;

    private static final DecimalFormat VND_FORMAT;
    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.GERMANY);
        symbols.setGroupingSeparator('.');
        VND_FORMAT = new DecimalFormat("#,###", symbols);
    }

    private static String formatMoney(BigDecimal amount) {
        if (amount == null) return "0 đ";
        long val = amount.longValue();
        if (val >= 1_000_000_000L) {
            double billions = val / 1_000_000_000.0;
            return String.format(Locale.US, "%.2f Tỷ", billions).replace(".00", "") + " đ";
        } else if (val >= 1_000_000L) {
            double millions = val / 1_000_000.0;
            return String.format(Locale.US, "%.1f Tr", millions).replace(".0", "") + " đ";
        }
        return VND_FORMAT.format(val) + " đ";
    }

    private AdminPromotionDto mapToDto(PromotionVoucher v) {
        String discountType = v.getType() == VoucherType.PERCENT ? "percent" : "fixed";
        
        String discountDisplay;
        if (v.getType() == VoucherType.PERCENT) {
            discountDisplay = "Giảm " + (v.getValue() != null ? v.getValue().setScale(0, RoundingMode.HALF_UP).toPlainString() : "0") + "%";
        } else {
            discountDisplay = "Giảm " + (v.getValue() != null ? VND_FORMAT.format(v.getValue()) + "đ" : "0đ");
        }

        String discountMaxDisplay;
        if (v.getMaxDiscount() != null && v.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0) {
            discountMaxDisplay = "Tối đa " + VND_FORMAT.format(v.getMaxDiscount()) + "đ";
        } else if (v.getType() == VoucherType.PERCENT) {
            discountMaxDisplay = "Không giới hạn trần";
        } else {
            discountMaxDisplay = "Cố định tiền mặt";
        }

        String minSpendDisplay;
        if (v.getMinOrderAmount() != null && v.getMinOrderAmount().compareTo(BigDecimal.ZERO) > 0) {
            minSpendDisplay = "Từ " + VND_FORMAT.format(v.getMinOrderAmount()) + "đ";
        } else {
            minSpendDisplay = "Không giới hạn đơn";
        }

        int usageCount = v.getUsedCount();
        int usageLimit = v.getUsageLimit() != null && v.getUsageLimit() > 0 ? v.getUsageLimit() : 1000;
        double usagePercent = Math.min(100.0, Math.round(((double) usageCount / usageLimit) * 1000.0) / 10.0);

        // Ước tính ngân sách thực tế từ mức giảm và số lượt dùng
        BigDecimal avgDiscountPerUnit;
        if (v.getType() == VoucherType.PERCENT) {
            if (v.getMaxDiscount() != null && v.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0) {
                avgDiscountPerUnit = v.getMaxDiscount().multiply(BigDecimal.valueOf(0.75));
            } else {
                avgDiscountPerUnit = BigDecimal.valueOf(150000);
            }
        } else {
            avgDiscountPerUnit = v.getValue() != null ? v.getValue() : BigDecimal.valueOf(100000);
        }

        BigDecimal budgetTotal = avgDiscountPerUnit.multiply(BigDecimal.valueOf(usageLimit));
        BigDecimal budgetUsed = avgDiscountPerUnit.multiply(BigDecimal.valueOf(usageCount));

        LocalDate today = LocalDate.now();
        String status;
        if (!v.isActive()) {
            status = "paused";
        } else if (v.getEndDate() != null && today.isAfter(v.getEndDate())) {
            status = "expired";
        } else if (v.getStartDate() != null && today.isBefore(v.getStartDate())) {
            status = "scheduled";
        } else {
            status = "active";
        }

        String warningAlert = null;
        if (usagePercent >= 90.0) {
            warningAlert = "Cảnh báo: Đã dùng > " + usagePercent + "% hạn mức!";
        }

        String scopeBadge = v.getScope() == VoucherScope.PLATFORM ? "Toàn sàn MeGo" : "Khách sạn đối tác";
        String tierBadge = v.getType() == VoucherType.PERCENT ? "Ưu đãi % Giá trị" : "Trợ giá Trực tiếp";

        return AdminPromotionDto.builder()
                .id(String.valueOf(v.getId()))
                .code(v.getCode())
                .name(v.getName())
                .description(v.getName())
                .tierBadge(tierBadge)
                .scopeBadge(scopeBadge)
                .scope(v.getScope() != null ? v.getScope().name() : "PLATFORM")
                .discountType(discountType)
                .discountValue(v.getValue())
                .maxDiscount(v.getMaxDiscount())
                .minOrderAmount(v.getMinOrderAmount())
                .minNights(v.getMinNights())
                .discountDisplay(discountDisplay)
                .discountMaxDisplay(discountMaxDisplay)
                .minSpendDisplay(minSpendDisplay)
                .usageCount(usageCount)
                .usageLimit(usageLimit)
                .usagePercent(usagePercent)
                .budgetTotal(budgetTotal)
                .budgetUsed(budgetUsed)
                .budgetUsedDisplay(formatMoney(budgetUsed))
                .budgetTotalDisplay(formatMoney(budgetTotal))
                .warningAlert(warningAlert)
                .status(status)
                .active(v.isActive())
                .startDate(v.getStartDate())
                .endDate(v.getEndDate())
                .targetAudience("ALL")
                .accommodationType("ALL")
                .createdAt(v.getCreatedAt() != null ? v.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null)
                .build();
    }

    public List<AdminPromotionDto> getAllPromotions() {
        List<PromotionVoucher> vouchers = promotionVoucherRepository.findAllByOrderByCreatedAtDesc();
        List<AdminPromotionDto> result = new ArrayList<>();
        for (PromotionVoucher v : vouchers) {
            result.add(mapToDto(v));
        }
        return result;
    }

    @Transactional
    public AdminPromotionDto createPromotion(AdminPromotionRequest request, String adminEmail) {
        String code = request.getCode() != null ? request.getCode().trim().toUpperCase() : "";
        if (code.isBlank()) {
            throw new IllegalArgumentException("Mã voucher không được để trống!");
        }

        if (promotionVoucherRepository.existsByCodeIgnoreCase(code)) {
            throw new IllegalArgumentException("Mã khuyến mãi '" + code + "' đã tồn tại trên hệ thống!");
        }

        VoucherType type = "percent".equalsIgnoreCase(request.getDiscountType()) ? VoucherType.PERCENT : VoucherType.FIXED_AMOUNT;

        BigDecimal discountValue = request.getDiscountValue();
        if (discountValue == null || discountValue.compareTo(BigDecimal.ZERO) <= 0) {
            // Cố gắng parse từ discountDisplay nếu có
            if (request.getDiscountDisplay() != null) {
                String clean = request.getDiscountDisplay().replaceAll("[^0-9]", "");
                if (!clean.isBlank()) {
                    discountValue = new BigDecimal(clean);
                }
            }
            if (discountValue == null) {
                discountValue = type == VoucherType.PERCENT ? BigDecimal.valueOf(10) : BigDecimal.valueOf(100000);
            }
        }

        BigDecimal maxDiscount = request.getMaxDiscount();
        BigDecimal minOrderAmount = request.getMinOrderAmount();
        int minNights = request.getMinNights() != null && request.getMinNights() > 0 ? request.getMinNights() : 1;
        int usageLimit = request.getUsageLimit() > 0 ? request.getUsageLimit() : 1000;

        LocalDate startDate = request.getStartDate() != null ? request.getStartDate() : LocalDate.now();
        LocalDate endDate = request.getEndDate() != null ? request.getEndDate() : startDate.plusMonths(2);

        boolean active = !"paused".equalsIgnoreCase(request.getStatus());

        PromotionVoucher voucher = PromotionVoucher.builder()
                .scope(VoucherScope.PLATFORM)
                .hotelId(null)
                .name(request.getName() != null && !request.getName().isBlank() ? request.getName().trim() : ("Ưu đãi " + code))
                .code(code)
                .type(type)
                .value(discountValue)
                .maxDiscount(maxDiscount)
                .minOrderAmount(minOrderAmount)
                .minNights(minNights)
                .startDate(startDate)
                .endDate(endDate)
                .usageLimit(usageLimit)
                .usedCount(0)
                .active(active)
                .build();

        PromotionVoucher saved = promotionVoucherRepository.save(voucher);

        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                "Tạo Chiến Dịch Voucher",
                "PROMOTION",
                saved.getCode(),
                "Đã khởi tạo chiến dịch marketing: " + saved.getName() + " (" + saved.getCode() + ")"
        );

        return mapToDto(saved);
    }

    @Transactional
    public AdminPromotionDto toggleStatus(String id, String adminEmail) {
        PromotionVoucher voucher = findVoucherByIdOrCode(id);
        voucher.setActive(!voucher.isActive());
        PromotionVoucher saved = promotionVoucherRepository.save(voucher);

        String newStatus = saved.isActive() ? "Kích hoạt Voucher" : "Tạm dừng Voucher";
        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                newStatus,
                "PROMOTION",
                saved.getCode(),
                "Thay đổi trạng thái chiến dịch " + saved.getName() + " thành " + (saved.isActive() ? "active" : "paused")
        );

        return mapToDto(saved);
    }

    @Transactional
    public void deletePromotion(String id, String adminEmail) {
        PromotionVoucher voucher = findVoucherByIdOrCode(id);
        String code = voucher.getCode();
        String name = voucher.getName();
        promotionVoucherRepository.delete(voucher);

        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                "Xóa Chiến Dịch Voucher",
                "PROMOTION",
                code,
                "Đã xóa chiến dịch: " + name + " (" + code + ")"
        );
    }

    private PromotionVoucher findVoucherByIdOrCode(String id) {
        try {
            Long numericId = Long.parseLong(id.replace("c-", "").replace("C-", ""));
            Optional<PromotionVoucher> opt = promotionVoucherRepository.findById(numericId);
            if (opt.isPresent()) return opt.get();
        } catch (NumberFormatException ignored) {}

        return promotionVoucherRepository.findFirstByCodeIgnoreCase(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chiến dịch voucher: " + id));
    }
}

