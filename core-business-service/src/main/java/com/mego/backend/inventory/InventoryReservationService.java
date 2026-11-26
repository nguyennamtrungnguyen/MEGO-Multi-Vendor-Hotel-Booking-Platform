package com.mego.backend.inventory;

import com.mego.backend.inventory.internal.entity.RoomInventory;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.shared.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * API công khai của module inventory: giữ / xác nhận / hoàn phòng theo khoảng đêm [checkIn, checkOut).
 *
 * <p>Mọi thao tác ghi đều khóa các dòng tồn kho ({@code SELECT ... FOR UPDATE}) nên hai đơn đặt
 * cùng lúc không thể cùng lấy phòng cuối cùng. Ngày chưa có dòng tồn kho sẽ được tạo từ
 * {@code RoomType.totalRooms} (giống màn hình tồn kho của đối tác).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryReservationService {

    private final RoomInventoryRepository inventoryRepository;
    private final RoomTypeRepository roomTypeRepository;

    /**
     * Giữ {@code qty} phòng cho mọi đêm trong kỳ (chờ thanh toán).
     *
     * @return tổng giá của MỘT phòng cho cả kỳ (cộng giá hiệu dụng từng đêm)
     * @throws ResponseStatusException 409 nếu có đêm đã đóng bán hoặc không đủ phòng
     */
    @Transactional
    public BigDecimal hold(Long roomTypeId, LocalDate checkIn, LocalDate checkOut, int qty) {
        List<RoomInventory> nights = lockNights(roomTypeId, checkIn, checkOut);
        for (RoomInventory night : nights) {
            if (night.isClosed()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Hạng phòng đã ngừng bán đêm " + night.getDate() + ". Vui lòng chọn ngày khác.");
            }
            if (night.getAvailableRooms() < qty) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Đêm " + night.getDate() + " chỉ còn " + night.getAvailableRooms()
                                + " phòng trống. Vui lòng đổi ngày hoặc số phòng.");
            }
        }
        BigDecimal stayPrice = BigDecimal.ZERO;
        for (RoomInventory night : nights) {
            night.hold(qty);
            stayPrice = stayPrice.add(night.getEffectivePrice());
        }
        inventoryRepository.saveAll(nights);
        return stayPrice;
    }

    /**
     * Returns the current stay price without creating inventory rows or holding rooms.
     * Availability and prices can change before booking creation, where {@link #hold}
     * performs the authoritative check.
     */
    @Transactional(readOnly = true)
    public BigDecimal quote(Long roomTypeId, LocalDate checkIn, LocalDate checkOut, int qty) {
        if (qty < 1) throw new BadRequestException("Số phòng phải lớn hơn 0.");
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            throw new BadRequestException("Ngày trả phòng phải sau ngày nhận phòng.");
        }
        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new BadRequestException("Không tìm thấy hạng phòng."));
        List<RoomInventory> nights = inventoryRepository.findByRoomTypeIdAndDateBetween(
                roomTypeId, checkIn, checkOut);
        Map<LocalDate, RoomInventory> inventoryByDate = new HashMap<>();
        nights.forEach(night -> inventoryByDate.put(night.getDate(), night));

        BigDecimal stayPrice = BigDecimal.ZERO;
        for (LocalDate date = checkIn; date.isBefore(checkOut); date = date.plusDays(1)) {
            RoomInventory night = inventoryByDate.get(date);
            if (night == null) {
                stayPrice = stayPrice.add(roomType.getBasePrice());
                continue;
            }
            if (night.isClosed()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Hạng phòng đã ngừng bán đêm " + date + ". Vui lòng chọn ngày khác.");
            }
            if (night.getAvailableRooms() < qty) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Đêm " + date + " chỉ còn " + night.getAvailableRooms()
                                + " phòng trống. Vui lòng đổi ngày hoặc số phòng.");
            }
            stayPrice = stayPrice.add(night.getEffectivePrice());
        }
        return stayPrice;
    }

    /** Thanh toán thành công: phòng đang giữ thành phòng đã bán. */
    @Transactional
    public void confirm(Long roomTypeId, LocalDate checkIn, LocalDate checkOut, int qty) {
        applyToExistingNights(roomTypeId, checkIn, checkOut, n -> n.confirm(qty), "confirm");
    }

    /** Hủy / hết hạn khi chưa thanh toán: trả phòng đang giữ về trống. */
    @Transactional
    public void releaseHold(Long roomTypeId, LocalDate checkIn, LocalDate checkOut, int qty) {
        applyToExistingNights(roomTypeId, checkIn, checkOut, n -> n.releaseHold(qty), "releaseHold");
    }

    /** Hủy đơn đã xác nhận: trả phòng đã bán về trống. */
    @Transactional
    public void restore(Long roomTypeId, LocalDate checkIn, LocalDate checkOut, int qty) {
        applyToExistingNights(roomTypeId, checkIn, checkOut, n -> n.restore(qty), "restore");
    }

    // ── Nội bộ ───────────────────────────────────────────────────────────────

    /** Khóa đủ các đêm của kỳ, tạo dòng tồn kho mặc định cho đêm còn thiếu. */
    private List<RoomInventory> lockNights(Long roomTypeId, LocalDate checkIn, LocalDate checkOut) {
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            throw new BadRequestException("Ngày trả phòng phải sau ngày nhận phòng.");
        }
        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new BadRequestException("Không tìm thấy hạng phòng."));

        Set<LocalDate> existing = new HashSet<>();
        inventoryRepository.findByRoomTypeIdAndDateBetween(roomTypeId, checkIn, checkOut)
                .forEach(n -> existing.add(n.getDate()));
        for (LocalDate d = checkIn; d.isBefore(checkOut); d = d.plusDays(1)) {
            if (!existing.contains(d)) {
                try {
                    inventoryRepository.saveAndFlush(RoomInventory.builder()
                            .roomType(roomType)
                            .date(d)
                            .totalRooms(roomType.getTotalRooms())
                            .availableRooms(roomType.getTotalRooms())
                            .heldRooms(0)
                            .closed(false)
                            .build());
                } catch (Exception ex) {
                    log.debug("[Inventory] Bản ghi ngày {} cho roomType {} đã được khởi tạo bởi giao dịch đồng thời", d, roomTypeId);
                }
            }
        }
        return inventoryRepository.findAndLockByRoomTypeIdAndDateRange(roomTypeId, checkIn, checkOut);
    }

    /**
     * Áp dụng thay đổi lên các đêm đã có. Không làm hỏng thao tác hủy/xác nhận nếu số liệu tồn kho
     * đã bị đối tác chỉnh tay (ví dụ giảm totalRooms): ghi cảnh báo và bỏ qua đêm đó.
     */
    private void applyToExistingNights(Long roomTypeId, LocalDate checkIn, LocalDate checkOut,
                                       Consumer<RoomInventory> change, String action) {
        if (roomTypeId == null || checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) return;
        List<RoomInventory> nights = inventoryRepository.findAndLockByRoomTypeIdAndDateRange(roomTypeId, checkIn, checkOut);
        for (RoomInventory night : nights) {
            try {
                change.accept(night);
            } catch (IllegalStateException | IllegalArgumentException e) {
                log.warn("[Inventory] Bỏ qua {} cho roomType={} ngày {}: {}", action, roomTypeId, night.getDate(), e.getMessage());
            }
        }
        inventoryRepository.saveAll(nights);
    }
}
