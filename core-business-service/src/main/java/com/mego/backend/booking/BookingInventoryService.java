package com.mego.backend.booking;

import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.inventory.InventoryReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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

    private record RoomAllocation(Long roomTypeId, int rooms) {}

    /** Đơn đã thanh toán / được xác nhận: phòng đang giữ → đã bán. */
    @Transactional
    public void markSold(Booking b) {
        if (!HELD.equals(b.getInventoryState())) return;
        List<RoomAllocation> allocs = allocations(b);
        if (allocs.isEmpty()) return;
        for (RoomAllocation alloc : allocs) {
            inventory.confirm(alloc.roomTypeId(), b.getCheckInDate(), b.getCheckOutDate(), alloc.rooms());
        }
        b.setInventoryState(SOLD);
    }

    /** Đơn bị hủy / hết hạn giữ chỗ: hoàn phòng theo trạng thái hiện tại. */
    @Transactional
    public void release(Booking b) {
        List<RoomAllocation> allocs = allocations(b);
        if (allocs.isEmpty()) return;
        if (HELD.equals(b.getInventoryState())) {
            for (RoomAllocation alloc : allocs) {
                inventory.releaseHold(alloc.roomTypeId(), b.getCheckInDate(), b.getCheckOutDate(), alloc.rooms());
            }
            b.setInventoryState(RELEASED);
        } else if (SOLD.equals(b.getInventoryState())) {
            for (RoomAllocation alloc : allocs) {
                inventory.restore(alloc.roomTypeId(), b.getCheckInDate(), b.getCheckOutDate(), alloc.rooms());
            }
            b.setInventoryState(RELEASED);
        }
    }

    /**
     * Khách trả phòng (check-out): hoàn lại tồn phòng theo ngày cho các đêm còn lại.
     * Nếu trả phòng trước ngày dự kiến trả phòng (hoặc từ ngày hôm nay trở đi),
     * các đêm từ max(today, checkInDate) đến checkOutDate sẽ được trả lại tồn kho.
     */
    @Transactional
    public void releaseOnCheckout(Booking b, java.time.LocalDate checkoutDate) {
        List<RoomAllocation> allocs = allocations(b);
        if (allocs.isEmpty() || b.getCheckInDate() == null || b.getCheckOutDate() == null) return;
        if (!SOLD.equals(b.getInventoryState()) && !HELD.equals(b.getInventoryState())) return;

        java.time.LocalDate today = checkoutDate != null ? checkoutDate : java.time.LocalDate.now();
        java.time.LocalDate effectiveFrom = today.isAfter(b.getCheckInDate()) ? today : b.getCheckOutDate();
        if (today.isBefore(b.getCheckOutDate()) && !today.isAfter(b.getCheckInDate())) {
            effectiveFrom = b.getCheckInDate();
        } else if (!today.isAfter(b.getCheckInDate())) {
            effectiveFrom = b.getCheckInDate();
        } else {
            effectiveFrom = today;
        }

        if (effectiveFrom.isBefore(b.getCheckOutDate())) {
            if (SOLD.equals(b.getInventoryState())) {
                for (RoomAllocation alloc : allocs) {
                    inventory.restore(alloc.roomTypeId(), effectiveFrom, b.getCheckOutDate(), alloc.rooms());
                }
            } else if (HELD.equals(b.getInventoryState())) {
                for (RoomAllocation alloc : allocs) {
                    inventory.releaseHold(alloc.roomTypeId(), effectiveFrom, b.getCheckOutDate(), alloc.rooms());
                }
            }
        }
        b.setInventoryState(RELEASED);
    }

    private static List<RoomAllocation> allocations(Booking b) {
        String raw = b.getRoomTypeId();
        if (raw == null || raw.isBlank()) return List.of();
        if (raw.contains(",") || raw.contains(":")) {
            List<RoomAllocation> list = new java.util.ArrayList<>();
            for (String part : raw.split(",")) {
                String[] kv = part.trim().split(":");
                Long id = parseRoomTypeId(kv[0]);
                int qty = kv.length > 1 && kv[1].trim().matches("\\d{1,4}")
                        ? Math.max(1, Integer.parseInt(kv[1].trim()))
                        : 1;
                if (id != null) {
                    list.add(new RoomAllocation(id, qty));
                }
            }
            return list;
        }
        Long singleId = parseRoomTypeId(raw);
        return singleId != null ? List.of(new RoomAllocation(singleId, rooms(b))) : List.of();
    }

    private static int rooms(Booking b) {
        return Math.max(1, b.getNumberOfRooms());
    }

    private static Long parseRoomTypeId(String v) {
        if (v == null) return null;
        v = v.trim();
        if (v.startsWith("room-")) v = v.substring(5);
        return v.matches("\\d{1,18}") ? Long.parseLong(v) : null;
    }
}
