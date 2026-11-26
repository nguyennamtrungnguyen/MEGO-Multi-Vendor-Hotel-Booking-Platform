package com.mego.ai.repository;



import com.mego.ai.client.*;
import com.mego.ai.service.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<ConversationEntity, String> {

    Optional<ConversationEntity> findByIdAndUserIdAndRole(String id, Long userId, String role);

    Optional<ConversationEntity> findByIdAndRoleAndUserIdIsNull(String id, String role);

    Optional<ConversationEntity> findFirstByUserIdAndRoleOrderByUpdatedAtDesc(Long userId, String role);

    Optional<ConversationEntity> findFirstBySessionIdAndRoleAndUserIdIsNullOrderByUpdatedAtDesc(String sessionId, String role);

    List<ConversationEntity> findByUserIdAndRoleOrderByUpdatedAtDesc(Long userId, String role);
}

