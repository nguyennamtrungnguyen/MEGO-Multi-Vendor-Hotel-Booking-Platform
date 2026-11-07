package com.mego.backend.booking;

import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.inventory.InventoryReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đồng bộ tồn kho theo vòng đời đơn đặt phòng, dùng chung cho customer / admin / partner.
 *
 * <p>Dựa vào {@code Booking.inventoryState} để mỗi thao tác chỉ chạy đúng một lần
 * và không đụng tồn kho của đơn cũ (state = null).</p>
 */
@Service
@RequiredArgsConstructor
public class BookingInventoryService {

    public static final String HELD = "HELD";
    public static final String SOLD = "SOLD";
    public static final String RELEASED = "RELEASED";

    private final InventoryReservationService inventory;

    /** Đơn đã thanh toán / được xác nhận: phòng đang giữ → đã bán. */
    @Transactional
    public void markSold(Booking b) {
        Long roomTypeId = roomTypeId(b);
        if (roomTypeId == null || !HELD.equals(b.getInventoryState())) return;
        inventory.confirm(roomTypeId, b.getCheckInDate(), b.getCheckOutDate(), rooms(b));
        b.setInventoryState(SOLD);
    }

    /** Đơn bị hủy / hết hạn giữ chỗ: hoàn phòng theo trạng thái hiện tại. */
    @Transactional
    public void release(Booking b) {
        Long roomTypeId = roomTypeId(b);
        if (roomTypeId == null) return;
        if (HELD.equals(b.getInventoryState())) {
            inventory.releaseHold(roomTypeId, b.getCheckInDate(), b.getCheckOutDate(), rooms(b));
            b.setInventoryState(RELEASED);
        } else if (SOLD.equals(b.getInventoryState())) {
            inventory.restore(roomTypeId, b.getCheckInDate(), b.getCheckOutDate(), rooms(b));
            b.setInventoryState(RELEASED);
        }
    }

    private static int rooms(Booking b) {
        return Math.max(1, b.getNumberOfRooms());
    }

    private static Long roomTypeId(Booking b) {
        String v = b.getRoomTypeId();
        if (v == null) return null;
        v = v.trim();
        if (v.startsWith("room-")) v = v.substring(5);
        return v.matches("\\d{1,18}") ? Long.parseLong(v) : null;
    }
}
