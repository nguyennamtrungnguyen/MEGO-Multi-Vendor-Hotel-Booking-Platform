package com.mego.backend.partner.internal.service;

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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerRoomService {

    private final RoomTypeRepository roomTypeRepository;
    private final RoomTypeImageRepository roomTypeImageRepository;
    private final RoomRepository roomRepository;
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
        List<Room> rooms = roomRepository.findByRoomTypeId(roomTypeId);
        roomRepository.deleteAll(rooms);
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
        roomRepository.delete(ownedRoom(roomId));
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
