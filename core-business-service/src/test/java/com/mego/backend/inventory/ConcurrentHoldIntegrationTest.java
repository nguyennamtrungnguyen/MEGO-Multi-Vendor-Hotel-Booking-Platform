package com.mego.backend.inventory;

import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.Destination;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.DestinationRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Nhiều người đặt cùng một hạng phòng, cùng ngày CHƯA có dòng tồn kho, cùng lúc (ví dụ cả nhóm thử nghiệm chọn cùng ngày):
 * không được có lỗi hệ thống (trùng khóa uq_inv_room_type_date). Đủ phòng thì giữ được, hết phòng thì báo 409 đúng nghĩa.
 */
@SpringBootTest
class ConcurrentHoldIntegrationTest {

    @Autowired private InventoryReservationService reservations;
    @Autowired private RoomTypeRepository roomTypes;
    @Autowired private RoomInventoryRepository inventories;
    @Autowired private HotelRepository hotels;
    @Autowired private DestinationRepository destinations;

    @Test
    void parallelHoldsOnADateWithoutInventoryRowNeverFailWithServerErrors() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 6);
        Destination dest = destinations.save(Destination.builder().name("Hue " + s).slug("hue-" + s).build());
        Hotel hotel = hotels.save(Hotel.builder().partnerProfileId(1L).destination(dest).name("KS " + s).slug("ks-" + s)
                .address("1 Le Loi").starRating(4).approvalStatus(ApprovalStatus.APPROVED).active(true).build());
        RoomType type = roomTypes.save(RoomType.builder().hotelId(hotel.getId()).name("Deluxe").maxAdults(2).maxChildren(1)
                .basePrice(BigDecimal.valueOf(1000000)).totalRooms(5).active(true).build());
        LocalDate in = LocalDate.now().plusDays(60);
        LocalDate out = in.plusDays(2);
        assertThat(inventories.findByRoomTypeIdAndDateBetween(type.getId(), in, out)).isEmpty(); // chưa có dòng tồn kho nào

        int callers = 8;
        ExecutorService pool = Executors.newFixedThreadPool(callers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < callers; i++) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    reservations.hold(type.getId(), in, out, 1);
                    return "OK";
                } catch (ResponseStatusException e) {
                    return "HTTP_" + e.getStatusCode().value();
                } catch (Exception e) {
                    return "LOI: " + e;
                }
            }));
        }
        start.countDown();
        int ok = 0;
        int conflict = 0;
        List<String> failures = new ArrayList<>();
        for (Future<String> f : results) {
            String r = f.get();
            if (r.equals("OK")) ok++;
            else if (r.equals("HTTP_409")) conflict++;
            else failures.add(r);
        }
        pool.shutdown();

        assertThat(failures).as("không được có lỗi hệ thống khi đặt song song").isEmpty();
        assertThat(ok).as("5 phòng thì giữ được đúng 5 đơn").isEqualTo(5);
        assertThat(conflict).as("3 đơn còn lại hết phòng (409)").isEqualTo(3);
        assertThat(inventories.findByRoomTypeIdAndDateBetween(type.getId(), in, out))
                .hasSize(2)
                .allSatisfy(night -> {
                    assertThat(night.getHeldRooms()).isEqualTo(5);
                    assertThat(night.getAvailableRooms()).isZero();
                });
    }
}
