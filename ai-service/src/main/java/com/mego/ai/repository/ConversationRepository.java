package com.mego.ai.repository;



import com.mego.ai.client.*;
import com.mego.ai.service.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repository JPA quản lý thực thể cuộc hội thoại (ConversationEntity) trên PostgreSQL.
 */
public interface ConversationRepository extends JpaRepository<ConversationEntity, String> {

    /**
     * Tìm cuộc hội thoại theo mã ID, userId và role của người dùng đã đăng nhập.
     */
    Optional<ConversationEntity> findByIdAndUserIdAndRole(String id, Long userId, String role);

    /**
     * Tìm cuộc hội thoại của khách vãng lai (userId = null) theo mã ID và role.
     */
    Optional<ConversationEntity> findByIdAndRoleAndUserIdIsNull(String id, String role);

    /**
     * Lấy cuộc hội thoại được cập nhật gần nhất của người dùng theo userId và role.
     */
    Optional<ConversationEntity> findFirstByUserIdAndRoleOrderByUpdatedAtDesc(Long userId, String role);

    /**
     * Lấy cuộc hội thoại gần nhất của khách vãng lai theo sessionId và role.
     */
    Optional<ConversationEntity> findFirstBySessionIdAndRoleAndUserIdIsNullOrderByUpdatedAtDesc(String sessionId, String role);

    /**
     * Liệt kê toàn bộ các cuộc hội thoại của người dùng theo userId và role, sắp xếp mới nhất lên đầu.
     */
    List<ConversationEntity> findByUserIdAndRoleOrderByUpdatedAtDesc(Long userId, String role);
}

