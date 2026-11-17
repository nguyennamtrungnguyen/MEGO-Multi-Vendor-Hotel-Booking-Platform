package com.mego.backend.booking.internal.repository;

import com.mego.backend.booking.internal.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndStatus(Long userId, com.mego.backend.booking.internal.domain.BookingStatus status);

    Optional<Booking> findByBookingCode(String bookingCode);

    Optional<Booking> findByIdAndUserId(Long id, Long userId);

    Optional<Booking> findByBookingCodeAndUserId(String bookingCode, Long userId);

    List<Booking> findByHotelIdOrderByCreatedAtDesc(String hotelId);

    /**
     * Đơn của một khách sạn theo mọi khóa có thể có trong cột {@code hotel_id} (chuỗi):
     * id số (chuẩn từ nay) và slug (đơn tạo trước khi chuẩn hóa).
     */
    List<Booking> findByHotelIdInOrderByCreatedAtDesc(java.util.Collection<String> hotelIds);

    /** Có đơn nào (mọi trạng thái) đặt hạng phòng này không; {@code room_type_id} lưu "5" hoặc "room-5". */
    boolean existsByRoomTypeIdIn(java.util.Collection<String> roomTypeIds);

    /** Có đơn còn hiệu lực (đã xác nhận / đang ở) được gán vào buồng này không. */
    boolean existsByRoomIdAndStatusIn(Long roomId, java.util.Collection<com.mego.backend.booking.internal.domain.BookingStatus> statuses);

    /** Đơn chờ thanh toán / chờ khách sạn xác nhận thanh toán đã quá hạn giữ chỗ. */
    List<Booking> findByStatusAndPaymentStatusInAndHoldUntilBefore(
            com.mego.backend.booking.internal.domain.BookingStatus status,
            java.util.Collection<String> paymentStatuses,
            java.time.LocalDateTime before);

    /** Đơn chờ thanh toán chưa trả tiền đã quá hạn giữ chỗ (job dọn đơn hết hạn). */
    List<Booking> findByStatusAndPaymentStatusAndHoldUntilBefore(
            com.mego.backend.booking.internal.domain.BookingStatus status,
            String paymentStatus,
            java.time.LocalDateTime before);
}

