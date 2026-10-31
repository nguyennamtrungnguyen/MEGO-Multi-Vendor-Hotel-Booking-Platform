package com.mego.backend.admin.internal.repository;

import com.mego.backend.admin.internal.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findAllByOrderByLogTimeDesc();
    List<AuditLog> findTop50ByOrderByLogTimeDesc();
}

