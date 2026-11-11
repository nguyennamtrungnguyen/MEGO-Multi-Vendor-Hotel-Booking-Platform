package com.mego.ai.repository;



import com.mego.ai.client.*;
import com.mego.ai.service.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<ConversationEntity, String> {

    Optional<ConversationEntity> findFirstByUserIdOrderByUpdatedAtDesc(Long userId);

    Optional<ConversationEntity> findFirstBySessionIdOrderByUpdatedAtDesc(String sessionId);

    List<ConversationEntity> findByUserIdOrderByUpdatedAtDesc(Long userId);
}

