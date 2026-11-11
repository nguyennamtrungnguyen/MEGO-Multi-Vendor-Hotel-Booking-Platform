package com.mego.ai.service;



import com.mego.ai.consumer.*;
import com.mego.ai.repository.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import com.mego.ai.client.*;
import com.mego.ai.config.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConversationService {

    private final ConversationRepository conversationRepository;

    @Transactional
    public ConversationEntity resolveOrCreateConversation(
            String conversationId,
            Long userId,
            String sessionId,
            String role,
            String language,
            String firstMessage
    ) {
        if (conversationId != null && !conversationId.isBlank()) {
            Optional<ConversationEntity> existing = conversationRepository.findById(conversationId.trim());
            if (existing.isPresent()) {
                ConversationEntity conv = existing.get();
                conv.setUpdatedAt(Instant.now());
                if (userId != null && conv.getUserId() == null) {
                    conv.setUserId(userId);
                }
                return conversationRepository.save(conv);
            }
        }

        if (userId != null) {
            Optional<ConversationEntity> byUser = conversationRepository.findFirstByUserIdOrderByUpdatedAtDesc(userId);
            if (byUser.isPresent()) {
                ConversationEntity conv = byUser.get();
                conv.setUpdatedAt(Instant.now());
                return conversationRepository.save(conv);
            }
        } else if (sessionId != null && !sessionId.isBlank()) {
            Optional<ConversationEntity> bySession = conversationRepository.findFirstBySessionIdOrderByUpdatedAtDesc(sessionId.trim());
            if (bySession.isPresent()) {
                ConversationEntity conv = bySession.get();
                conv.setUpdatedAt(Instant.now());
                return conversationRepository.save(conv);
            }
        }

        String id = (conversationId != null && !conversationId.isBlank())
                ? conversationId.trim()
                : UUID.randomUUID().toString();
        String title = (firstMessage != null && firstMessage.length() > 80)
                ? firstMessage.substring(0, 80) + "..."
                : (firstMessage != null ? firstMessage : "Hội thoại MeGo AI");

        ConversationEntity created = ConversationEntity.builder()
                .id(id)
                .userId(userId)
                .sessionId(sessionId)
                .title(title)
                .role(role != null ? role : "GUEST")
                .language(language != null ? language : "vi")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        return conversationRepository.save(created);
    }
}

