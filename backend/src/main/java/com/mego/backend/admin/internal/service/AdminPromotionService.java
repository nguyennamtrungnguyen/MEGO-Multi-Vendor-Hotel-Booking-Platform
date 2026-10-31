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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminPromotionService {

    private final PromotionVoucherRepository promotionVoucherRepository;
    private final AdminAuditLogService auditLogService;

    // Bộ nhớ cache cho các chiến dịch sàn toàn hệ thống (system-wide campaigns)
    private final ConcurrentHashMap<String, AdminPromotionDto> systemCampaigns = new ConcurrentHashMap<>();

    private void initDefaultCampaignsIfEmpty() {
        if (!systemCampaigns.isEmpty()) return;

        AdminPromotionDto c1 = AdminPromotionDto.builder()
                .id("c-01")
                .code("MEGOCLUBVIP")
                .name("Tri ân Hội viên MeGo Club VIP")
                .tierBadge("Gold / Platinum")
                .scopeBadge("Đặc quyền VIP • Toàn quốc")
                .discountType("percent")
                .discountDisplay("Giảm 20%")
                .discountMaxDisplay("Tối đa 1.000.000đ")
                .minSpendDisplay("Từ 3.000.000đ (Khách sạn 4* - 5*)")
                .usageCount(1200)
                .usageLimit(2000)
                .usagePercent(60.0)
                .budgetUsedDisplay("850 Tr")
                .budgetTotalDisplay("1.5 Tỷ")
                .status("active")
                .build();

        AdminPromotionDto c2 = AdminPromotionDto.builder()
                .id("c-02")
                .code("FLASHWEEKEND")
                .name("Flash Sale Cuối Tuần Bùng Nổ")
                .tierBadge("Flash Sale 48H")
                .scopeBadge("Mọi khách hàng • Cháy kho nhanh")
                .discountType("fixed")
                .discountDisplay("Giảm 250.000đ")
                .discountMaxDisplay("Cố định tiền mặt")
                .minSpendDisplay("Từ 1.200.000đ (Check-in Thứ 6 - CN)")
                .usageCount(9980)
                .usageLimit(10000)
                .usagePercent(99.8)
                .budgetUsedDisplay("2.49 Tỷ")
                .budgetTotalDisplay("2.5 Tỷ")
                .warningAlert("Cảnh báo: Sắp hết lượt!")
                .status("active")
                .build();

        AdminPromotionDto c3 = AdminPromotionDto.builder()
                .id("c-03")
                .code("STAYCATION50K")
                .name("Ưu đãi Đặt Phòng Homestay & Boutique")
                .tierBadge("Nội thành Hà Nội & HCM")
                .scopeBadge("Đơn trong ngày / Staycation")
                .discountType("fixed")
                .discountDisplay("Giảm 50.000đ")
                .discountMaxDisplay("Cố định / đơn")
                .minSpendDisplay("Từ 800.000đ (Áp dụng Homestay)")
                .usageCount(490)
                .usageLimit(1000)
                .usagePercent(49.0)
                .budgetUsedDisplay("22.5 Tr")
                .budgetTotalDisplay("50 Tr")
                .status("active")
                .build();

        AdminPromotionDto c4 = AdminPromotionDto.builder()
                .id("c-04")
                .code("AUTUMNLUXURY")
                .name("Mùa Thu Vàng Nghỉ Dưỡng Cao Cấp")
                .tierBadge("Chiến dịch Q4")
                .scopeBadge("Resort & Spa 5 Sao")
                .discountType("percent")
                .discountDisplay("Giảm 18%")
                .discountMaxDisplay("Tối đa 2.000.000đ")
                .minSpendDisplay("Từ 5.000.000đ (Gói nghỉ dưỡng cao cấp)")
                .usageCount(0)
                .usageLimit(3000)
                .usagePercent(0)
                .budgetUsedDisplay("0 đ")
                .budgetTotalDisplay("3.0 Tỷ")
                .status("scheduled")
                .build();

        systemCampaigns.put(c1.getId(), c1);
        systemCampaigns.put(c2.getId(), c2);
        systemCampaigns.put(c3.getId(), c3);
        systemCampaigns.put(c4.getId(), c4);
    }

    public List<AdminPromotionDto> getAllPromotions() {
        initDefaultCampaignsIfEmpty();
        return new ArrayList<>(systemCampaigns.values());
    }

    @Transactional
    public AdminPromotionDto createPromotion(AdminPromotionRequest request, String adminEmail) {
        initDefaultCampaignsIfEmpty();

        String id = "c-" + UUID.randomUUID().toString().substring(0, 8);
        AdminPromotionDto dto = AdminPromotionDto.builder()
                .id(id)
                .code(request.getCode().toUpperCase().trim())
                .name(request.getName().trim())
                .tierBadge(request.getTierBadge())
                .scopeBadge(request.getScopeBadge())
                .discountType(request.getDiscountType())
                .discountDisplay(request.getDiscountDisplay())
                .discountMaxDisplay(request.getDiscountMaxDisplay())
                .minSpendDisplay(request.getMinSpendDisplay())
                .usageCount(0)
                .usageLimit(request.getUsageLimit() > 0 ? request.getUsageLimit() : 1000)
                .usagePercent(0.0)
                .budgetUsedDisplay("0 đ")
                .budgetTotalDisplay(request.getBudgetTotalDisplay())
                .status(request.getStatus() != null ? request.getStatus() : "active")
                .build();

        systemCampaigns.put(id, dto);

        // Lưu vào PromotionVoucher DB để khách hàng có thể áp dụng mã
        try {
            PromotionVoucher voucher = PromotionVoucher.builder()
                    .scope(VoucherScope.PLATFORM)
                    .name(dto.getName())
                    .code(dto.getCode())
                    .type("percent".equalsIgnoreCase(dto.getDiscountType()) ? VoucherType.PERCENT : VoucherType.FIXED_AMOUNT)
                    .value(BigDecimal.valueOf(100000))
                    .startDate(LocalDate.now())
                    .endDate(LocalDate.now().plusMonths(3))
                    .usageLimit(dto.getUsageLimit())
                    .usedCount(0)
                    .active("active".equals(dto.getStatus()))
                    .build();
            promotionVoucherRepository.save(voucher);
        } catch (Exception e) {
            log.warn("Lưu voucher DB không thành công (tiếp tục với cache): {}", e.getMessage());
        }

        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                "Tạo Chiến Dịch Voucher",
                "PROMOTION",
                dto.getCode(),
                "Đã khởi tạo chiến dịch marketing: " + dto.getName() + " (" + dto.getCode() + ")"
        );

        return dto;
    }

    public AdminPromotionDto toggleStatus(String id, String adminEmail) {
        initDefaultCampaignsIfEmpty();
        AdminPromotionDto item = systemCampaigns.get(id);
        if (item == null) {
            throw new IllegalArgumentException("Không tìm thấy chiến dịch có mã: " + id);
        }

        String newStatus = "active".equals(item.getStatus()) ? "paused" : "active";
        item.setStatus(newStatus);
        systemCampaigns.put(id, item);

        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                "active".equals(newStatus) ? "Kích hoạt Voucher" : "Tạm dừng Voucher",
                "PROMOTION",
                item.getCode(),
                "Thay đổi trạng thái chiến dịch " + item.getName() + " thành " + newStatus
        );

        return item;
    }

    public void deletePromotion(String id, String adminEmail) {
        initDefaultCampaignsIfEmpty();
        AdminPromotionDto removed = systemCampaigns.remove(id);
        if (removed != null) {
            auditLogService.logAction(
                    adminEmail != null ? adminEmail : "admin@mego.vn",
                    "Xóa Chiến Dịch Voucher",
                    "PROMOTION",
                    removed.getCode(),
                    "Đã xóa chiến dịch: " + removed.getName()
            );
        }
    }
}

