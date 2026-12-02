package com.mego.backend.hotel.internal.service;

import com.mego.backend.inventory.internal.entity.RoomInventory;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Giá phòng trên trang khách sạn phải khớp với bước đặt phòng (InventoryReservationService.quote):
 * cộng giá riêng từng đêm trong tồn kho, đêm chưa có giá riêng thì dùng giá gốc.
 */
class HotelStayPriceTest {

    private final RoomInventoryRepository inventoryRepository = mock(RoomInventoryRepository.class);
    private final HotelGuestService service = Mockito.mock(HotelGuestService.class, Mockito.withSettings()
            .useConstructor(null, null, null, null, null, null, null, inventoryRepository, null, null, null)
            .defaultAnswer(Mockito.CALLS_REAL_METHODS));

    private static RoomType roomType() {
        RoomType rt = RoomType.builder().name("Deluxe Pine Hill View Double").basePrice(new BigDecimal("1300000")).build();
        rt.setId(60L);
        return rt;
    }

    private static RoomInventory night(RoomType rt, LocalDate date, String price) {
        return RoomInventory.builder().roomType(rt).date(date).price(price == null ? null : new BigDecimal(price)).build();
    }

    @Test
    void weekendNightsUseDatedPriceNotBasePrice() {
        RoomType rt = roomType();
        LocalDate in = LocalDate.of(2026, 12, 4);
        when(inventoryRepository.findByRoomTypeIdAndDateBetween(60L, in, in.plusDays(1)))
                .thenReturn(List.of(night(rt, in, "1500000")));

        HotelGuestService.StayPrice stay = service.stayPrice(rt, in, in.plusDays(1));

        assertThat(stay.total()).isEqualByComparingTo("1500000");
        assertThat(stay.averageNightly()).isEqualByComparingTo("1500000");
        assertThat(stay.nights()).isEqualTo(1);
    }

    @Test
    void mixedStaySumsEachNightAndFallsBackToBasePrice() {
        RoomType rt = roomType();
        LocalDate in = LocalDate.of(2026, 12, 3);
        LocalDate out = in.plusDays(3);
        // 03/12: không có dòng tồn kho -> giá gốc 1.300.000; 04/12: 1.500.000; 05/12: có dòng nhưng không đặt giá -> giá gốc
        when(inventoryRepository.findByRoomTypeIdAndDateBetween(60L, in, out))
                .thenReturn(List.of(night(rt, in.plusDays(1), "1500000"), night(rt, in.plusDays(2), null)));

        HotelGuestService.StayPrice stay = service.stayPrice(rt, in, out);

        assertThat(stay.total()).isEqualByComparingTo("4100000");
        assertThat(stay.nights()).isEqualTo(3);
        assertThat(stay.averageNightly()).isEqualByComparingTo("1366667");
    }

    @Test
    void withoutDatesUsesBasePrice() {
        HotelGuestService.StayPrice stay = service.stayPrice(roomType(), null, null);
        assertThat(stay.total()).isEqualByComparingTo("1300000");
        assertThat(stay.averageNightly()).isEqualByComparingTo("1300000");
    }
}
