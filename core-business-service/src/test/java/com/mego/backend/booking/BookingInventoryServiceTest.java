package com.mego.backend.booking;

import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.inventory.InventoryReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingInventoryServiceTest {

    @Mock
    private InventoryReservationService inventoryReservationService;

    @InjectMocks
    private BookingInventoryService bookingInventoryService;

    private Booking booking;
    private final LocalDate checkIn = LocalDate.now().plusDays(1);
    private final LocalDate checkOut = LocalDate.now().plusDays(4);

    @BeforeEach
    void setUp() {
        booking = Booking.builder()
                .bookingCode("MEGO-TEST-001")
                .roomTypeId("room-5")
                .numberOfRooms(2)
                .checkInDate(checkIn)
                .checkOutDate(checkOut)
                .inventoryState(BookingInventoryService.HELD)
                .build();
    }

    @Test
    @DisplayName("markSold: Chuyển phòng từ HELD sang SOLD chính thức, không trừ trùng")
    void markSold_whenHeld_confirmsAndSetsSold() {
        bookingInventoryService.markSold(booking);

        verify(inventoryReservationService, times(1))
                .confirm(5L, checkIn, checkOut, 2);
        assertEquals(BookingInventoryService.SOLD, booking.getInventoryState());

        // Gọi lại lần 2 không được gọi confirm nữa (idempotent)
        bookingInventoryService.markSold(booking);
        verifyNoMoreInteractions(inventoryReservationService);
    }

    @Test
    @DisplayName("release khi HELD (hết hạn / hủy trước thanh toán): giải phóng heldRooms")
    void release_whenHeld_callsReleaseHold() {
        bookingInventoryService.release(booking);

        verify(inventoryReservationService, times(1))
                .releaseHold(5L, checkIn, checkOut, 2);
        assertEquals(BookingInventoryService.RELEASED, booking.getInventoryState());

        // Gọi lần 2 không lặp lại
        bookingInventoryService.release(booking);
        verifyNoMoreInteractions(inventoryReservationService);
    }

    @Test
    @DisplayName("release khi SOLD (hủy sau khi thanh toán): hoàn lại availableRooms")
    void release_whenSold_callsRestore() {
        booking.setInventoryState(BookingInventoryService.SOLD);

        bookingInventoryService.release(booking);

        verify(inventoryReservationService, times(1))
                .restore(5L, checkIn, checkOut, 2);
        assertEquals(BookingInventoryService.RELEASED, booking.getInventoryState());
    }

    @Test
    @DisplayName("releaseOnCheckout: trả phòng sớm hoàn lại các đêm còn lại từ ngày checkout đến checkoutDate")
    void releaseOnCheckout_earlyCheckout_restoresRemainingNights() {
        booking.setInventoryState(BookingInventoryService.SOLD);
        LocalDate checkoutEarlyDate = checkIn.plusDays(1); // Trả phòng sau 1 đêm thay vì 3 đêm

        bookingInventoryService.releaseOnCheckout(booking, checkoutEarlyDate);

        verify(inventoryReservationService, times(1))
                .restore(5L, checkoutEarlyDate, checkOut, 2);
        assertEquals(BookingInventoryService.RELEASED, booking.getInventoryState());
    }
}
