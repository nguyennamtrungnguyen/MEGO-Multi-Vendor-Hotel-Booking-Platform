package com.mego.ai.config;


import com.mego.ai.service.*;
import com.mego.ai.repository.*;
import org.springframework.amqp.core.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình RabbitMQ cho `ai-service`:
 * - CHỈ lắng nghe sự kiện `HOTEL_CHANGED` trên topic exchange `mego.events.exchange`.
 * - KHÔNG lắng nghe `BOOKING_CONFIRMED` hay `CANCEL_BOOKING` (vì tồn kho & giá theo ngày được lấy realtime qua REST).
 * - Có Dead-Letter Exchange (`mego.ai.dlx`) và Dead-Letter Queue (`mego.ai.dlq`).
 */
@Configuration
public class AiRabbitMqConfig {

    public static final String ROUTING_KEY_HOTEL_CHANGED = "HOTEL_CHANGED";

    @Value("${ai.rabbitmq.exchange:mego.events.exchange}")
    private String eventsExchangeName;

    @Value("${ai.rabbitmq.hotel-changed-queue:mego.ai.hotel-changed.queue}")
    private String hotelChangedQueueName;

    @Value("${ai.rabbitmq.dlx:mego.ai.dlx}")
    private String dlxName;

    @Value("${ai.rabbitmq.dlq:mego.ai.dlq}")
    private String dlqName;

    /**
     * Khởi tạo Topic Exchange chính nhận các sự kiện nghiệp vụ từ hệ thống.
     */
    @Bean
    public TopicExchange aiEventsExchange() {
        return ExchangeBuilder.topicExchange(eventsExchangeName).durable(true).build();
    }

    /**
     * Khởi tạo Dead-Letter Exchange (DLX) để chuyển tiếp các bản tin lỗi không xử lý được.
     */
    @Bean
    public DirectExchange aiDeadLetterExchange() {
        return ExchangeBuilder.directExchange(dlxName).durable(true).build();
    }

    /**
     * Khởi tạo hàng đợi Dead-Letter Queue (DLQ) lưu trữ các sự kiện xử lý thất bại.
     */
    @Bean
    public Queue aiDeadLetterQueue() {
        return QueueBuilder.durable(dlqName).build();
    }

    /**
     * Liên kết (Binding) hàng đợi DLQ với Dead-Letter Exchange theo routing key tương ứng.
     */
    @Bean
    public Binding aiDeadLetterBinding() {
        return BindingBuilder.bind(aiDeadLetterQueue())
                .to(aiDeadLetterExchange())
                .with(dlqName);
    }

    /**
     * Khởi tạo hàng đợi lắng nghe sự kiện thay đổi thông tin khách sạn kèm cấu hình đẩy lỗi sang DLX.
     */
    @Bean
    public Queue aiHotelChangedQueue() {
        return QueueBuilder.durable(hotelChangedQueueName)
                .withArgument("x-dead-letter-exchange", dlxName)
                .withArgument("x-dead-letter-routing-key", dlqName)
                .build();
    }

    /**
     * Liên kết hàng đợi cập nhật khách sạn với Topic Exchange theo routing key HOTEL_CHANGED.
     */
    @Bean
    public Binding bindHotelChangedOnly() {
        return BindingBuilder.bind(aiHotelChangedQueue())
                .to(aiEventsExchange())
                .with(ROUTING_KEY_HOTEL_CHANGED);
    }
}

