package com.mego.backend.inventory;

import com.mego.backend.inventory.internal.entity.RoomType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Mã hạng phòng ở trang khách: luôn room-<id>, vẫn nhận mã kiểu cũ của dữ liệu mẫu. */
class RoomTypePublicIdTest {

    private static RoomType roomType(long id, String description) {
        RoomType rt = RoomType.builder().hotelId(2L).name("Deluxe").description(description).build();
        rt.setId(id);
        return rt;
    }

    @Test
    void publicIdIsAlwaysNumeric() {
        assertThat(roomType(3, "room-furama-deluxe-garden|https://img/x.jpg").publicId()).isEqualTo("room-3");
        assertThat(roomType(17, "Phòng do đối tác tạo").publicId()).isEqualTo("room-17");
    }

    @Test
    void acceptsNumericPrefixedAndLegacyIds() {
        RoomType rt = roomType(3, "room-furama-deluxe-garden|https://img/x.jpg");
        assertThat(rt.matchesPublicId("3")).isTrue();
        assertThat(rt.matchesPublicId("room-3")).isTrue();
        assertThat(rt.matchesPublicId(" room-furama-deluxe-garden ")).isTrue();
        assertThat(rt.legacyPublicId()).isEqualTo("room-furama-deluxe-garden");
    }

    @Test
    void rejectsOtherIds() {
        RoomType rt = roomType(3, "room-furama-deluxe-garden|https://img/x.jpg");
        assertThat(rt.matchesPublicId("room-4")).isFalse();
        assertThat(rt.matchesPublicId("room-furama-ocean-suite")).isFalse();
        assertThat(rt.matchesPublicId("")).isFalse();
        assertThat(rt.matchesPublicId(null)).isFalse();
        // Mô tả thường (không có "|") không sinh mã kiểu cũ
        assertThat(roomType(17, "Phòng đẹp | view biển").legacyPublicId()).isEqualTo("Phòng đẹp");
        assertThat(roomType(18, "Phòng đẹp").legacyPublicId()).isNull();
    }
}
