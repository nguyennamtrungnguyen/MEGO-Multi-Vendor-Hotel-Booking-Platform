package com.mego.backend.customer.internal.service;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.customer.internal.dto.CustomerNotificationDto;
import com.mego.backend.customer.internal.entity.CustomerNotification;
import com.mego.backend.customer.internal.repository.CustomerNotificationRepository;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomerNotificationService {

    private final CustomerNotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final com.mego.backend.payment.internal.service.UnifiedNotificationService unifiedNotificationService;

    /** Người dùng đang đăng nhập; không có xác thực → 401 (không còn lấy user đầu tiên). */
    private User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            throw new AuthenticationCredentialsNotFoundException("Vui lòng đăng nhập để tiếp tục.");
        }
        if (auth.getDetails() instanceof Long userId) {
            var byId = userRepository.findById(userId);
            if (byId.isPresent()) return byId.get();
        }
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Tài khoản không tồn tại."));
    }

    private record Row(java.time.LocalDateTime at, CustomerNotificationDto dto) {
    }

    /**
     * Gộp thông báo cũ (bảng riêng của khách) và thông báo v2 (luồng thanh toán qua MeGo) để chuông hiện đủ.
     * Id của thông báo v2 có tiền tố "u-" để biết đánh dấu đã đọc ở bảng nào.
     */
    @Transactional(readOnly = true)
    public List<CustomerNotificationDto> getNotifications() {
        User user = getCurrentUser();
        java.util.List<Row> rows = new java.util.ArrayList<>();
        for (CustomerNotification n : notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId())) {
            rows.add(new Row(n.getCreatedAt(), CustomerNotificationDto.builder()
                    .id(String.valueOf(n.getId()))
                    .title(n.getTitle())
                    .content(n.getContent())
                    .time(com.mego.backend.shared.service.RelativeTime.label(n.getCreatedAt(), n.getTimeLabel()))
                    .isRead(n.isRead())
                    .type(n.getType() != null ? n.getType() : "system")
                    .toUrl(n.getToUrl())
                    .build()));
        }
        for (com.mego.backend.payment.internal.dto.NotificationDto n : unifiedNotificationService.list(
                com.mego.backend.payment.internal.domain.NotificationRole.CUSTOMER, user.getId(), false)) {
            rows.add(new Row(n.getCreatedAt(), CustomerNotificationDto.builder()
                    .id("u-" + n.getId())
                    .title(n.getTitle())
                    .content(n.getBody())
                    .time(com.mego.backend.shared.service.RelativeTime.label(n.getCreatedAt(), null))
                    .isRead(n.isRead())
                    .type("booking")
                    .toUrl("/customer/bookings")
                    .build()));
        }
        rows.sort(java.util.Comparator.comparing(Row::at, java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())));
        return rows.stream().limit(50).map(Row::dto).collect(Collectors.toList());
    }

    /** Đánh dấu đã đọc theo id hiển thị: "u-123" là thông báo v2, còn lại là thông báo cũ. */
    @Transactional
    public void markAsRead(String id) {
        try {
            if (id != null && id.startsWith("u-")) {
                User user = getCurrentUser();
                unifiedNotificationService.markRead(Long.parseLong(id.substring(2)),
                        com.mego.backend.payment.internal.domain.NotificationRole.CUSTOMER, user.getId());
                return;
            }
            markAsRead(Long.valueOf(id));
        } catch (NumberFormatException e) {
            throw new ResourceNotFoundException("Không tìm thấy thông báo.");
        }
    }

    @Transactional
    public void markAsRead(Long id) {
        User user = getCurrentUser();
        CustomerNotification n = notificationRepository.findById(id)
                .filter(x -> user.getId().equals(x.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo."));
        n.setRead(true);
        notificationRepository.save(n);
    }

    @Transactional
    public void markAllAsRead() {
        User user = getCurrentUser();
        notificationRepository.markAllAsRead(user.getId());
        unifiedNotificationService.markAllRead(com.mego.backend.payment.internal.domain.NotificationRole.CUSTOMER, user.getId());
    }

    @Transactional
    public void createNotification(Long userId, String title, String content, String type, String toUrl) {
        CustomerNotification notification = CustomerNotification.builder()
                .userId(userId)
                .title(title)
                .content(content)
                .timeLabel("Vừa xong")
                .type(type)
                .read(false)
                .toUrl(toUrl)
                .build();
        notificationRepository.save(notification);
        log.info("[CustomerNotificationService] Đã tạo thông báo mới cho user {}: {}", userId, title);
    }
}

