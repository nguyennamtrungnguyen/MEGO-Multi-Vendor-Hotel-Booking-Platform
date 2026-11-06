package com.mego.backend.hotel;

/**
 * Sự kiện thông báo thay đổi thông tin khách sạn (Tạo mới, Cập nhật, Thay đổi trạng thái duyệt, Xóa).
 * Dùng cho cơ chế bất đồng bộ đồng bộ Vector Embeddings vào MariaDB.
 */
public record HotelChangedEvent(
        Long hotelId,
        ChangeType type
) {
    public enum ChangeType {
        CREATED,
        UPDATED,
        STATUS_CHANGED,
        DELETED
    }
}

