package com.mego.backend.hotel.internal.repository;

import com.mego.backend.hotel.internal.entity.HotelVector;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HotelVectorRepository extends JpaRepository<HotelVector, Long> {

    Optional<HotelVector> findByHotelId(Long hotelId);

    List<HotelVector> findByActiveTrue();

    void deleteByHotelId(Long hotelId);
}
