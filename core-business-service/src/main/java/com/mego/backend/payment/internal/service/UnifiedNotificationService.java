package com.mego.backend.payment.internal.service;

import com.mego.backend.auth.internal.domain.RoleName;
import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.dto.NotificationDto;
import com.mego.backend.payment.internal.entity.Notification;
import com.mego.backend.payment.internal.repository.UnifiedNotificationRepository;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class UnifiedNotificationService {

    private final UnifiedNotificationRepository notificationRepository;
    private final HotelRepository hotelRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final UserRepository userRepository;

    @Transactional
    public NotificationDto notify(NotificationRole role, Long targetId, String type, String title, String body, Long bookingId) {
        if (role == null || targetId == null) {
            return null;
        }
        Notification saved = notificationRepository.save(Notification.builder()
                .role(role)
                .targetId(targetId)
                .type(type)
                .title(title)
                .body(body)
                .bookingId(bookingId)
                .read(false)
                .build());
        return toDto(saved);
    }

    @Transactional
    public void notifyPartnerByHotelId(Long hotelId, String type, String title, String body, Long bookingId) {
        if (hotelId == null) return;
        Hotel hotel = hotelRepository.findById(hotelId).orElse(null);
        if (hotel == null) return;
        PartnerProfile profile = partnerProfileRepository.findById(hotel.getPartnerProfileId()).orElse(null);
        if (profile == null) return;
        notify(NotificationRole.PARTNER, profile.getUserId(), type, title, body, bookingId);
    }

    @Transactional
    public void notifyAllAdmins(String type, String title, String body, Long bookingId) {
        List<User> admins = userRepository.findByRole(RoleName.ADMIN);
        for (User admin : admins) {
            notify(NotificationRole.ADMIN, admin.getId(), type, title, body, bookingId);
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> list(NotificationRole role, Long targetId, boolean unreadOnly) {
        List<Notification> list = unreadOnly
                ? notificationRepository.findByRoleAndTargetIdAndReadFalseOrderByCreatedAtDesc(role, targetId)
                : notificationRepository.findByRoleAndTargetIdOrderByCreatedAtDesc(role, targetId);
        return list.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public long unreadCount(NotificationRole role, Long targetId) {
        return notificationRepository.countByRoleAndTargetIdAndReadFalse(role, targetId);
    }

    @Transactional
    public NotificationDto markRead(Long id, NotificationRole role, Long targetId) {
        Notification n = notificationRepository.findById(id)
                .filter(item -> item.getRole() == role && item.getTargetId().equals(targetId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo."));
        if (!n.isRead()) {
            n.setRead(true);
            n = notificationRepository.save(n);
        }
        return toDto(n);
    }

    @Transactional
    public int markAllRead(NotificationRole role, Long targetId) {
        return notificationRepository.markAllRead(role, targetId);
    }

    private NotificationDto toDto(Notification n) {
        return NotificationDto.builder()
                .id(n.getId())
                .role(n.getRole().name())
                .targetId(n.getTargetId())
                .type(n.getType())
                .title(n.getTitle())
                .body(n.getBody())
                .bookingId(n.getBookingId())
                .read(n.isRead())
                .createdAt(n.getCreatedAt())
                .build();
    }
}
