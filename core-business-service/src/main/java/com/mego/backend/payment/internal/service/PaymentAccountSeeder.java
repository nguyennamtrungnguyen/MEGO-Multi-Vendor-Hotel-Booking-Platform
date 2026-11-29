package com.mego.backend.payment.internal.service;

import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.payment.internal.entity.HotelPaymentAccount;
import com.mego.backend.payment.internal.repository.HotelPaymentAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Seed dữ liệu mẫu tài khoản nhận tiền chuyển khoản cho các khách sạn hiện có (non-destructive).
 * Dữ liệu test mẫu (không phải tài khoản thật).
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class PaymentAccountSeeder {

    private final HotelRepository hotelRepository;
    private final HotelPaymentAccountRepository paymentAccountRepository;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedMissingHotelPaymentAccounts() {
        List<Hotel> hotels = hotelRepository.findAll();
        int created = 0;
        for (Hotel hotel : hotels) {
            if (paymentAccountRepository.findByHotelId(hotel.getId()).isEmpty()) {
                paymentAccountRepository.save(HotelPaymentAccount.builder()
                        .hotelId(hotel.getId())
                        .bankCode("VCB")
                        .bankName("Vietcombank (Demo)")
                        .accountNo("9999000" + String.format("%04d", hotel.getId()))
                        .accountName("MEGO HOTEL " + hotel.getId())
                        .qrImageUrl(null)
                        .build());
                created++;
            }
        }
        if (created > 0) {
            log.info("[PaymentAccountSeeder] Đã seed {} tài khoản chuyển khoản mẫu cho khách sạn.", created);
        }
    }
}
