package com.mego.backend.inventory.internal.repository;

import com.mego.backend.inventory.internal.entity.Room;
import com.mego.backend.inventory.internal.domain.RoomStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository cho {@link Room} (phòng vật lý).
 */
@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {

    /** Lấy danh sách phòng vật lý theo loại phòng. */
    List<Room> findByRoomTypeId(Long roomTypeId);

    /** Lấy danh sách phòng theo loại phòng và trạng thái. */
    List<Room> findByRoomTypeIdAndStatus(Long roomTypeId, RoomStatus status);

    /** Lấy danh sách phòng thuộc danh sách loại phòng. */
    List<Room> findByRoomTypeIdIn(List<Long> roomTypeIds);

    /** Kiểm tra xem số phòng đã tồn tại trong hạng phòng chưa. */
    boolean existsByRoomTypeIdAndRoomNumber(Long roomTypeId, String roomNumber);
}
