package com.mego.backend.partner.internal.service;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.partner.internal.dto.PartnerMeDto;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.entity.PartnerStaff;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.partner.internal.repository.PartnerStaffRepository;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Xác định đối tác đang đăng nhập (từ JWT) và kiểm tra quyền sở hữu dữ liệu.
 *
 * <ul>
 *   <li>Không có xác thực → 401; tài khoản không gắn hồ sơ đối tác → 403.</li>
 *   <li>Dữ liệu không thuộc đối tác (khách sạn, đơn, phòng, ...) → 404, để không lộ sự tồn tại của dữ liệu người khác.</li>
 *   <li>Nhân viên (PARTNER_STAFF) dùng hồ sơ của chủ; nếu được gán {@code hotelId} thì chỉ thấy khách sạn đó.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class PartnerAuthHelper {

    private final UserRepository userRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final PartnerStaffRepository partnerStaffRepository;
    private final HotelRepository hotelRepository;

    public User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            throw new AuthenticationCredentialsNotFoundException("Vui lòng đăng nhập để tiếp tục.");
        }
        // Qua API Gateway: details = userId (X-User-Id); principal có thể là email hoặc userId
        if (auth.getDetails() instanceof Long userId) {
            Optional<User> byId = userRepository.findById(userId);
            if (byId.isPresent()) return byId.get();
        }
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Tài khoản không tồn tại."));
    }

    /** Nhân viên của đối tác (nếu người đăng nhập là PARTNER_STAFF). */
    private Optional<PartnerStaff> currentStaff(User user) {
        return partnerStaffRepository.findByUserId(user.getId());
    }

    /** Hồ sơ đối tác đã được MeGo duyệt của người đăng nhập (chủ hoặc nhân viên); chưa duyệt → 403. */
    public PartnerProfile getCurrentPartnerProfile() {
        User user = getCurrentUser();
        PartnerProfile profile = partnerProfileRepository.findByUserId(user.getId())
                .or(() -> currentStaff(user).map(PartnerStaff::getPartnerProfile))
                .orElseThrow(() -> new AccessDeniedException("Tài khoản chưa gắn với hồ sơ đối tác nào."));
        return requireApproved(profile);
    }

    public List<Hotel> getPartnerHotels() {
        User user = getCurrentUser();
        Optional<PartnerProfile> owner = partnerProfileRepository.findByUserId(user.getId());
        if (owner.isPresent()) {
            return hotelRepository.findByPartnerProfileId(requireApproved(owner.get()).getId());
        }
        PartnerStaff staff = currentStaff(user)
                .orElseThrow(() -> new AccessDeniedException("Tài khoản chưa gắn với hồ sơ đối tác nào."));
        requireApproved(staff.getPartnerProfile());
        List<Hotel> hotels = hotelRepository.findByPartnerProfileId(staff.getPartnerProfile().getId());
        if (staff.getHotelId() == null) return hotels;
        return hotels.stream().filter(h -> h.getId().equals(staff.getHotelId())).toList();
    }

    /**
     * Đối tác mới đăng ký (đã xác minh email) đăng nhập được nhưng chỉ xem trạng thái hồ sơ
     * ({@code /applications/me}); các API quản lý chỉ mở khi hồ sơ đã được duyệt.
     */
    private static PartnerProfile requireApproved(PartnerProfile profile) {
        if (profile == null || profile.getApprovalStatus() != PartnerApprovalStatus.APPROVED) {
            throw new AccessDeniedException("Hồ sơ đối tác chưa được MeGo duyệt. Vui lòng theo dõi trạng thái hồ sơ.");
        }
        return profile;
    }

    /**
     * Chủ cơ sở luôn qua; nhân viên phải được cấp {@code permission}, ngược lại 403.
     * Gọi ở đầu các hàm service của partner (bổ sung cho kiểm tra quyền sở hữu dữ liệu).
     */
    public void requirePermission(PartnerPermission permission) {
        User user = getCurrentUser();
        if (partnerProfileRepository.findByUserId(user.getId()).isPresent()) return;
        PartnerStaff staff = currentStaff(user)
                .orElseThrow(() -> new AccessDeniedException("Tài khoản chưa gắn với hồ sơ đối tác nào."));
        if (staff.getPermissions() == null || !staff.getPermissions().contains(permission.name())) {
            throw new AccessDeniedException("Bạn chưa được cấp quyền \"" + permission.label()
                    + "\". Vui lòng liên hệ chủ cơ sở.");
        }
    }

    /** Như {@link #requirePermission} nhưng trả true/false thay vì ném 403 (để ẩn từng khối trên giao diện). */
    public boolean hasPermission(PartnerPermission permission) {
        try {
            requirePermission(permission);
            return true;
        } catch (AccessDeniedException e) {
            return false;
        }
    }

    /** Thông tin người đang đăng nhập cho {@code GET /api/partner/me} (đọc PartnerProfile lazy của nhân viên → cần transaction). */
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public PartnerMeDto describeCurrentUser() {
        User user = getCurrentUser();
        Optional<PartnerProfile> owner = partnerProfileRepository.findByUserId(user.getId());
        if (owner.isPresent()) {
            return PartnerMeDto.builder()
                    .userId(user.getId())
                    .email(user.getEmail())
                    .fullName(user.getFullName())
                    .role("PARTNER")
                    .owner(true)
                    .partnerProfileId(owner.get().getId())
                    .businessName(owner.get().getBusinessName())
                    .approvalStatus(owner.get().getApprovalStatus() != null ? owner.get().getApprovalStatus().name() : null)
                    .hotelId(null)
                    .position(null)
                    .permissions(java.util.Arrays.stream(PartnerPermission.values()).map(Enum::name).toList())
                    .build();
        }
        PartnerStaff staff = currentStaff(user)
                .orElseThrow(() -> new AccessDeniedException("Tài khoản chưa gắn với hồ sơ đối tác nào."));
        PartnerProfile profile = staff.getPartnerProfile();
        return PartnerMeDto.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role("PARTNER_STAFF")
                .owner(false)
                .partnerProfileId(profile != null ? profile.getId() : null)
                .businessName(profile != null ? profile.getBusinessName() : null)
                .approvalStatus(profile != null && profile.getApprovalStatus() != null ? profile.getApprovalStatus().name() : null)
                .hotelId(staff.getHotelId())
                .position(staff.getPosition())
                .permissions(staff.getPermissions() != null ? new ArrayList<>(staff.getPermissions()) : List.of())
                .build();
    }

    /** Mọi khách sạn của một hồ sơ đối tác (ví, đối soát của admin): không lọc theo người đăng nhập. */
    public List<Hotel> hotelsOfProfile(Long partnerProfileId) {
        if (partnerProfileId == null) return List.of();
        return hotelRepository.findByPartnerProfileId(partnerProfileId);
    }

    public boolean ownsHotel(Long hotelId) {
        if (hotelId == null) return false;
        return getPartnerHotels().stream().anyMatch(h -> h.getId().equals(hotelId));
    }

    /** Khách sạn thuộc đối tác đang đăng nhập, ngược lại 404. */
    public Hotel requireOwnedHotel(Long hotelId) {
        if (hotelId == null) throw new ResourceNotFoundException("Không tìm thấy khách sạn.");
        return getPartnerHotels().stream()
                .filter(h -> h.getId().equals(hotelId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách sạn hoặc bạn không có quyền quản lý."));
    }

    public void assertOwnsHotel(Long hotelId) {
        requireOwnedHotel(hotelId);
    }

    /**
     * Kiểm tra theo khóa khách sạn lưu trong đơn đặt phòng ({@code booking_bookings.hotel_id} là chuỗi):
     * chấp nhận id số và slug (đơn cũ lưu slug).
     */
    public void assertOwnsHotelKey(String hotelKey) {
        if (hotelKey == null || hotelKey.isBlank()) throw new ResourceNotFoundException("Không tìm thấy dữ liệu.");
        String key = hotelKey.trim();
        boolean owned = getPartnerHotels().stream()
                .anyMatch(h -> key.equals(String.valueOf(h.getId())) || key.equalsIgnoreCase(h.getSlug()));
        if (!owned) throw new ResourceNotFoundException("Không tìm thấy dữ liệu hoặc bạn không có quyền truy cập.");
    }

    /** Dữ liệu gắn trực tiếp với hồ sơ đối tác (ticket, lệnh rút, nhân viên). */
    public void assertSameProfile(Long partnerProfileId) {
        if (partnerProfileId == null || !partnerProfileId.equals(getCurrentPartnerProfile().getId())) {
            throw new ResourceNotFoundException("Không tìm thấy dữ liệu hoặc bạn không có quyền truy cập.");
        }
    }

    /**
     * Các giá trị có thể có của {@code booking_bookings.hotel_id} cho một khách sạn:
     * id số (chuẩn) và slug (đơn tạo trước khi chuẩn hóa).
     */
    public static List<String> bookingHotelKeys(Hotel hotel) {
        List<String> keys = new ArrayList<>();
        keys.add(String.valueOf(hotel.getId()));
        if (hotel.getSlug() != null && !hotel.getSlug().isBlank()) keys.add(hotel.getSlug());
        return keys;
    }

    /** Khóa khách sạn trong đơn (id số hoặc slug cũ) → id số; không xác định được → null. */
    public Long resolveHotelId(String hotelKey) {
        Long numeric = parseNumericId(hotelKey);
        if (numeric != null) return numeric;
        if (hotelKey == null || hotelKey.isBlank()) return null;
        return hotelRepository.findBySlug(hotelKey.trim()).map(Hotel::getId).orElse(null);
    }

    /** "room-5" / "5" → 5; không đọc được → null (định dạng id hạng phòng cũ phía khách). */
    public static Long parseNumericId(String value) {
        if (value == null || value.isBlank()) return null;
        String digits = value.trim().startsWith("room-") ? value.trim().substring(5) : value.trim();
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
