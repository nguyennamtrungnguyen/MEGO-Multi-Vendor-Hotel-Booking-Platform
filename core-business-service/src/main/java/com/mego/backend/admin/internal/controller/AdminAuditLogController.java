package com.mego.backend.admin.internal.controller;

import com.mego.backend.admin.internal.dto.AuditLogDto;
import com.mego.backend.admin.internal.service.AdminAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
public class AdminAuditLogController {

    private final AdminAuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<List<AuditLogDto>> getAuditLogs(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(auditLogService.getAuditLogs(module, search));
    }
}

