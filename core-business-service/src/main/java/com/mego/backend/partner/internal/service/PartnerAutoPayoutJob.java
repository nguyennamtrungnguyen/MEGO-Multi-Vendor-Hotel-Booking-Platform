package com.mego.backend.partner.internal.service;

import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Khách thanh toán vào MeGo nên MeGo giữ tiền. Định kỳ, với mỗi đối tác đã duyệt, MeGo chuyển số dư khả dụng
 * (doanh thu các đơn khách đã trả phòng, trừ hoa hồng) vào tài khoản ngân hàng của đối tác.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PartnerAutoPayoutJob {

    private final PartnerProfileRepository partnerProfileRepository;
    private final PartnerFinanceService financeService;

    @Scheduled(fixedDelayString = "${mego.payout.auto-check-ms:60000}", initialDelay = 45000)
    public void payOutCompletedStays() {
        for (PartnerProfile profile : partnerProfileRepository.findAll()) {
            if (profile.getApprovalStatus() != PartnerApprovalStatus.APPROVED) continue;
            try {
                financeService.autoPayout(profile.getId());
            } catch (Exception e) {
                log.warn("[PartnerAutoPayoutJob] Không chuyển được tiền cho đối tác {}: {}", profile.getId(), e.getMessage());
            }
        }
    }
}
