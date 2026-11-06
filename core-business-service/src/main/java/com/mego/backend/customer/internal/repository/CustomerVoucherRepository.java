package com.mego.backend.customer.internal.repository;

import com.mego.backend.customer.internal.entity.CustomerVoucher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerVoucherRepository extends JpaRepository<CustomerVoucher, Long> {

    List<CustomerVoucher> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<CustomerVoucher> findByUserIdAndCode(Long userId, String code);
}

