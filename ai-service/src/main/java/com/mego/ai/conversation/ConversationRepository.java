package com.mego.ai.conversation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<ConversationEntity, String> {

    Optional<ConversationEntity> findFirstByUserIdOrderByUpdatedAtDesc(Long userId);

    Optional<ConversationEntity> findFirstBySessionIdOrderByUpdatedAtDesc(String sessionId);

    List<ConversationEntity> findByUserIdOrderByUpdatedAtDesc(Long userId);
}

