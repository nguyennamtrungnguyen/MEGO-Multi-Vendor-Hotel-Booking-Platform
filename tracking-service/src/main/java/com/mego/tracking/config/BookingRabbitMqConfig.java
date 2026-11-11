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

    @Bean
    public TopicExchange megoEventsExchange() {
        return new TopicExchange(EXCHANGE_NAME, true, false);
    }

    @Bean
    public TopicExchange megoDeadLetterExchange() {
        return new TopicExchange(DLX_NAME, true, false);
    }

    @Bean
    public Queue trackingBookingDlq() {
        return QueueBuilder.durable(TRACKING_BOOKING_DLQ).build();
    }

    @Bean
    public Queue trackingBookingQueue() {
        return QueueBuilder.durable(TRACKING_BOOKING_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", "dlq.BOOKING")
                .build();
    }

    @Bean
    public Binding trackingBookingConfirmedBinding(Queue trackingBookingQueue, TopicExchange megoEventsExchange) {
        return BindingBuilder.bind(trackingBookingQueue).to(megoEventsExchange).with("BOOKING_CONFIRMED");
    }

    @Bean
    public Binding trackingBookingCancelledBinding(Queue trackingBookingQueue, TopicExchange megoEventsExchange) {
        return BindingBuilder.bind(trackingBookingQueue).to(megoEventsExchange).with("CANCEL_BOOKING");
    }

    @Bean
    public Binding trackingBookingDlqBinding(Queue trackingBookingDlq, TopicExchange megoDeadLetterExchange) {
        return BindingBuilder.bind(trackingBookingDlq).to(megoDeadLetterExchange).with("dlq.BOOKING");
    }
}

