package com.mego.backend.booking.internal.entity;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "booking_bookings",
        indexes = {
                @Index(name = "idx_booking_code", columnList = "booking_code"),
                @Index(name = "idx_booking_user", columnList = "user_id"),
                @Index(name = "idx_booking_status", columnList = "status"),
                @Index(name = "idx_booking_hotel", columnList = "hotel_id"),
                @Index(name = "idx_booking_hotel_status_created", columnList = "hotel_id, status, created_at"),
                @Index(name = "idx_booking_status_hold_exp", columnList = "status, hold_expires_at")
        },
        uniqueConstraints = @UniqueConstraint(name = "uq_booking_code", columnNames = "booking_code")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Booking extends BaseEntity {

    @Column(name = "booking_code", nullable = false, length = 64)
    private String bookingCode;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "hotel_id", length = 100)
    private String hotelId;

    @Column(name = "hotel_name", length = 255)
    private String hotelName;

    @Column(name = "hotel_address", length = 500)
    private String hotelAddress;

    @Column(name = "hotel_image_url", length = 1000)
    private String hotelImageUrl;

    @Column(name = "room_type_id", length = 100)
    private String roomTypeId;

    @Column(name = "room_name", length = 255)
    private String roomName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private BookingStatus status;

    @Builder.Default
    @Column(name = "payment_status", length = 30)
    private String paymentStatus = "UNPAID";

    @Builder.Default
    @Column(name = "payment_method", length = 100)
    private String paymentMethod = "Chưa chọn";

    @Column(name = "check_in_date")
    private LocalDate checkInDate;

    @Column(name = "check_out_date")
    private LocalDate checkOutDate;

    @Column(name = "number_of_nights")
    private int numberOfNights;

    @Column(name = "number_of_rooms")
    private int numberOfRooms;

    @Column(name = "number_of_guests")
    private int numberOfGuests;

    @Column(name = "price_per_night", precision = 15, scale = 2)
    private BigDecimal pricePerNight;

    @Column(name = "subtotal", precision = 15, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "discounted_subtotal", precision = 15, scale = 2)
    private BigDecimal discountedSubtotal;

    @Column(name = "service_fee", precision = 15, scale = 2)
    private BigDecimal serviceFee;

    @Column(name = "service_fee_rate", precision = 5, scale = 4)
    private BigDecimal serviceFeeRate;

    @Column(name = "taxes", precision = 15, scale = 2)
    private BigDecimal taxes;

    @Column(name = "tax_rate", precision = 5, scale = 4)
    private BigDecimal taxRate;

    @Column(name = "discount", precision = 15, scale = 2)
    private BigDecimal discount;

    @Column(name = "total", precision = 15, scale = 2)
    private BigDecimal total;

    @Column(name = "hold_until")
    private LocalDateTime holdUntil;

    @Builder.Default
    @Column(name = "reviewed")
    private Boolean reviewed = false;

    @Column(name = "contact_name", length = 150)
    private String contactName;

    @Column(name = "contact_email", length = 255)
    private String contactEmail;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    @Column(name = "guest_name", length = 150)
    private String guestName;

    @Column(name = "guest_phone", length = 30)
    private String guestPhone;

    @Column(name = "guest_citizen_id", length = 20)
    private String guestCitizenId;

    @Column(name = "contact_citizen_id", length = 20)
    private String contactCitizenId;

    @Column(name = "special_request", columnDefinition = "TEXT")
    private String specialRequest;

    @Column(name = "cancellation_policy", length = 500)
    private String cancellationPolicy;

    @Builder.Default
    @Column(name = "pay_at_hotel")
    private Boolean payAtHotel = false;

    @Column(name = "paid_amount", precision = 15, scale = 2)
    private BigDecimal paidAmount;

    @Column(name = "room_id")
    private Long roomId;

    @Column(name = "room_number", length = 50)
    private String roomNumber;

    @Builder.Default
    @Column(name = "adults")
    private int adults = 2;

    @Builder.Default
    @Column(name = "children")
    private int children = 0;

    @Builder.Default
    @Column(name = "channel", length = 50)
    private String channel = "MEGO_WEB";

    @Column(name = "member_tier", length = 50)
    private String memberTier;

    @Column(name = "checked_in_at")
    private LocalDateTime checkedInAt;

    @Column(name = "checked_out_at")
    private LocalDateTime checkedOutAt;

    @Column(name = "no_show_at")
    private LocalDateTime noShowAt;

    @Column(name = "expected_arrival", length = 20)
    private String expectedArrival;

    @Column(name = "voucher_code", length = 50)
    private String voucherCode;

    @Column(name = "request_reply", columnDefinition = "TEXT")
    private String requestReply;

    @Column(name = "cancellation_status", length = 30)
    private String cancellationStatus;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "cancellation_penalty", precision = 15, scale = 2)
    private BigDecimal cancellationPenalty;

    @Column(name = "cancellation_refund", precision = 15, scale = 2)
    private BigDecimal cancellationRefund;

    @Column(name = "cancellation_decided_at")
    private LocalDateTime cancellationDecidedAt;

    @Column(name = "cancellation_note", length = 1000)
    private String cancellationNote;

    /**
     * Trạng thái tồn kho của đơn: {@code HELD} (đang giữ chờ thanh toán), {@code SOLD} (đã trừ phòng),
     * {@code RELEASED} (đã hoàn). {@code null} = đơn cũ tạo trước khi có giữ phòng → không đụng tồn kho.
     */
    @Column(name = "inventory_state", length = 20)
    private String inventoryState;

    /** Số điểm MeGo Club đã dùng cho đơn (để hoàn khi hủy). */
    @Column(name = "points_used")
    private Integer pointsUsed;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "hold_expires_at")
    private LocalDateTime holdExpiresAt;

    @Column(name = "claimed_at")
    private LocalDateTime claimedAt;

    @Column(name = "partner_respond_by")
    private LocalDateTime partnerRespondBy;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "rejected_reason", length = 500)
    private String rejectedReason;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Builder.Default
    @Column(name = "partner_overdue_notified")
    private Boolean partnerOverdueNotified = false;

    /** Snapshot tài khoản ngân hàng của khách sạn tại thời điểm đặt phòng. */
    @Column(name = "bank_code", length = 30)
    private String bankCode;

    @Column(name = "bank_name", length = 120)
    private String bankName;

    @Column(name = "account_no", length = 50)
    private String accountNo;

    @Column(name = "account_name", length = 150)
    private String accountName;

    @Column(name = "qr_image_url", length = 1000)
    private String qrImageUrl;
    /** Ảnh giao dịch khách tải lên để khách sạn đối chiếu (không bắt buộc, thêm sau được). */
    @Column(name = "payment_proof_url", length = 1000)
    private String paymentProofUrl;

    @Column(name = "payment_proof_at")
    private LocalDateTime paymentProofAt;

    /** Lý do khách sạn từ chối xác nhận thanh toán. */
    @Column(name = "payment_note", length = 500)
    private String paymentNote;

    @Column(name = "cancellation_requested_at")
    private LocalDateTime cancellationRequestedAt;

    /** Mã tham chiếu giao dịch MeGo đã hoàn tiền cho khách (admin nhập khi đánh dấu đã hoàn). */
    @Column(name = "refund_reference", length = 100)
    private String refundReference;

    @Column(name = "refund_completed_at")
    private LocalDateTime refundCompletedAt;

    public boolean isReviewed() {
        return Boolean.TRUE.equals(reviewed);
    }

    public boolean isPayAtHotel() {
        return Boolean.TRUE.equals(payAtHotel);
    }
}

