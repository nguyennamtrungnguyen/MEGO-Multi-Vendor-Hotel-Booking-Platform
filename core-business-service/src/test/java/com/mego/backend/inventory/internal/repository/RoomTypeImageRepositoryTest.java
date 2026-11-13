package com.mego.backend.inventory.internal.repository;

import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.entity.RoomTypeImage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class RoomTypeImageRepositoryTest {

    @Autowired
    private RoomTypeRepository roomTypeRepository;

    @Autowired
    private RoomTypeImageRepository roomTypeImageRepository;

    @Test
    void loadsImagesForRequestedRoomTypesInStableOrder() {
        RoomType firstRoomType = saveRoomType("First room");
        RoomType secondRoomType = saveRoomType("Second room");
        RoomType roomTypeWithoutImages = saveRoomType("No images");

        RoomTypeImage firstBySortOrder = saveImage(firstRoomType, "first-low", 1);
        RoomTypeImage secondBySortOrder = saveImage(firstRoomType, "first-high", 2);
        RoomTypeImage sameSortOrderById = saveImage(firstRoomType, "first-low-second", 1);
        saveImage(secondRoomType, "second-only", 1);

        List<RoomTypeImage> images = roomTypeImageRepository.findOrderedByRoomTypeIds(
                List.of(roomTypeWithoutImages.getId(), secondRoomType.getId(), firstRoomType.getId())
        );

        assertEquals(
                List.of(firstBySortOrder.getId(), sameSortOrderById.getId(), secondBySortOrder.getId()),
                images.stream()
                        .filter(image -> image.getRoomType().getId().equals(firstRoomType.getId()))
                        .map(RoomTypeImage::getId)
                        .toList()
        );
        assertEquals(
                List.of(firstRoomType.getId(), firstRoomType.getId(), firstRoomType.getId(), secondRoomType.getId()),
                images.stream().map(image -> image.getRoomType().getId()).toList()
        );
    }

    private RoomType saveRoomType(String name) {
        return roomTypeRepository.saveAndFlush(RoomType.builder()
                .hotelId(999L)
                .name(name)
                .maxAdults(2)
                .maxChildren(0)
                .basePrice(BigDecimal.valueOf(100_000))
                .totalRooms(1)
                .build());
    }

    private RoomTypeImage saveImage(RoomType roomType, String url, int sortOrder) {
        return roomTypeImageRepository.saveAndFlush(RoomTypeImage.builder()
                .roomType(roomType)
                .url(url)
                .sortOrder(sortOrder)
                .build());
    }
}
