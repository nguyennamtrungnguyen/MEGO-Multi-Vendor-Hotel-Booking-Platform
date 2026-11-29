package com.mego.backend.inventory;

import com.mego.backend.booking.BookingInventoryService;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.inventory.internal.entity.RoomInventory;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Giữ / xác nhận / hoàn phòng và giá tính ở server (Lỗi 5). */
class InventoryReservationTest {

    private static final LocalDate IN = LocalDate.of(2030, 1, 10);
    private static final LocalDate OUT = IN.plusDays(2);

    private RoomInventoryRepository inventoryRepository;
    private RoomTypeRepository roomTypeRepository;
    private InventoryReservationService service;
    private RoomType roomType;

    @BeforeEach
    void setUp() {
        inventoryRepository = mock(RoomInventoryRepository.class);
        roomTypeRepository = mock(RoomTypeRepository.class);
        service = new InventoryReservationService(inventoryRepository, roomTypeRepository);
        roomType = new RoomType();
        roomType.setId(7L);
        roomType.setHotelId(1L);
        roomType.setTotalRooms(5);
        roomType.setBasePrice(new BigDecimal("1000000"));
        when(roomTypeRepository.findById(7L)).thenReturn(Optional.of(roomType));
        // Đặt phòng khóa dòng hạng phòng trước khi tạo/khóa các đêm (xem RoomTypeRepository.findByIdForUpdate)
        when(roomTypeRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(roomType));
    }

    private RoomInventory night(LocalDate date, int available, BigDecimal price) {
        return RoomInventory.builder().roomType(roomType).date(date)
                .totalRooms(5).availableRooms(available).heldRooms(5 - available)
                .price(price).closed(false).build();
    }

    @Test
    void holdUsesNightlyPriceAndMovesRoomsToHeld() {
        RoomInventory n1 = night(IN, 5, null);                         // giá gốc 1.000.000
        RoomInventory n2 = night(IN.plusDays(1), 5, new BigDecimal("1500000"));
        when(inventoryRepository.findByRoomTypeIdAndDateBetween(7L, IN, OUT)).thenReturn(List.of(n1, n2));
        when(inventoryRepository.findAndLockByRoomTypeIdAndDateRange(7L, IN, OUT)).thenReturn(List.of(n1, n2));

        BigDecimal stay = service.hold(7L, IN, OUT, 2);

        assertThat(stay).isEqualByComparingTo("2500000");
        assertThat(n1.getAvailableRooms()).isEqualTo(3);
        assertThat(n1.getHeldRooms()).isEqualTo(2);
        assertThat(n2.getAvailableRooms()).isEqualTo(3);
    }

    @Test
    void quoteUsesNightlyPricesWithoutCreatingRowsOrHoldingRooms() {
        RoomInventory n1 = night(IN, 5, null);
        RoomInventory n2 = night(IN.plusDays(1), 5, new BigDecimal("1500000"));
        when(inventoryRepository.findByRoomTypeIdAndDateBetween(7L, IN, OUT)).thenReturn(List.of(n1, n2));

        BigDecimal stay = service.quote(7L, IN, OUT, 2);

        assertThat(stay).isEqualByComparingTo("2500000");
        assertThat(n1.getAvailableRooms()).isEqualTo(5);
        assertThat(n2.getAvailableRooms()).isEqualTo(5);
        verify(inventoryRepository, never()).insertDefaultIfAbsent(any(), any(), anyInt(), any());
        verify(inventoryRepository, never()).saveAll(any());
        verify(inventoryRepository, never()).findAndLockByRoomTypeIdAndDateRange(any(), any(), any());
    }

    @Test
    void holdFailsWith409WhenAnyNightIsShortAndChangesNothing() {
        RoomInventory n1 = night(IN, 5, null);
        RoomInventory n2 = night(IN.plusDays(1), 1, null);
        when(inventoryRepository.findByRoomTypeIdAndDateBetween(7L, IN, OUT)).thenReturn(List.of(n1, n2));
        when(inventoryRepository.findAndLockByRoomTypeIdAndDateRange(7L, IN, OUT)).thenReturn(List.of(n1, n2));

        assertThatThrownBy(() -> service.hold(7L, IN, OUT, 2))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(n1.getAvailableRooms()).isEqualTo(5);
        verify(inventoryRepository, never()).saveAll(any());
    }

    @Test
    void holdCreatesMissingNightsFromRoomTypeTotal() {
        RoomInventory n1 = night(IN, 5, null);
        when(inventoryRepository.findByRoomTypeIdAndDateBetween(7L, IN, OUT)).thenReturn(List.of(n1));
        RoomInventory created = night(IN.plusDays(1), 5, null);
        when(inventoryRepository.findAndLockByRoomTypeIdAndDateRange(7L, IN, OUT)).thenReturn(List.of(n1, created));

        service.hold(7L, IN, OUT, 1);

        // Chỉ đêm thứ hai chưa có dòng tồn kho: chèn đúng một lần, theo kiểu bỏ qua nếu đã có
        verify(inventoryRepository).insertDefaultIfAbsent(eq(7L), eq(IN.plusDays(1)), anyInt(), any());
    }

    @Test
    void bookingStateMachineConfirmsAndReleasesOnlyOnce() {
        InventoryReservationService inventory = mock(InventoryReservationService.class);
        BookingInventoryService bookings = new BookingInventoryService(inventory);
        Booking b = Booking.builder().roomTypeId("7").checkInDate(IN).checkOutDate(OUT)
                .numberOfRooms(2).inventoryState(BookingInventoryService.HELD).build();

        bookings.markSold(b);
        bookings.markSold(b);                     // lần 2 không trừ thêm
        assertThat(b.getInventoryState()).isEqualTo(BookingInventoryService.SOLD);
        verify(inventory).confirm(7L, IN, OUT, 2);

        bookings.release(b);
        bookings.release(b);                      // lần 2 không hoàn thêm
        assertThat(b.getInventoryState()).isEqualTo(BookingInventoryService.RELEASED);
        verify(inventory).restore(7L, IN, OUT, 2);
    }

    @Test
    void legacyBookingWithoutInventoryStateIsNotTouched() {
        InventoryReservationService inventory = mock(InventoryReservationService.class);
        BookingInventoryService bookings = new BookingInventoryService(inventory);
        Booking legacy = Booking.builder().roomTypeId("7").checkInDate(IN).checkOutDate(OUT).numberOfRooms(1).build();

        bookings.release(legacy);
        bookings.markSold(legacy);

        verify(inventory, never()).releaseHold(any(), any(), any(), anyInt());
        verify(inventory, never()).restore(any(), any(), any(), anyInt());
        verify(inventory, never()).confirm(eq(7L), any(), any(), anyInt());
    }
}
