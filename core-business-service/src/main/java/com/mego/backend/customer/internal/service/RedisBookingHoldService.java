package com.mego.backend.customer.internal.service;

import com.mego.backend.inventory.internal.entity.RoomInventory;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import com.mego.backend.shared.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Giữ chỗ tạm thời trên Redis (TTL mặc định 10 phút = 600 giây) ngay khi khách hàng
 * chọn phòng ở trang chi tiết khách sạn và chuyển sang trang điền thông tin đặt phòng.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RedisBookingHoldService {

    private final StringRedisTemplate redisTemplate;
    private final RoomInventoryRepository inventoryRepository;

    @Value("${app.booking.redis-hold-ttl-seconds:600}")
    private long holdTtlSeconds;

    /**
     * Kiểm tra tồn kho khả dụng (DB trừ đi số phòng đang được các user khác giữ trên Redis)
     * và tạo khóa giữ chỗ tạm thời có TTL 5 phút trên Redis.
     */
    public Map<String, Object> acquireTemporaryHold(
            Long userId,
            RoomType roomType,
            LocalDate checkIn,
            LocalDate checkOut,
            int requestedRooms
    ) {
        if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn)) {
            throw new BadRequestException("Ngày trả phòng phải sau ngày nhận phòng.");
        }

        Long roomTypeId = roomType.getId();
        List<RoomInventory> dbInventories = inventoryRepository
                .findByRoomTypeIdAndDateBetween(roomTypeId, checkIn, checkOut);

        // Bước 1: Kiểm tra tồn kho trong Database trước
        for (LocalDate date = checkIn; date.isBefore(checkOut); date = date.plusDays(1)) {
            final LocalDate currentNight = date;
            RoomInventory nightInv = dbInventories.stream()
                    .filter(i -> i.getDate().equals(currentNight))
                    .findFirst()
                    .orElse(null);

            if (nightInv != null && nightInv.isClosed()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Hạng phòng đã ngừng bán đêm " + currentNight + ". Vui lòng chọn ngày khác.");
            }

            int dbAvailable = (nightInv != null) ? nightInv.getAvailableRooms() : roomType.getTotalRooms();
            if (dbAvailable < requestedRooms) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Đêm " + currentNight + " chỉ còn " + dbAvailable
                                + " phòng trống. Vui lòng đổi ngày hoặc giảm số phòng.");
            }
        }

        // Bước 2: Kiểm tra và giữ chỗ tạm thời trên Redis với TTL 10 phút
        List<String> createdKeys = new ArrayList<>();
        try {
            for (LocalDate date = checkIn; date.isBefore(checkOut); date = date.plusDays(1)) {
                final LocalDate currentNight = date;
                RoomInventory nightInv = dbInventories.stream()
                        .filter(i -> i.getDate().equals(currentNight))
                        .findFirst()
                        .orElse(null);
                int dbAvailable = (nightInv != null) ? nightInv.getAvailableRooms() : roomType.getTotalRooms();

                String pattern = "hold:room:%d:date:%s:user:*".formatted(roomTypeId, currentNight);
                String myKey = "hold:room:%d:date:%s:user:%d".formatted(roomTypeId, currentNight, userId);

                Set<String> activeKeys = redisTemplate.keys(pattern);
                int heldByOthers = 0;
                if (activeKeys != null) {
                    for (String key : activeKeys) {
                        if (!key.equals(myKey)) {
                            String val = redisTemplate.opsForValue().get(key);
                            if (val != null) {
                                try {
                                    heldByOthers += Integer.parseInt(val.trim());
                                } catch (NumberFormatException ignored) {
                                }
                            }
                        }
                    }
                }

                if (dbAvailable - heldByOthers < requestedRooms) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Phòng bạn chọn vừa được khách hàng khác giữ chỗ trong đêm " + currentNight
                                    + ". Vui lòng chọn hạng phòng hoặc ngày khác.");
                }

                redisTemplate.opsForValue().set(
                        myKey,
                        String.valueOf(requestedRooms),
                        Duration.ofSeconds(holdTtlSeconds)
                );
                createdKeys.add(myKey);
            }
            log.info("[RedisBookingHoldService] Đã giữ tạm {} phòng (roomTypeId={}) cho user={} trong {}s",
                    requestedRooms, roomTypeId, userId, holdTtlSeconds);
        } catch (ResponseStatusException e) {
            if (!createdKeys.isEmpty()) {
                try {
                    redisTemplate.delete(createdKeys);
                } catch (Exception ignored) {
                }
            }
            throw e;
        } catch (Exception redisEx) {
            log.warn("[RedisBookingHoldService] Không kết nối được Redis, tiếp tục với kiểm tra DB: {}",
                    redisEx.getMessage());
        }

        LocalDateTime holdUntil = LocalDateTime.now().plusSeconds(holdTtlSeconds);
        return Map.of(
                "roomTypeId", String.valueOf(roomTypeId),
                "rooms", requestedRooms,
                "ttlSeconds", holdTtlSeconds,
                "redisHoldUntil", holdUntil.toString(),
                "holdUntil", holdUntil.toString()
        );
    }

    /**
     * Xóa khóa giữ chỗ trên Redis sau khi đơn đặt phòng đã được chốt xuống Database.
     */
    public void releaseTemporaryHold(Long userId, Long roomTypeId, LocalDate checkIn, LocalDate checkOut) {
        if (userId == null || roomTypeId == null || checkIn == null || checkOut == null) return;
        try {
            List<String> keys = new ArrayList<>();
            for (LocalDate date = checkIn; date.isBefore(checkOut); date = date.plusDays(1)) {
                keys.add("hold:room:%d:date:%s:user:%d".formatted(roomTypeId, date, userId));
            }
            redisTemplate.delete(keys);
            log.info("[RedisBookingHoldService] Đã xóa khóa Redis hold cho user={}, roomTypeId={}", userId, roomTypeId);
        } catch (Exception e) {
            log.debug("[RedisBookingHoldService] Bỏ qua xóa khóa Redis: {}", e.getMessage());
        }
    }
}

