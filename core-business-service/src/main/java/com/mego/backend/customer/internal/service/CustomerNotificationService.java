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

    @Transactional(readOnly = true)
    public List<CustomerNotificationDto> getNotifications() {
        User user = getCurrentUser();
        List<CustomerNotification> list = notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        return list.stream().map(n -> CustomerNotificationDto.builder()
                .id(String.valueOf(n.getId()))
                .title(n.getTitle())
                .content(n.getContent())
                .time(n.getTimeLabel() != null ? n.getTimeLabel() : "Gần đây")
                .isRead(n.isRead())
                .type(n.getType() != null ? n.getType() : "system")
                .toUrl(n.getToUrl())
                .build()
        ).collect(Collectors.toList());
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

