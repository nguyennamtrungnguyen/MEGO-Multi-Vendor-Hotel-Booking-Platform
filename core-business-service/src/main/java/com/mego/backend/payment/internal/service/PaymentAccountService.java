package com.mego.backend.payment.internal.service;

import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.partner.internal.service.PartnerAuthHelper;
import com.mego.backend.payment.internal.dto.HotelPaymentAccountDto;
import com.mego.backend.payment.internal.entity.HotelPaymentAccount;
import com.mego.backend.payment.internal.repository.HotelPaymentAccountRepository;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class PaymentAccountService {

    private final HotelPaymentAccountRepository accountRepository;
    private final PartnerAuthHelper partnerAuthHelper;

    @Transactional(readOnly = true)
    public HotelPaymentAccountDto getPartnerAccount(Long hotelId) {
        partnerAuthHelper.requireOwnedHotel(hotelId);
        HotelPaymentAccount acc = accountRepository.findByHotelId(hotelId)
                .orElseThrow(() -> new ResourceNotFoundException("Khách sạn chưa cấu hình tài khoản nhận tiền."));
        return toDto(acc);
    }

    @Transactional
    public HotelPaymentAccountDto upsertPartnerAccount(Long hotelId, HotelPaymentAccountDto req) {
        partnerAuthHelper.requirePermission(PartnerPermission.FINANCE_PAYOUT);
        partnerAuthHelper.requireOwnedHotel(hotelId);

        HotelPaymentAccount acc = accountRepository.findByHotelId(hotelId)
                .orElseGet(() -> HotelPaymentAccount.builder().hotelId(hotelId).build());

        acc.setBankCode(req.getBankCode().trim().toUpperCase());
        acc.setBankName(req.getBankName().trim());
        acc.setAccountNo(req.getAccountNo().trim());
        acc.setAccountName(req.getAccountName().trim().toUpperCase());
        acc.setQrImageUrl(req.getQrImageUrl() != null && !req.getQrImageUrl().isBlank()
                ? req.getQrImageUrl().trim()
                : null);

        HotelPaymentAccount saved = accountRepository.save(acc);
        return toDto(saved);
    }

    public String buildQrUrl(String qrImageUrl, String bankCode, String accountNo, String accountName, long amount, String transferContent) {
        if (qrImageUrl != null && !qrImageUrl.isBlank()) {
            return qrImageUrl;
        }
        String safeBank = urlEncode(bankCode != null ? bankCode.trim() : "");
        String safeAcc = urlEncode(accountNo != null ? accountNo.trim() : "");
        String safeAddInfo = urlEncode(transferContent != null ? transferContent : "");
        String safeAccName = urlEncode(accountName != null ? accountName : "");
        return "https://img.vietqr.io/image/" + safeBank + "-" + safeAcc + "-compact2.png"
                + "?amount=" + amount
                + "&addInfo=" + safeAddInfo
                + "&accountName=" + safeAccName;
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private HotelPaymentAccountDto toDto(HotelPaymentAccount acc) {
        return HotelPaymentAccountDto.builder()
                .hotelId(acc.getHotelId())
                .bankCode(acc.getBankCode())
                .bankName(acc.getBankName())
                .accountNo(acc.getAccountNo())
                .accountName(acc.getAccountName())
                .qrImageUrl(acc.getQrImageUrl())
                .updatedAt(acc.getUpdatedAt())
                .build();
    }
}
