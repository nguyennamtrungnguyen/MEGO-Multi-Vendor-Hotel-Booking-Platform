package com.mego.ai.repository;



import com.mego.ai.client.*;
import com.mego.ai.service.*;
import com.mego.ai.entity.*;
import com.mego.ai.dto.*;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository JPA lưu vết các mã sự kiện RabbitMQ đã xử lý để đảm bảo tính bất biến (Idempotency).
 */
public interface ProcessedEventRepository extends JpaRepository<ProcessedEventEntity, String> {
}

