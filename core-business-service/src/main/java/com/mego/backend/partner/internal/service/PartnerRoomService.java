package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.inventory.internal.entity.RoomInventory;
import com.mego.backend.inventory.internal.repository.RoomInventoryRepository;
import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.hotel.HotelChangedEvent;
import com.mego.backend.inventory.internal.domain.RoomStatus;
import com.mego.backend.inventory.internal.entity.Room;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.entity.RoomTypeImage;
import com.mego.backend.inventory.internal.repository.RoomRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeImageRepository;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerRoomService {

    private final RoomTypeRepository roomTypeRepository;
    private final RoomTypeImageRepository roomTypeImageRepository;
    private final RoomRepository roomRepository;
    private final RoomInventoryRepository roomInventoryRepository;
    private final BookingRepository bookingRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final PartnerAuthHelper authHelper;

    /** Hạng phòng thuộc khách sạn của đối tác đang đăng nhập, ngược lại 404. */
    private RoomType ownedRoomType(Long roomTypeId) {
        RoomType rt = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("RoomType", "id", roomTypeId));
        authHelper.assertOwnsHotel(rt.getHotelId());
        return rt;
    }

    private Room ownedRoom(Long roomId) {
        Room r = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room", "id", roomId));
        authHelper.assertOwnsHotel(r.getRoomType() != null ? r.getRoomType().getHotelId() : null);
        return r;
    }

    @Transactional(readOnly = true)
    public List<RoomTypeDto> listRoomTypes(Long hotelId) {
        authHelper.assertOwnsHotel(hotelId);
        List<RoomType> list = roomTypeRepository.findByHotelId(hotelId);
        return list.stream().map(this::toRoomTypeDto).collect(Collectors.toList());
    }

    @Transactional
    public RoomTypeDto createRoomType(Long hotelId, RoomTypeRequest req) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        authHelper.assertOwnsHotel(hotelId);
        validateRoomType(req);
        RoomType rt = RoomType.builder()
                .hotelId(hotelId)
                .name(req.getName())
                .description(req.getDescription())
                .areaM2(req.getAreaM2())
                .maxAdults(req.getMaxAdults())
                .maxChildren(req.getMaxChildren())
                .bedType(req.getBedType())
                .basePrice(req.getBasePrice())
                .totalRooms(req.getTotalRooms())
                .active(req.isActive())
                .amenityIds(req.getAmenityIds() != null ? new HashSet<>(req.getAmenityIds()) : new HashSet<>())
                .build();

        RoomType saved = roomTypeRepository.save(rt);

        if (req.getImageUrls() != null) {
            for (int i = 0; i < req.getImageUrls().size(); i++) {
                RoomTypeImage img = RoomTypeImage.builder()
                        .roomType(saved)
                        .url(req.getImageUrls().get(i))
                        .sortOrder(i)
                        .build();
                roomTypeImageRepository.save(img);
                saved.addImage(img);
            }
        }

        eventPublisher.publishEvent(new HotelChangedEvent(hotelId, HotelChangedEvent.ChangeType.UPDATED));
        return toRoomTypeDto(saved);
    }

    @Transactional
    public RoomTypeDto updateRoomType(Long roomTypeId, RoomTypeRequest req) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        RoomType rt = ownedRoomType(roomTypeId);
        validateRoomType(req);
        syncFutureInventory(rt, rt.getTotalRooms(), req.getTotalRooms());

        rt.setName(req.getName());
        rt.setDescription(req.getDescription());
        rt.setAreaM2(req.getAreaM2());
        rt.setMaxAdults(req.getMaxAdults());
        rt.setMaxChildren(req.getMaxChildren());
        rt.setBedType(req.getBedType());
        rt.setBasePrice(req.getBasePrice());
        rt.setTotalRooms(req.getTotalRooms());
        rt.setActive(req.isActive());
        if (req.getAmenityIds() != null) {
            rt.setAmenityIds(new HashSet<>(req.getAmenityIds()));
        }

        if (req.getImageUrls() != null) {
            List<RoomTypeImage> oldImages = roomTypeImageRepository.findByRoomTypeIdOrderBySortOrderAscIdAsc(roomTypeId);
            roomTypeImageRepository.deleteAll(oldImages);
            rt.getImages().clear();

            for (int i = 0; i < req.getImageUrls().size(); i++) {
                RoomTypeImage img = RoomTypeImage.builder()
                        .roomType(rt)
                        .url(req.getImageUrls().get(i))
                        .sortOrder(i)
                        .build();
                roomTypeImageRepository.save(img);
                rt.addImage(img);
            }
        }

        roomTypeRepository.save(rt);
        eventPublisher.publishEvent(new HotelChangedEvent(rt.getHotelId(), HotelChangedEvent.ChangeType.UPDATED));
        return toRoomTypeDto(rt);
    }

    @Transactional
    public RoomTypeDto setRoomTypeActive(Long roomTypeId, boolean active) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        RoomType rt = ownedRoomType(roomTypeId);
        rt.setActive(active);
        roomTypeRepository.save(rt);
        eventPublisher.publishEvent(new HotelChangedEvent(rt.getHotelId(), HotelChangedEvent.ChangeType.UPDATED));
        return toRoomTypeDto(rt);
    }

    @Transactional
    public void deleteRoomType(Long roomTypeId) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        RoomType rt = ownedRoomType(roomTypeId);
        Long hotelId = rt.getHotelId();
        // Đơn lưu room_type_id dạng "5" hoặc "room-5"; đã có đơn thì giữ hạng phòng để còn lịch sử, chỉ cho ngừng bán
        if (bookingRepository.existsByRoomTypeIdIn(List.of(String.valueOf(roomTypeId), "room-" + roomTypeId))) {
            throw new BadRequestException("Hạng phòng đã có đơn đặt nên không xóa được. Hãy chuyển sang ngừng bán.");
        }
        List<Room> rooms = roomRepository.findByRoomTypeId(roomTypeId);
        roomRepository.deleteAll(rooms);
        roomInventoryRepository.deleteByRoomTypeId(roomTypeId);
        roomTypeImageRepository.deleteAll(roomTypeImageRepository.findByRoomTypeIdOrderBySortOrderAscIdAsc(roomTypeId));
        rt.getImages().clear();
        roomTypeRepository.delete(rt);
        eventPublisher.publishEvent(new HotelChangedEvent(hotelId, HotelChangedEvent.ChangeType.UPDATED));
    }

    @Transactional(readOnly = true)
    public List<RoomDto> listHotelRooms(Long hotelId) {
        authHelper.assertOwnsHotel(hotelId);
        List<RoomType> roomTypes = roomTypeRepository.findByHotelId(hotelId);
        List<Long> typeIds = roomTypes.stream().map(RoomType::getId).collect(Collectors.toList());
        if (typeIds.isEmpty()) return List.of();
        List<Room> rooms = roomRepository.findByRoomTypeIdIn(typeIds);
        return rooms.stream().map(this::toRoomDto).collect(Collectors.toList());
    }

    /**
     * Sơ đồ phòng: mọi phòng vật lý của khách sạn kèm khách đang ở. Phòng có đơn CHECKED_IN luôn hiện "Có khách"
     * dù cột trạng thái chưa kịp cập nhật.
     */
    @Transactional(readOnly = true)
    public List<RoomBoardItemDto> roomBoard(Long hotelId) {
        authHelper.assertOwnsHotel(hotelId);
        Map<Long, RoomType> typeById = roomTypeRepository.findByHotelId(hotelId).stream()
                .collect(Collectors.toMap(RoomType::getId, rt -> rt));
        if (typeById.isEmpty()) return List.of();
        List<Room> rooms = roomRepository.findByRoomTypeIdIn(new ArrayList<>(typeById.keySet()));
        if (rooms.isEmpty()) return List.of();
        Map<Long, Booking> stays = bookingRepository
                .findByRoomIdInAndStatus(rooms.stream().map(Room::getId).toList(), BookingStatus.CHECKED_IN).stream()
                .collect(Collectors.toMap(Booking::getRoomId, b -> b, (a, b) -> a));
        return rooms.stream().map(r -> toBoardItem(r, typeById, stays.get(r.getId()))).collect(Collectors.toList());
    }

    /**
     * Đổi nhanh trạng thái phòng (dọn xong, bảo trì...). "Có khách" chỉ đặt được qua nhận phòng và phòng đang có
     * khách phải trả phòng trước, để sơ đồ luôn khớp với đơn.
     */
    @Transactional
    public RoomDto setRoomStatus(Long roomId, RoomStatus status) {
        authHelper.requirePermission(PartnerPermission.BOOKING_CHECKIN_CHECKOUT);
        Room room = ownedRoom(roomId);
        if (status == null) throw new BadRequestException("Thiếu trạng thái phòng.");
        if (status == RoomStatus.OCCUPIED) {
            throw new BadRequestException("Trạng thái \"Có khách\" chỉ đặt được khi nhận phòng cho một đơn.");
        }
        if (!bookingRepository.findByRoomIdInAndStatus(List.of(roomId), BookingStatus.CHECKED_IN).isEmpty()) {
            throw new BadRequestException("Phòng " + room.getRoomNumber() + " đang có khách. Hãy trả phòng cho đơn trước.");
        }
        room.setStatus(status);
        roomRepository.save(room);
        return toRoomDto(room);
    }

    private RoomBoardItemDto toBoardItem(Room r, Map<Long, RoomType> typeById, Booking stay) {
        Long typeId = r.getRoomType() != null ? r.getRoomType().getId() : null;
        RoomType type = typeId != null ? typeById.get(typeId) : null;
        return RoomBoardItemDto.builder()
                .id(r.getId())
                .roomTypeId(typeId)
                .roomTypeName(type != null ? type.getName() : null)
                .roomNumber(r.getRoomNumber())
                .floor(r.getFloor())
                .status(stay != null ? RoomStatus.OCCUPIED : r.getStatus())
                .bookingId(stay != null ? stay.getId() : null)
                .bookingCode(stay != null ? stay.getBookingCode() : null)
                // Người đang ở trong phòng: tên khách lưu trú nếu có, không thì tên người đặt
                .guestName(stay == null ? null
                        : stay.getGuestName() != null && !stay.getGuestName().isBlank() ? stay.getGuestName() : stay.getContactName())
                .checkIn(stay != null && stay.getCheckInDate() != null ? stay.getCheckInDate().toString() : null)
                .checkOut(stay != null && stay.getCheckOutDate() != null ? stay.getCheckOutDate().toString() : null)
                .build();
    }

    @Transactional(readOnly = true)
    public List<RoomDto> listRooms(Long roomTypeId) {
        ownedRoomType(roomTypeId);
        return roomRepository.findByRoomTypeId(roomTypeId).stream().map(this::toRoomDto).collect(Collectors.toList());
    }

    @Transactional
    public RoomDto createRoom(Long roomTypeId, RoomRequest req) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        RoomType rt = ownedRoomType(roomTypeId);

        if (roomRepository.existsByRoomTypeIdAndRoomNumber(roomTypeId, req.getRoomNumber())) {
            throw new BadRequestException("Số phòng \"" + req.getRoomNumber() + "\" đã tồn tại trong hạng phòng này.");
        }
        Room r = Room.builder()
                .roomType(rt)
                .roomNumber(req.getRoomNumber())
                .floor(req.getFloor())
                .status(req.getStatus() != null ? req.getStatus() : RoomStatus.AVAILABLE)
                .build();
        Room saved = roomRepository.save(r);
        return toRoomDto(saved);
    }

    @Transactional
    public RoomDto updateRoom(Long roomId, RoomRequest req) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        Room r = ownedRoom(roomId);

        Long currentRtId = r.getRoomType() != null ? r.getRoomType().getId() : null;
        if (!r.getRoomNumber().equalsIgnoreCase(req.getRoomNumber()) &&
                currentRtId != null &&
                roomRepository.existsByRoomTypeIdAndRoomNumber(currentRtId, req.getRoomNumber())) {
            throw new BadRequestException("Số phòng \"" + req.getRoomNumber() + "\" đã tồn tại trong hạng phòng này.");
        }

        r.setRoomNumber(req.getRoomNumber());
        r.setFloor(req.getFloor());
        if (req.getStatus() != null) r.setStatus(req.getStatus());
        roomRepository.save(r);
        return toRoomDto(r);
    }

    @Transactional
    public void deleteRoom(Long roomId) {
        authHelper.requirePermission(PartnerPermission.HOTEL_INFO_EDIT);
        Room room = ownedRoom(roomId);
        if (room.getStatus() == RoomStatus.OCCUPIED
                || bookingRepository.existsByRoomIdAndStatusIn(roomId, List.of(BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN))) {
            throw new BadRequestException("Buồng " + room.getRoomNumber() + " đang có khách hoặc đã được gán cho đơn, không xóa được.");
        }
        roomRepository.delete(room);
    }

    static final int MAX_TOTAL_ROOMS = 999;
    private static final BigDecimal MIN_BASE_PRICE = new BigDecimal("50000");
    private static final DateTimeFormatter VN_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    static void validateRoomType(RoomTypeRequest req) {
        if (req == null) throw new BadRequestException("Thiếu dữ liệu hạng phòng.");
        if (req.getName() == null || req.getName().trim().length() < 2) throw new BadRequestException("Tên hạng phòng tối thiểu 2 ký tự.");
        if (req.getTotalRooms() < 1 || req.getTotalRooms() > MAX_TOTAL_ROOMS) {
            throw new BadRequestException("Số phòng của hạng từ 1 đến " + MAX_TOTAL_ROOMS + ".");
        }
        if (req.getBasePrice() == null || req.getBasePrice().compareTo(MIN_BASE_PRICE) < 0) {
            throw new BadRequestException("Giá cơ bản tối thiểu 50.000 ₫.");
        }
        if (req.getMaxAdults() < 1) throw new BadRequestException("Số người lớn tối đa phải từ 1.");
        if (req.getMaxChildren() < 0) throw new BadRequestException("Số trẻ em tối đa không âm.");
    }

    /**
     * Đổi tổng số phòng của hạng → cập nhật các đêm tồn kho từ hôm nay trở đi (trước đây chỉ đổi RoomType nên
     * tồn kho cũ vẫn bán theo số cũ). Số phòng trống đổi theo chênh lệch; không cho giảm dưới số phòng đã bán,
     * đang giữ hoặc đã khóa tay của bất kỳ đêm nào.
     */
    private void syncFutureInventory(RoomType rt, int oldTotal, int newTotal) {
        if (oldTotal == newTotal) return;
        List<RoomInventory> nights = roomInventoryRepository.findAndLockByRoomTypeIdAndDateFrom(rt.getId(), LocalDate.now());
        for (RoomInventory n : nights) {
            int committed = n.getTotalRooms() - n.getAvailableRooms();
            if (newTotal < committed) {
                throw new BadRequestException("Ngày " + n.getDate().format(VN_DATE) + " đã có " + committed
                        + " phòng được bán, giữ chỗ hoặc khóa; không thể giảm còn " + newTotal + " phòng.");
            }
        }
        for (RoomInventory n : nights) {
            int committed = n.getTotalRooms() - n.getAvailableRooms();
            n.setTotalRooms(newTotal);
            n.setAvailableRooms(newTotal - committed);
        }
        roomInventoryRepository.saveAll(nights);
        log.info("[PartnerRoom] Hạng phòng {}: tổng phòng {} → {}, cập nhật {} đêm tồn kho", rt.getId(), oldTotal, newTotal, nights.size());
    }

    private RoomTypeDto toRoomTypeDto(RoomType rt) {
        List<RoomTypeImage> images = roomTypeImageRepository.findByRoomTypeIdOrderBySortOrderAscIdAsc(rt.getId());
        List<RoomTypeImageDto> imageDtos = images.stream().map(img -> RoomTypeImageDto.builder()
                .id(img.getId())
                .url(img.getUrl())
                .sortOrder(img.getSortOrder())
                .build()
        ).collect(Collectors.toList());

        List<Long> amenityIds = rt.getAmenityIds() != null
                ? new ArrayList<>(rt.getAmenityIds())
                : new ArrayList<>();

        return RoomTypeDto.builder()
                .id(rt.getId())
                .hotelId(rt.getHotelId())
                .name(rt.getName())
                .description(rt.getDescription())
                .areaM2(rt.getAreaM2())
                .maxAdults(rt.getMaxAdults())
                .maxChildren(rt.getMaxChildren())
                .bedType(rt.getBedType())
                .basePrice(rt.getBasePrice())
                .totalRooms(rt.getTotalRooms())
                .active(rt.isActive())
                .amenityIds(amenityIds)
                .images(imageDtos)
                .build();
    }

    private RoomDto toRoomDto(Room r) {
        return RoomDto.builder()
                .id(r.getId())
                .roomTypeId(r.getRoomType() != null ? r.getRoomType().getId() : null)
                .roomNumber(r.getRoomNumber())
                .floor(r.getFloor())
                .status(r.getStatus())
                .build();
    }
}
