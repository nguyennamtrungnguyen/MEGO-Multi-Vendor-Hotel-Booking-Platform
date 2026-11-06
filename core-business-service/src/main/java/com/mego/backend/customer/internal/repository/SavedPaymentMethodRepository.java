package com.mego.backend.customer.internal.repository;

import com.mego.backend.customer.internal.entity.SavedPaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SavedPaymentMethodRepository extends JpaRepository<SavedPaymentMethod, Long> {

    List<SavedPaymentMethod> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<SavedPaymentMethod> findByIdAndUserId(Long id, Long userId);
}

