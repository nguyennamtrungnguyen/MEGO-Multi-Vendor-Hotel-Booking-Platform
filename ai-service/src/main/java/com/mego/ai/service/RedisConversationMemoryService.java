package com.mego.ai.service;



import com.mego.ai.consumer.*;
import com.mego.ai.repository.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import com.mego.ai.client.*;
import com.mego.ai.config.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Quản lý lịch sử hội thoại 2 tầng:
 * - PostgreSQL (`chat_messages`): Lưu trữ lâu dài toàn bộ lịch sử hội thoại.
 * - Redis (`ai:conv:recent:{conversationId}`): Lưu N tin nhắn gần nhất để truy xuất nhanh làm context RAG.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RedisConversationMemoryService {

    private static final String REDIS_KEY_PREFIX = "ai:conv:recent:";

    private final ChatMessageRepository chatMessageRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${ai.memory.max-recent-messages:10}")
    private int maxRecentMessages;

    @Value("${ai.memory.recent-messages-ttl-hours:24}")
    private long recentMessagesTtlHours;

    @Transactional
    public void appendMessage(String conversationId, String role, String content) {
        if (conversationId == null || conversationId.isBlank() || content == null || content.isBlank()) {
            return;
        }

        // 1. Lưu lâu dài vào PostgreSQL
        ChatMessageEntity saved = chatMessageRepository.save(ChatMessageEntity.builder()
                .conversationId(conversationId)
                .role(role)
                .content(content)
                .createdAt(Instant.now())
                .build());

        // 2. Cập nhật danh sách N tin nhắn gần nhất trong Redis
        String redisKey = REDIS_KEY_PREFIX + conversationId;
        try {
            ChatHistoryItemDto item = ChatHistoryItemDto.builder()
                    .role(saved.getRole())
                    .content(saved.getContent())
                    .build();
            String json = objectMapper.writeValueAsString(item);
            redisTemplate.opsForList().rightPush(redisKey, json);
            int limit = Math.max(2, maxRecentMessages);
            redisTemplate.opsForList().trim(redisKey, -limit, -1);
            redisTemplate.expire(redisKey, Duration.ofHours(Math.max(1, recentMessagesTtlHours)));
        } catch (Exception ex) {
            log.debug("[RedisConversationMemory] Không thể ghi cache Redis cho conversationId={} ({}), đã lưu an toàn vào PostgreSQL.",
                    conversationId, ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<ChatHistoryItemDto> getRecentMessages(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return List.of();
        }

        int limit = Math.max(2, maxRecentMessages);
        String redisKey = REDIS_KEY_PREFIX + conversationId;

        // 1. Đọc từ Redis trước
        try {
            List<String> rawItems = redisTemplate.opsForList().range(redisKey, -limit, -1);
            if (rawItems != null && !rawItems.isEmpty()) {
                List<ChatHistoryItemDto> cached = new ArrayList<>(rawItems.size());
                for (String raw : rawItems) {
                    cached.add(objectMapper.readValue(raw, ChatHistoryItemDto.class));
                }
                return cached;
            }
        } catch (Exception ex) {
            log.debug("[RedisConversationMemory] Fallback sang PostgreSQL cho conversationId={}: {}",
                    conversationId, ex.getMessage());
        }

        // 2. Fallback: đọc N tin nhắn mới nhất từ PostgreSQL và nạp lại vào Redis
        List<ChatMessageEntity> dbMessages = new ArrayList<>(
                chatMessageRepository.findByConversationIdOrderByCreatedAtDesc(
                        conversationId, PageRequest.of(0, limit))
        );
        Collections.reverse(dbMessages);

        List<ChatHistoryItemDto> result = dbMessages.stream()
                .map(m -> ChatHistoryItemDto.builder()
                        .role(m.getRole())
                        .content(m.getContent())
                        .build())
                .toList();

        if (!result.isEmpty()) {
            try {
                redisTemplate.delete(redisKey);
                for (ChatHistoryItemDto dto : result) {
                    redisTemplate.opsForList().rightPush(redisKey, objectMapper.writeValueAsString(dto));
                }
                redisTemplate.expire(redisKey, Duration.ofHours(Math.max(1, recentMessagesTtlHours)));
            } catch (Exception ignored) {
            }
        }
        return result;
    }
}

