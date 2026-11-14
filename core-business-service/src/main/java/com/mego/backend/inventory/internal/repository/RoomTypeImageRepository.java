package com.mego.backend.inventory.internal.repository;

import com.mego.backend.inventory.internal.entity.RoomTypeImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Repository cho {@link RoomTypeImage}.
 */
@Repository
public interface RoomTypeImageRepository extends JpaRepository<RoomTypeImage, Long> {

    /** Lấy tất cả ảnh của loại phòng, sắp xếp theo sortOrder. */
    List<RoomTypeImage> findByRoomTypeIdOrderBySortOrderAscIdAsc(Long roomTypeId);

    @Query("""
            SELECT image
            FROM RoomTypeImage image
            WHERE image.roomType.id IN :roomTypeIds
            ORDER BY image.roomType.id ASC, image.sortOrder ASC, image.id ASC
            """)
    List<RoomTypeImage> findOrderedByRoomTypeIds(@Param("roomTypeIds") Collection<Long> roomTypeIds);
}
