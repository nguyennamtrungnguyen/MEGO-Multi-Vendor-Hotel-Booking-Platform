package com.mego.backend.payment.internal.repository;

import com.mego.backend.payment.internal.entity.HotelPaymentAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface HotelPaymentAccountRepository extends JpaRepository<HotelPaymentAccount, Long> {
    Optional<HotelPaymentAccount> findByHotelId(Long hotelId);
}
