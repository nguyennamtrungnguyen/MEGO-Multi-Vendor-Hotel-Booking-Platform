package com.mego.backend.customer.internal.repository;

import com.mego.backend.customer.internal.entity.CustomerWishlist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerWishlistRepository extends JpaRepository<CustomerWishlist, Long> {

    List<CustomerWishlist> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<CustomerWishlist> findByUserIdAndHotelId(Long userId, String hotelId);

    void deleteByUserIdAndHotelId(Long userId, String hotelId);
}

