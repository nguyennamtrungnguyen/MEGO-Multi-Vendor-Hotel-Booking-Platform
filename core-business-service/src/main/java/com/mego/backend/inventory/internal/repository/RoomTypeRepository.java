package com.mego.backend.inventory.internal.repository;

import com.mego.backend.inventory.internal.entity.RoomType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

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

    @Query("""
            SELECT roomType.id, amenityId
            FROM RoomType roomType
            JOIN roomType.amenityIds amenityId
            WHERE roomType.id IN :roomTypeIds
            ORDER BY roomType.id ASC, amenityId ASC
            """)
    List<Object[]> findAmenityIdsByRoomTypeIds(@Param("roomTypeIds") Collection<Long> roomTypeIds);

    /**
     * Khóa ghi dòng hạng phòng. Đặt đơn khóa hạng phòng TRƯỚC khi tạo/khóa các đêm tồn kho, để mọi đơn cùng hạng phòng đi qua theo
     * thứ tự: người sau chờ người trước. Nhờ vậy nhiều người đặt cùng lúc không đụng nhau khi tạo dòng tồn kho còn thiếu và không
     * bị khóa chéo (deadlock) khi nâng khóa đọc thành khóa ghi trên cùng các đêm.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select rt from RoomType rt where rt.id = :id")
    Optional<RoomType> findByIdForUpdate(@Param("id") Long id);
}
