package com.mego.backend.partner.internal.service;

import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.inventory.internal.entity.RoomInventory;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerInventoryService {

    private final RoomInventoryRepository roomInventoryRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final PartnerAuthHelper authHelper;

    @Transactional
    public List<RoomInventoryDto> getInventory(Long hotelId, String fromStr, String toStr) {
        authHelper.requirePermission(PartnerPermission.RATE_VIEW);
        authHelper.assertOwnsHotel(hotelId);
        LocalDate from = parseDate(fromStr, "bắt đầu");
        LocalDate to = parseDate(toStr, "kết thúc");
        if (to.isBefore(from)) throw new BadRequestException("Khoảng ngày không hợp lệ.");
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_BULK_DAYS) {
            throw new BadRequestException("Chỉ xem tối đa " + MAX_BULK_DAYS + " ngày mỗi lần.");
        }
        LocalDate today = LocalDate.now();
        List<RoomType> roomTypes = roomTypeRepository.findByHotelId(hotelId);
        List<Long> typeIds = roomTypes.stream().map(RoomType::getId).collect(Collectors.toList());
        if (typeIds.isEmpty()) return List.of();

        List<RoomInventory> existing = roomInventoryRepository.findByRoomTypeIdsAndDateBetweenInclusive(typeIds, from, to);
        Map<String, RoomInventory> map = new HashMap<>();
        for (RoomInventory ri : existing) {
            map.put(ri.getRoomType().getId() + ":" + ri.getDate().toString(), ri);
        }

        List<RoomInventoryDto> result = new ArrayList<>();
        long days = ChronoUnit.DAYS.between(from, to) + 1;

        for (RoomType rt : roomTypes) {
            for (int i = 0; i < days; i++) {
                LocalDate d = from.plusDays(i);
                String key = rt.getId() + ":" + d.toString();
                RoomInventory ri = map.get(key);
                if (ri != null) {
                    result.add(toDto(ri));
                } else {
                    RoomInventory newRi = RoomInventory.builder()
                            .roomType(rt)
                            .date(d)
                            .totalRooms(rt.getTotalRooms())
                            .availableRooms(rt.getTotalRooms())
                            .heldRooms(0)
                            .price(null)
                            .closed(false)
                            .build();
                    // Ngày đã qua chỉ để xem (ô bị khóa trên giao diện) → không ghi DB.
                    // Ngày tới vẫn tạo dòng vì giao diện sửa từng ô theo id (PATCH /partner/inventory/{id}).
                    result.add(toDto(d.isBefore(today) ? newRi : roomInventoryRepository.save(newRi)));
                }
            }
        }

        return result;
    }

    @Transactional
    public RoomInventoryDto updateInventory(Long id, InventoryUpdateRequest req) {
        RoomInventory ri = roomInventoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("RoomInventory", "id", id));
        authHelper.assertOwnsHotel(ri.getRoomType() != null ? ri.getRoomType().getHotelId() : null);
        if (req.getPrice() != null) authHelper.requirePermission(PartnerPermission.RATE_EDIT);
        if (req.getAvailableRooms() != null || req.getClosed() != null) authHelper.requirePermission(PartnerPermission.INVENTORY_STOP_SELL);

        if (req.getVersion() != null && ri.getVersion() != null && !req.getVersion().equals(ri.getVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dữ liệu vừa được cập nhật bởi người khác, vui lòng tải lại.");
        }

        if (req.getPrice() != null) {
            if (req.getPrice().compareTo(new BigDecimal("50000")) < 0) {
                throw new BadRequestException("Giá phòng tối thiểu 50.000 ₫.");
            }
            ri.setPrice(req.getPrice());
        }

        if (req.getAvailableRooms() != null) {
            if (req.getAvailableRooms() < 0 || req.getAvailableRooms() > ri.getTotalRooms()) {
                throw new BadRequestException("Số phòng trống phải từ 0 đến " + ri.getTotalRooms() + ".");
            }
            ri.setAvailableRooms(req.getAvailableRooms());
        }

        if (req.getClosed() != null) {
            ri.setClosed(req.getClosed());
        }

        RoomInventory saved = roomInventoryRepository.save(ri);
        return toDto(saved);
    }

    /** Giá tối thiểu một đêm (giống khi sửa từng ô). */
    private static final BigDecimal MIN_PRICE = new BigDecimal("50000");
    private static final int MAX_BULK_DAYS = 366;

    @Transactional
    public InventoryBulkResult bulkUpdateInventory(Long hotelId, InventoryBulkRequest req) {
        authHelper.assertOwnsHotel(hotelId);
        LocalDate from = parseDate(req.getFrom(), "bắt đầu");
        LocalDate to = parseDate(req.getTo(), "kết thúc");
        if (to.isBefore(from)) throw new BadRequestException("Ngày kết thúc phải từ ngày bắt đầu trở đi.");
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_BULK_DAYS) {
            throw new BadRequestException("Mỗi lần cập nhật tối đa " + MAX_BULK_DAYS + " ngày.");
        }
        validateBulkAdjust(req);
        if (req.getPrice() != null && req.getPrice().getMode() != null) authHelper.requirePermission(PartnerPermission.RATE_EDIT);
        if ((req.getAllotment() != null && req.getAllotment().getMode() != null) || req.getClosed() != null) {
            authHelper.requirePermission(PartnerPermission.INVENTORY_STOP_SELL);
        }
        Set<Integer> targetWeekdays = req.getWeekdays() != null ? new HashSet<>(req.getWeekdays()) : Set.of(1, 2, 3, 4, 5, 6, 7);
        LocalDate today = LocalDate.now();

        List<Long> typeIds = req.getRoomTypeIds() != null && !req.getRoomTypeIds().isEmpty()
                ? req.getRoomTypeIds()
                : roomTypeRepository.findByHotelId(hotelId).stream().map(RoomType::getId).collect(Collectors.toList());

        int count = 0;
        long days = ChronoUnit.DAYS.between(from, to) + 1;

        for (Long rtId : typeIds) {
            RoomType rt = roomTypeRepository.findById(rtId).orElse(null);
            if (rt == null) continue;
            // Hạng phòng gửi lên phải thuộc đúng khách sạn đang cập nhật (không cho sửa tồn kho của khách sạn khác)
            if (!hotelId.equals(rt.getHotelId())) {
                throw new ResourceNotFoundException("RoomType", "id", rtId);
            }

            for (int i = 0; i < days; i++) {
                LocalDate d = from.plusDays(i);
                if (d.isBefore(today)) continue;
                int isoDay = d.getDayOfWeek().getValue();
                if (!targetWeekdays.contains(isoDay)) continue;

                RoomInventory ri = roomInventoryRepository.findByRoomTypeIdAndDate(rtId, d)
                        .orElseGet(() -> RoomInventory.builder()
                                .roomType(rt)
                                .date(d)
                                .totalRooms(rt.getTotalRooms())
                                .availableRooms(rt.getTotalRooms())
                                .heldRooms(0)
                                .price(null)
                                .closed(false)
                                .build());

                // Update price
                if (req.getPrice() != null && req.getPrice().getMode() != null) {
                    String mode = req.getPrice().getMode();
                    BigDecimal val = req.getPrice().getValue();
                    BigDecimal cur = ri.getPrice() != null ? ri.getPrice() : rt.getBasePrice();

                    if ("SET".equalsIgnoreCase(mode)) {
                        ri.setPrice(val);
                    } else if ("PERCENT".equalsIgnoreCase(mode)) {
                        BigDecimal factor = BigDecimal.ONE.add(val.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP));
                        BigDecimal newPrice = cur.multiply(factor).setScale(-3, RoundingMode.HALF_UP);
                        ri.setPrice(newPrice);
                    } else if ("AMOUNT".equalsIgnoreCase(mode)) {
                        ri.setPrice(cur.add(val));
                    } else if ("RESET".equalsIgnoreCase(mode)) {
                        ri.setPrice(null);
                    }
                    // Không cho giá sau điều chỉnh thấp hơn giá sàn (trước đây giá âm → lỗi 500)
                    if (ri.getPrice() != null && ri.getPrice().compareTo(MIN_PRICE) < 0) {
                        throw new BadRequestException("Giá sau điều chỉnh của \"" + rt.getName() + "\" ngày " + d
                                + " là " + ri.getPrice().setScale(0, RoundingMode.HALF_UP).toPlainString()
                                + " ₫, thấp hơn giá tối thiểu 50.000 ₫. Không có ngày nào được cập nhật.");
                    }
                }

                // Update allotment
                if (req.getAllotment() != null && req.getAllotment().getMode() != null) {
                    String mode = req.getAllotment().getMode();
                    int val = req.getAllotment().getValue();
                    if ("SET".equalsIgnoreCase(mode)) {
                        ri.setAvailableRooms(Math.min(val, ri.getTotalRooms()));
                    } else if ("REDUCE".equalsIgnoreCase(mode)) {
                        ri.setAvailableRooms(Math.max(0, ri.getAvailableRooms() - val));
                    }
                }

                // Update closed
                if (req.getClosed() != null) {
                    ri.setClosed(req.getClosed());
                }

                roomInventoryRepository.save(ri);
                count++;
            }
        }

        return InventoryBulkResult.builder().updatedCount(count).build();
    }

    private static LocalDate parseDate(String value, String label) {
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new BadRequestException("Ngày " + label + " không hợp lệ (định dạng yyyy-MM-dd).");
        }
    }

    /** Kiểm tra tham số điều chỉnh trước khi ghi (null value trước đây gây NullPointerException → 500). */
    private static void validateBulkAdjust(InventoryBulkRequest req) {
        if (req.getPrice() != null && req.getPrice().getMode() != null) {
            String mode = req.getPrice().getMode().toUpperCase();
            BigDecimal val = req.getPrice().getValue();
            switch (mode) {
                case "RESET" -> { }
                case "SET" -> {
                    if (val == null || val.compareTo(MIN_PRICE) < 0) throw new BadRequestException("Giá đặt phải từ 50.000 ₫ trở lên.");
                }
                case "PERCENT" -> {
                    if (val == null || val.compareTo(new BigDecimal("-90")) < 0 || val.compareTo(new BigDecimal("500")) > 0) {
                        throw new BadRequestException("Điều chỉnh theo % phải từ -90% đến +500%.");
                    }
                }
                case "AMOUNT" -> {
                    if (val == null) throw new BadRequestException("Vui lòng nhập số tiền điều chỉnh.");
                }
                default -> throw new BadRequestException("Kiểu điều chỉnh giá không hợp lệ: " + req.getPrice().getMode());
            }
        }
        if (req.getAllotment() != null && req.getAllotment().getMode() != null) {
            String mode = req.getAllotment().getMode().toUpperCase();
            Integer val = req.getAllotment().getValue();
            if (!mode.equals("SET") && !mode.equals("REDUCE")) {
                throw new BadRequestException("Kiểu điều chỉnh số phòng không hợp lệ: " + req.getAllotment().getMode());
            }
            if (val == null || val < 0) throw new BadRequestException("Số phòng điều chỉnh phải là số không âm.");
        }
    }

    private RoomInventoryDto toDto(RoomInventory ri) {
        BigDecimal base = (ri.getRoomType() != null && ri.getRoomType().getBasePrice() != null)
                ? ri.getRoomType().getBasePrice()
                : BigDecimal.ZERO;
        BigDecimal eff = (ri.getPrice() != null) ? ri.getPrice() : base;

        return RoomInventoryDto.builder()
                .id(ri.getId())
                .roomTypeId(ri.getRoomType() != null ? ri.getRoomType().getId() : null)
                .date(ri.getDate().toString())
                .totalRooms(ri.getTotalRooms())
                .availableRooms(ri.getAvailableRooms())
                .heldRooms(ri.getHeldRooms())
                .price(ri.getPrice())
                .closed(ri.isClosed())
                .version(ri.getVersion() != null ? ri.getVersion() : 0L)
                .effectivePrice(eff)
                .build();
    }
}

