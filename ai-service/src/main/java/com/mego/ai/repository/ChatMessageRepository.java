package com.mego.ai.repository;



import com.mego.ai.client.*;
import com.mego.ai.service.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repository JPA quản lý lịch sử tin nhắn hội thoại (ChatMessageEntity) trên PostgreSQL.
 */
public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, Long> {

    /**
     * Lấy danh sách phân trang các tin nhắn mới nhất của một cuộc hội thoại (sắp xếp giảm dần theo thời gian tạo).
     */
    List<ChatMessageEntity> findByConversationIdOrderByCreatedAtDesc(String conversationId, Pageable pageable);

    /**
     * Lấy toàn bộ tin nhắn của một cuộc hội thoại theo thứ tự thời gian từ cũ đến mới.
     */
    List<ChatMessageEntity> findByConversationIdOrderByCreatedAtAsc(String conversationId);
}

