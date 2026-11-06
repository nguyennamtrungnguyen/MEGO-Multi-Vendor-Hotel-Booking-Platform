package com.mego.backend.customer.internal.service;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.customer.internal.dto.CustomerNotificationDto;
import com.mego.backend.customer.internal.entity.CustomerNotification;
import com.mego.backend.customer.internal.repository.CustomerNotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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

    private User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return userRepository.findAll().stream().findFirst()
                    .orElseThrow(() -> new IllegalStateException("Không có người dùng trong hệ thống."));
        }
        if (auth.getDetails() instanceof Long userId) {
            var byId = userRepository.findById(userId);
            if (byId.isPresent()) return byId.get();
        }
        String email = auth.getName();
        return userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.findAll().stream().findFirst()
                        .orElseThrow(() -> new IllegalStateException("Không tìm thấy thông tin tài khoản.")));
    }

    @Transactional(readOnly = true)
    public List<CustomerNotificationDto> getNotifications() {
        User user = getCurrentUser();
        List<CustomerNotification> list = notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        if (list.isEmpty()) {
            return List.of(
                    CustomerNotificationDto.builder()
                            .id("notif-1")
                            .title("Chào mừng bạn đến với MeGo! 🎉")
                            .content("Đăng ký thành viên để nhận voucher giảm 15% cho lần đặt phòng đầu tiên.")
                            .time("5 phút trước")
                            .isRead(false)
                            .type("promo")
                            .toUrl("/offers")
                            .build(),
                    CustomerNotificationDto.builder()
                            .id("notif-2")
                            .title("Ưu đãi mùa hè rực rỡ")
                            .content("Giảm tới 30% cho các khu nghỉ dưỡng ven biển Nha Trang & Đà Nẵng.")
                            .time("1 ngày trước")
                            .isRead(true)
                            .type("promo")
                            .toUrl("/hotels")
                            .build()
            );
        }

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
        notificationRepository.findById(id).ifPresent(n -> {
            n.setRead(true);
            notificationRepository.save(n);
        });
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

