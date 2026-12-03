package com.mego.ai.service;

import com.mego.ai.entity.ConversationEntity;
import com.mego.ai.repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Dịch vụ quản lý cuộc hội thoại AI trên PostgreSQL, đảm bảo cô lập quyền truy cập chặt chẽ theo userId và role.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ConversationService {

    public static final String ROLE_CUSTOMER = "CUSTOMER";
    public static final String ROLE_PARTNER = "PARTNER";
    public static final String ROLE_ADMIN = "ADMIN";

    private final ConversationRepository conversationRepository;

    /**
     * Chuẩn hóa role nhận từ header {@code X-User-Role}.
     * Mọi giá trị null/rỗng/GUEST hoặc khác PARTNER/ADMIN đều mặc định về {@code CUSTOMER}.
     */
    public static String normalizeRole(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            return ROLE_CUSTOMER;
        }
        String cleaned = rawRole.trim().toUpperCase(Locale.ROOT);
        if (cleaned.startsWith("ROLE_")) {
            cleaned = cleaned.substring(5);
        }
        if ("PARTNER".equals(cleaned) || "PARTNER_STAFF".equals(cleaned)) {
            return ROLE_PARTNER;
        }
        if ("ADMIN".equals(cleaned)) {
            return ROLE_ADMIN;
        }
        return ROLE_CUSTOMER;
    }

    /**
     * Hàm nạp chồng tìm hoặc tạo mới hội thoại khi không truyền ownerPartnerId.
     */
    @Transactional
    public ConversationEntity resolveOrCreateConversation(
            String conversationId,
            Long userId,
            String sessionId,
            String headerRole,
            String language,
            String firstMessage
    ) {
        return resolveOrCreateConversation(conversationId, userId, null, sessionId, headerRole, language, firstMessage);
    }

    /**
     * Tìm cuộc hội thoại hiện có (kiểm tra khớp userId và role chống truy cập chéo) hoặc khởi tạo cuộc hội thoại mới.
     */
    @Transactional
    public ConversationEntity resolveOrCreateConversation(
            String conversationId,
            Long userId,
            Long ownerPartnerId,
            String sessionId,
            String headerRole,
            String language,
            String firstMessage
    ) {
        String normalizedRole = normalizeRole(headerRole);
        Long effectivePartnerId = ROLE_PARTNER.equals(normalizedRole) ? ownerPartnerId : null;
        boolean requestedIdBelongsToOther = false;

        // 1. Nếu client gửi conversationId -> BẮT BUỘC kiểm tra khớp cả userId và role
        if (conversationId != null && !conversationId.isBlank()) {
            String trimmedId = conversationId.trim();
            Optional<ConversationEntity> existingById = conversationRepository.findById(trimmedId);
            if (existingById.isPresent()) {
                ConversationEntity conv = existingById.get();
                boolean sameRole = normalizedRole.equalsIgnoreCase(conv.getRole());
                boolean sameUser = (userId != null)
                        ? (userId.equals(conv.getUserId()) || (conv.getUserId() == null && ROLE_CUSTOMER.equals(normalizedRole)))
                        : (conv.getUserId() == null);

                if (sameRole && sameUser) {
                    conv.setUpdatedAt(Instant.now());
                    if (userId != null && conv.getUserId() == null) {
                        conv.setUserId(userId);
                    }
                    if (effectivePartnerId != null && conv.getOwnerPartnerId() == null) {
                        conv.setOwnerPartnerId(effectivePartnerId);
                    }
                    return conversationRepository.save(conv);
                } else {
                    // Conversation tồn tại nhưng thuộc về role khác hoặc user khác -> tuyệt đối không cho đọc/ghi đè
                    log.warn("[ConversationService] Từ chối truy cập chéo conversationId={} (ownerUserId={}, ownerRole={}) từ userId={}, role={}",
                            trimmedId, conv.getUserId(), conv.getRole(), userId, normalizedRole);
                    requestedIdBelongsToOther = true;
                }
            }
        }

        // 2. Tìm hội thoại gần nhất lọc theo CẢ userId và role (hoặc sessionId và role cho khách vãng lai)
        if (!requestedIdBelongsToOther && (conversationId == null || conversationId.isBlank())) {
            if (userId != null) {
                Optional<ConversationEntity> byUserAndRole =
                        conversationRepository.findFirstByUserIdAndRoleOrderByUpdatedAtDesc(userId, normalizedRole);
                if (byUserAndRole.isPresent()) {
                    ConversationEntity conv = byUserAndRole.get();
                    conv.setUpdatedAt(Instant.now());
                    if (effectivePartnerId != null && conv.getOwnerPartnerId() == null) {
                        conv.setOwnerPartnerId(effectivePartnerId);
                    }
                    return conversationRepository.save(conv);
                }
            } else if (sessionId != null && !sessionId.isBlank()) {
                Optional<ConversationEntity> bySessionAndRole =
                        conversationRepository.findFirstBySessionIdAndRoleAndUserIdIsNullOrderByUpdatedAtDesc(
                                sessionId.trim(), normalizedRole);
                if (bySessionAndRole.isPresent()) {
                    ConversationEntity conv = bySessionAndRole.get();
                    conv.setUpdatedAt(Instant.now());
                    return conversationRepository.save(conv);
                }
            }
        }

        // 3. Tạo mới hội thoại (nếu requestedIdBelongsToOther = true thì phải sinh UUID mới để không đè PK)
        String id = (!requestedIdBelongsToOther && conversationId != null && !conversationId.isBlank())
                ? conversationId.trim()
                : UUID.randomUUID().toString();
        String title = (firstMessage != null && firstMessage.length() > 80)
                ? firstMessage.substring(0, 80) + "..."
                : (firstMessage != null ? firstMessage : "Hội thoại MeGo AI");

        ConversationEntity created = ConversationEntity.builder()
                .id(id)
                .userId(userId)
                .ownerPartnerId(effectivePartnerId)
                .sessionId(sessionId)
                .title(title)
                .role(normalizedRole)
                .language(language != null ? language : "vi")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        return conversationRepository.save(created);
    }

    /**
     * Đọc 1 hội thoại theo {@code conversationId}, bắt buộc lọc theo cả {@code userId} và {@code role}.
     */
    @Transactional(readOnly = true)
    public Optional<ConversationEntity> findConversationByIdForUserAndRole(String conversationId, Long userId, String headerRole) {
        if (conversationId == null || conversationId.isBlank()) {
            return Optional.empty();
        }
        String normalizedRole = normalizeRole(headerRole);
        if (userId != null) {
            return conversationRepository.findByIdAndUserIdAndRole(conversationId.trim(), userId, normalizedRole);
        }
        return conversationRepository.findByIdAndRoleAndUserIdIsNull(conversationId.trim(), normalizedRole);
    }

    /**
     * Lấy danh sách hội thoại của user theo đúng {@code userId} và {@code role}.
     */
    @Transactional(readOnly = true)
    public List<ConversationEntity> listConversationsByUserAndRole(Long userId, String headerRole) {
        if (userId == null) {
            return List.of();
        }
        String normalizedRole = normalizeRole(headerRole);
        return conversationRepository.findByUserIdAndRoleOrderByUpdatedAtDesc(userId, normalizedRole);
    }
}

