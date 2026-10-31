package com.mego.backend.auth.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.domain.UserStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDate;

/**
 * Tài khoản người dùng hệ thống MeGo.
 * Bao gồm cả CUSTOMER, PARTNER, PARTNER_STAFF và ADMIN.
 * Xóa mềm bằng trường {@code status} (LOCKED thay vì xóa vật lý).
 */
@Entity
@Table(
        name = "auth_users",
        indexes = {
                @Index(name = "idx_user_email", columnList = "email"),
                @Index(name = "idx_user_role", columnList = "role"),
                @Index(name = "idx_user_status", columnList = "status")
        },
        uniqueConstraints = @UniqueConstraint(name = "uq_user_email", columnNames = "email")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    /** Email đăng nhập – duy nhất, dùng làm username. */
    @NotBlank
    @Email
    @Column(name = "email", nullable = false, length = 255)
    private String email;

    /** Mật khẩu đã hash bằng BCrypt – KHÔNG lưu plaintext. */
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    /** Họ và tên đầy đủ. */
    @NotBlank
    @Size(max = 150)
    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    /** Số điện thoại liên lạc. */
    @Size(max = 20)
    @Column(name = "phone", length = 20)
    private String phone;

    /** URL ảnh đại diện (Cloudinary hoặc S3). */
    @Column(name = "avatar_url", length = 1000)
    private String avatarUrl;

    /** Ngày sinh – tùy chọn, dùng cho ưu đãi sinh nhật. */
    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    /** Giới tính: MALE / FEMALE / OTHER (lưu String để linh hoạt). */
    @Column(name = "gender", length = 10)
    private String gender;

    /** Quốc tịch (vd: Việt Nam). */
    @Column(name = "nationality", length = 100)
    private String nationality;

    /** Địa chỉ thường trú. */
    @Column(name = "address", length = 500)
    private String address;

    /** Vai trò trong hệ thống. */
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private RoleName role;

    /** Trạng thái tài khoản – xóa mềm bằng cách chuyển sang LOCKED. */
    @NotNull
    @Enumerated(EnumType.STRING)
    @Builder.Default
    @Column(name = "status", nullable = false, length = 30)
    private UserStatus status = UserStatus.PENDING_VERIFICATION;

    /** Cờ xác nhận email (gửi link xác minh sau đăng ký). */
    @Builder.Default
    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    /** Điểm tích lũy loyalty (cộng sau mỗi booking hoàn thành). */
    @Builder.Default
    @Column(name = "loyalty_points", nullable = false)
    private int loyaltyPoints = 0;

    /**
     * Hạng thành viên hiện tại – cập nhật tự động khi loyaltyPoints thay đổi.
     * LAZY để tránh N+1 khi load danh sách user.
     */
    @Column(name = "member_tier_id")
    private Long memberTierId;

    /** Thời điểm đăng nhập gần nhất. */
    @Column(name = "last_login_at")
    private java.time.LocalDateTime lastLoginAt;

    /** Thông tin đình chỉ tài khoản. */
    @Column(name = "suspension_reason", length = 255)
    private String suspensionReason;

    @Column(name = "suspension_note", length = 1000)
    private String suspensionNote;

    @Column(name = "suspension_duration", length = 50)
    private String suspensionDuration;

    @Column(name = "suspended_at")
    private java.time.LocalDateTime suspendedAt;

    @Column(name = "suspended_by", length = 150)
    private String suspendedBy;
}
