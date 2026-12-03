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
 * Quản lý lịch sử hội thoại 2 tầng tách biệt theo role:
 * - PostgreSQL (`chat_messages`): Lưu trữ lâu dài toàn bộ lịch sử hội thoại.
 * - Redis (`chat:{role}:{userId}:{conversationId}`): Lưu N tin nhắn gần nhất để truy xuất nhanh làm context RAG.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RedisConversationMemoryService {

    private final ChatMessageRepository chatMessageRepository;
    private final ConversationService conversationService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${ai.memory.max-recent-messages:10}")
    private int maxRecentMessages;

    @Value("${ai.memory.recent-messages-ttl-hours:24}")
    private long recentMessagesTtlHours;

    /**
     * Sinh Redis key theo chuẩn {@code chat:{role}:{userId}:{conversationId}}.
     */
    public String buildRedisKey(String conversationRole, Long userId, String conversationId) {
        String normalizedRole = ConversationService.normalizeRole(conversationRole);
        String userSegment = (userId != null) ? String.valueOf(userId) : "guest";
        return String.format("chat:%s:%s:%s", normalizedRole, userSegment, conversationId.trim());
    }

    /**
     * Lưu tin nhắn mới lâu dài vào PostgreSQL đồng thời đẩy vào danh sách N tin nhắn gần nhất trên Redis.
     */
    @Transactional
    public void appendMessage(String conversationRole, Long userId, String conversationId, String senderRole, String content) {
        if (conversationId == null || conversationId.isBlank() || content == null || content.isBlank()) {
            return;
        }

        // 1. Lưu lâu dài vào PostgreSQL
        ChatMessageEntity saved = chatMessageRepository.save(ChatMessageEntity.builder()
                .conversationId(conversationId.trim())
                .role(senderRole)
                .content(content)
                .createdAt(Instant.now())
                .build());

        // 2. Cập nhật danh sách N tin nhắn gần nhất trong Redis với key chat:{role}:{userId}:{conversationId}
        String redisKey = buildRedisKey(conversationRole, userId, conversationId);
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
            log.debug("[RedisConversationMemory] Không thể ghi cache Redis cho key={} ({}), đã lưu an toàn vào PostgreSQL.",
                    redisKey, ex.getMessage());
        }
    }

    /**
     * Đọc N tin nhắn gần nhất của hội thoại (ưu tiên đọc nhanh từ Redis, nếu trống thì nạp lại từ PostgreSQL).
     */
    @Transactional(readOnly = true)
    public List<ChatHistoryItemDto> getRecentMessages(String conversationRole, Long userId, String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return List.of();
        }

        // Kiểm tra quyền sở hữu hội thoại theo cả userId và role trước khi đọc
        if (conversationService.findConversationByIdForUserAndRole(conversationId, userId, conversationRole).isEmpty()) {
            return List.of();
        }

        int limit = Math.max(2, maxRecentMessages);
        String redisKey = buildRedisKey(conversationRole, userId, conversationId);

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
            log.debug("[RedisConversationMemory] Fallback sang PostgreSQL cho key={}: {}",
                    redisKey, ex.getMessage());
        }

        // 2. Fallback: đọc N tin nhắn mới nhất từ PostgreSQL và nạp lại vào Redis
        List<ChatMessageEntity> dbMessages = new ArrayList<>(
                chatMessageRepository.findByConversationIdOrderByCreatedAtDesc(
                        conversationId.trim(), PageRequest.of(0, limit))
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

