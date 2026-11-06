package com.mego.backend.inventory.internal.repository;

import com.mego.backend.inventory.internal.entity.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository cho {@link RoomType}.
 */
@Repository
public interface RoomTypeRepository extends JpaRepository<RoomType, Long> {

    /**
     * Lấy các loại phòng đang hoạt động của khách sạn.
     * Dùng cho trang chi tiết khách sạn và tìm kiếm.
     */
    List<RoomType> findByHotelIdAndActiveTrue(Long hotelId);

    /** Lấy tất cả loại phòng của khách sạn (kể cả inactive – dùng cho partner dashboard). */
    List<RoomType> findByHotelId(Long hotelId);

    /** Lấy phòng có giá cơ bản thấp nhất để hiển thị giá từ ... */
    java.util.Optional<RoomType> findFirstByHotelIdAndActiveTrueOrderByBasePriceAsc(Long hotelId);
}
