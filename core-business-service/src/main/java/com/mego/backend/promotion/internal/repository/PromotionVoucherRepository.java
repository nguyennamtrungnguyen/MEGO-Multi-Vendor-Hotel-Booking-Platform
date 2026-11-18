package com.mego.backend.promotion.internal.repository;

import com.mego.backend.promotion.internal.domain.VoucherScope;
import com.mego.backend.promotion.internal.entity.PromotionVoucher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PromotionVoucherRepository extends JpaRepository<PromotionVoucher, Long> {
    List<PromotionVoucher> findByHotelIdOrderByCreatedAtDesc(Long hotelId);
    List<PromotionVoucher> findByHotelIdInAndActiveTrueAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            List<Long> hotelIds, LocalDate startDate, LocalDate endDate);
    Optional<PromotionVoucher> findByHotelIdAndCode(Long hotelId, String code);
    boolean existsByHotelIdAndCode(Long hotelId, String code);
    List<PromotionVoucher> findByCodeIgnoreCase(String code);

    List<PromotionVoucher> findByScopeOrderByCreatedAtDesc(VoucherScope scope);
    List<PromotionVoucher> findAllByOrderByCreatedAtDesc();
    Optional<PromotionVoucher> findByCodeAndScope(String code, VoucherScope scope);
    Optional<PromotionVoucher> findFirstByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}

