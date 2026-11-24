package com.mego.backend.booking.internal.repository;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.id = :id AND b.userId = :userId")
    Optional<Booking> findByIdAndUserIdForUpdate(@Param("id") Long id, @Param("userId") Long userId);

    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndStatus(Long userId, BookingStatus status);

    Optional<Booking> findByBookingCode(String bookingCode);

    Optional<Booking> findByIdAndUserId(Long id, Long userId);

    Optional<Booking> findByBookingCodeAndUserId(String bookingCode, Long userId);

    List<Booking> findByHotelIdOrderByCreatedAtDesc(String hotelId);

    /**
     * Đơn của một khách sạn theo mọi khóa có thể có trong cột {@code hotel_id} (chuỗi):
     * id số (chuẩn từ nay) và slug (đơn tạo trước khi chuẩn hóa).
     */
    List<Booking> findByHotelIdInOrderByCreatedAtDesc(Collection<String> hotelIds);

    /** Có đơn nào (mọi trạng thái) đặt hạng phòng này không; {@code room_type_id} lưu "5" hoặc "room-5". */
    boolean existsByRoomTypeIdIn(Collection<String> roomTypeIds);

    /** Đơn đang ở theo trạng thái trong các buồng cho trước (sơ đồ phòng của đối tác). */
    List<Booking> findByRoomIdInAndStatus(Collection<Long> roomIds, BookingStatus status);

    /** Có đơn còn hiệu lực (đã xác nhận / đang ở) được gán vào buồng này không. */
    boolean existsByRoomIdAndStatusIn(Long roomId, Collection<BookingStatus> statuses);

    /** Đơn chờ thanh toán / chờ khách sạn xác nhận thanh toán đã quá hạn giữ chỗ. */
    List<Booking> findByStatusAndPaymentStatusInAndHoldUntilBefore(
            com.mego.backend.booking.internal.domain.BookingStatus status,
            java.util.Collection<String> paymentStatuses,
            java.time.LocalDateTime before);

    /** Đơn chờ thanh toán chưa trả tiền đã quá hạn giữ chỗ (job dọn đơn hết hạn). */
    List<Booking> findByStatusAndPaymentStatusAndHoldUntilBefore(
            BookingStatus status,
            String paymentStatus,
            LocalDateTime before);

    /** Đơn PENDING_PAYMENT quá hạn giữ chỗ theo holdExpiresAt hoặc holdUntil. */
    @Query("SELECT b FROM Booking b WHERE b.status = :status " +
           "AND ((b.holdExpiresAt IS NOT NULL AND b.holdExpiresAt < :now) " +
           "OR (b.holdExpiresAt IS NULL AND b.holdUntil IS NOT NULL AND b.holdUntil < :now))")
    List<Booking> findExpiredPendingBookings(@Param("status") BookingStatus status, @Param("now") LocalDateTime now);

    /** Đơn AWAITING_PARTNER_CONFIRM đã quá hạn phản hồi mà chưa gửi nhắc partner. */
    @Query("SELECT b FROM Booking b WHERE b.status = :status " +
           "AND b.partnerRespondBy IS NOT NULL AND b.partnerRespondBy < :now " +
           "AND (b.partnerOverdueNotified IS NULL OR b.partnerOverdueNotified = false)")
    List<Booking> findOverduePartnerConfirmBookings(@Param("status") BookingStatus status, @Param("now") LocalDateTime now);

    /** Đơn theo trạng thái thanh toán (hàng đợi hoàn tiền của admin), mới cập nhật trước. */
    List<Booking> findByPaymentStatusInOrderByUpdatedAtDesc(Collection<String> paymentStatuses);

    List<Booking> findByStatusAndPaymentMethodAndCreatedAtBefore(
            BookingStatus status, String paymentMethod, LocalDateTime before);

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.userId = :userId " +
           "AND b.hotelId IN :hotelIds AND b.roomTypeId IN :roomTypeIds " +
           "AND b.status IN :activeStatuses " +
           "AND b.checkInDate < :checkOut AND b.checkOutDate > :checkIn")
    boolean existsOverlappingActiveBooking(
            @Param("userId") Long userId,
            @Param("hotelIds") Collection<String> hotelIds,
            @Param("roomTypeIds") Collection<String> roomTypeIds,
            @Param("activeStatuses") Collection<BookingStatus> activeStatuses,
            @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut);
}

