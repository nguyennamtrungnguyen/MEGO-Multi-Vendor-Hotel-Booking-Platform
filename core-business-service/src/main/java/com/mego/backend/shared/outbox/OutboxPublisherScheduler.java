package com.mego.backend.shared.outbox;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Job định kỳ quét bảng {@code outbox_events} (trạng thái {@code PENDING}) và đẩy lên RabbitMQ:
 * <ul>
 *   <li>Publish tới Topic Exchange {@code mego.events.exchange} với routing key là {@code eventType}.</li>
 *   <li>Khi thành công: cập nhật trạng thái {@code PUBLISHED} và {@code publishedAt}.</li>
 *   <li>Khi lỗi: tăng {@code retryCount}, tính toán thời điểm thử lại theo Exponential Backoff,
 *       và đánh dấu {@code FAILED} nếu vượt quá {@code maxRetries}.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisherScheduler {

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;

    @Value("${app.outbox.exchange:mego.events.exchange}")
    private String exchangeName;

    @Value("${app.outbox.max-retries:5}")
    private int maxRetries;

    /**
     * Quét tối đa 50 sự kiện PENDING mỗi chu kỳ để đẩy lên RabbitMQ, cập nhật sang PUBLISHED hoặc hẹn giờ thử lại khi gặp lỗi.
     */
    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:5000}")
    @Transactional
    public int publishPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository.findReadyToPublish(
                OutboxStatus.PENDING,
                LocalDateTime.now(),
                PageRequest.of(0, 50)
        );
        if (pending.isEmpty()) {
            return 0;
        }

        int publishedCount = 0;
        for (OutboxEvent event : pending) {
            try {
                Message message = MessageBuilder
                        .withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setMessageId(event.getEventId())
                        .setHeader("X-Event-Id", event.getEventId())
                        .setHeader("X-Event-Type", event.getEventType())
                        .build();

                rabbitTemplate.send(exchangeName, event.getEventType(), message);

                event.setStatus(OutboxStatus.PUBLISHED);
                event.setPublishedAt(LocalDateTime.now());
                event.setLastError(null);
                outboxEventRepository.save(event);
                publishedCount++;

            } catch (Exception ex) {
                int nextRetry = event.getRetryCount() + 1;
                event.setRetryCount(nextRetry);
                String errMsg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
                event.setLastError(errMsg.length() > 490 ? errMsg.substring(0, 490) : errMsg);

                if (nextRetry >= maxRetries) {
                    event.setStatus(OutboxStatus.FAILED);
                    log.error("[OutboxPublisherScheduler] Sự kiện {} ({}) chuyển sang FAILED sau {} lần thử: {}",
                            event.getEventId(), event.getEventType(), nextRetry, errMsg);
                } else {
                    long backoffSeconds = (long) Math.pow(2, nextRetry) * 5L;
                    event.setNextRetryAt(LocalDateTime.now().plusSeconds(backoffSeconds));
                    log.warn("[OutboxPublisherScheduler] Lỗi publish sự kiện {} (lần {}/{}), thử lại sau {}s: {}",
                            event.getEventId(), nextRetry, maxRetries, backoffSeconds, errMsg);
                }
                outboxEventRepository.save(event);
            }
        }

        return publishedCount;
    }
}

