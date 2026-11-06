package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AuditLogDto;
import com.mego.backend.admin.internal.entity.AuditLog;
import com.mego.backend.admin.internal.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminAuditLogService {

    private final AuditLogRepository auditLogRepository;
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy");

    @Transactional
    public void record(String adminName, String action, String targetType, String targetId, String details, String ipAddress, String status) {
        AuditLog logEntry = AuditLog.builder()
                .logTime(LocalDateTime.now())
                .adminName(adminName != null ? adminName : "Super Admin")
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .details(details)
                .ipAddress(ipAddress != null ? ipAddress : "192.168.1.100")
                .status(status != null ? status : "success")
                .build();
        auditLogRepository.save(logEntry);
    }

    @Transactional
    public void logAction(String adminName, String action, String targetType, String targetId, String details) {
        record(adminName, action, targetType, targetId, details, "192.168.1.100", "success");
    }

    @Transactional(readOnly = true)
    public List<AuditLogDto> getAuditLogs(String module, String search) {
        List<AuditLogDto> logs = listLogs(search);
        if (module != null && !module.equalsIgnoreCase("all")) {
            return logs.stream()
                    .filter(l -> l.getTargetType() != null && l.getTargetType().equalsIgnoreCase(module))
                    .collect(Collectors.toList());
        }
        return logs;
    }

    @Transactional(readOnly = true)
    public List<AuditLogDto> listLogs(String search) {
        List<AuditLog> list = auditLogRepository.findTop50ByOrderByLogTimeDesc();
        if (list.isEmpty()) {
            initSampleLogs();
            list = auditLogRepository.findTop50ByOrderByLogTimeDesc();
        }

        return list.stream()
                .filter(l -> {
                    if (search == null || search.trim().isEmpty()) return true;
                    String kw = search.trim().toLowerCase();
                    return l.getAdminName().toLowerCase().contains(kw) ||
                            l.getAction().toLowerCase().contains(kw) ||
                            (l.getTargetId() != null && l.getTargetId().toLowerCase().contains(kw)) ||
                            (l.getDetails() != null && l.getDetails().toLowerCase().contains(kw));
                })
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private void initSampleLogs() {
        record("Vũ Hoàng Nam (Super Admin)", "Đình chỉ tài khoản vĩnh viễn", "User", "USR-9281 (Nguyễn Văn Hùng)", "Lý do: Phát hiện hành vi gian lận voucher và spam đặt phòng ảo", "118.69.182.45", "success");
        record("Trần Minh Khoa (Financial Admin)", "Phê duyệt thanh toán đối soát W4", "Financial", "SETTLE-2026-W4-0891", "Giải ngân 722.500.000 VND cho Grand Ocean Resort qua Vietcombank", "14.241.228.102", "success");
        record("Lê Thị Thanh Mai (Content Mod)", "Ẩn đánh giá vi phạm chính sách", "System", "REV-2026-10492", "Xác nhận vi phạm: Ngôn từ thù địch, xúc phạm danh dự đối tác", "113.161.72.19", "success");
        record("Nguyễn Đức Huy (Ops Manager)", "Phê duyệt hồ sơ đối tác mới", "Partner", "PRQ-2026-0891 (Grand Ocean Resort)", "Xác thực thành công 4/4 tài liệu pháp lý & Giấy phép PCCC", "42.112.98.54", "success");
        record("System Security Guard", "Cảnh báo phát hiện Brute-Force", "System", "IP: 185.220.101.5", "15 lần thử mật khẩu sai liên tiếp vào tài khoản admin@mego.vn", "185.220.101.5", "warning");
    }

    private AuditLogDto toDto(AuditLog l) {
        return AuditLogDto.builder()
                .id("log-" + l.getId())
                .timestamp(l.getLogTime() != null ? l.getLogTime().format(FORMATTER) : "")
                .adminName(l.getAdminName())
                .action(l.getAction())
                .targetType(l.getTargetType())
                .targetId(l.getTargetId())
                .details(l.getDetails())
                .ipAddress(l.getIpAddress())
                .status(l.getStatus())
                .build();
    }
}
