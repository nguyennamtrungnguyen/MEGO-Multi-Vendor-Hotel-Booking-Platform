package com.mego.tracking.config;


import com.mego.tracking.dto.*;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình RabbitMQ Exchange, Queue và Dead-Letter Queue (DLQ) cho {@code tracking-service}
 * lắng nghe sự kiện {@code BOOKING_CONFIRMED} và {@code CANCEL_BOOKING}.
 */
@Configuration
public class BookingRabbitMqConfig {

    public static final String EXCHANGE_NAME = "mego.events.exchange";
    public static final String DLX_NAME = "mego.events.dlx";
    public static final String TRACKING_BOOKING_QUEUE = "mego.tracking.booking.queue";
    public static final String TRACKING_BOOKING_DLQ = "mego.tracking.booking.dlq";

    /**
     * Khởi tạo Topic Exchange chính nhận các sự kiện nghiệp vụ phát ra từ core-business-service.
     */
    @Bean
    public TopicExchange megoEventsExchange() {
        return new TopicExchange(EXCHANGE_NAME, true, false);
    }

    /**
     * Khởi tạo Dead-Letter Exchange (DLX) tiếp nhận các bản tin sự kiện đặt phòng bị lỗi xử lý.
     */
    @Bean
    public TopicExchange megoDeadLetterExchange() {
        return new TopicExchange(DLX_NAME, true, false);
    }

    /**
     * Khởi tạo hàng đợi Dead-Letter Queue (DLQ) lưu trữ các sự kiện đặt phòng không thể xử lý.
     */
    @Bean
    public Queue trackingBookingDlq() {
        return QueueBuilder.durable(TRACKING_BOOKING_DLQ).build();
    }

    /**
     * Khởi tạo hàng đợi chính lắng nghe sự kiện đặt phòng kèm cấu hình chuyển tiếp lỗi sang DLX.
     */
    @Bean
    public Queue trackingBookingQueue() {
        return QueueBuilder.durable(TRACKING_BOOKING_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", "dlq.BOOKING")
                .build();
    }

    /**
     * Liên kết hàng đợi tracking với Exchange theo routing key BOOKING_CONFIRMED (đặt phòng thành công).
     */
    @Bean
    public Binding trackingBookingConfirmedBinding(Queue trackingBookingQueue, TopicExchange megoEventsExchange) {
        return BindingBuilder.bind(trackingBookingQueue).to(megoEventsExchange).with("BOOKING_CONFIRMED");
    }

    /**
     * Liên kết hàng đợi tracking với Exchange theo routing key CANCEL_BOOKING (hủy đơn đặt phòng).
     */
    @Bean
    public Binding trackingBookingCancelledBinding(Queue trackingBookingQueue, TopicExchange megoEventsExchange) {
        return BindingBuilder.bind(trackingBookingQueue).to(megoEventsExchange).with("CANCEL_BOOKING");
    }

    /**
     * Liên kết hàng đợi lỗi DLQ với Dead-Letter Exchange theo routing key dlq.BOOKING.
     */
    @Bean
    public Binding trackingBookingDlqBinding(Queue trackingBookingDlq, TopicExchange megoDeadLetterExchange) {
        return BindingBuilder.bind(trackingBookingDlq).to(megoDeadLetterExchange).with("dlq.BOOKING");
    }
}

