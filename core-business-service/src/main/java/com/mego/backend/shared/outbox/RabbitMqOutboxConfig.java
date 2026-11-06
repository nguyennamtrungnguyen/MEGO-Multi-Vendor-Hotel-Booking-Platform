package com.mego.backend.shared.outbox;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Khai báo Topic Exchange {@code mego.events.exchange}, Dead-Letter Exchange {@code mego.events.dlx},
 * và các Queue kèm Dead-Letter Queue (DLQ) trên RabbitMQ.
 */
@Configuration
public class RabbitMqOutboxConfig {

    public static final String EXCHANGE_NAME = "mego.events.exchange";
    public static final String DLX_NAME = "mego.events.dlx";

    public static final String AI_HOTEL_QUEUE = "mego.ai.hotel-changed.queue";
    public static final String AI_HOTEL_DLQ = "mego.ai.hotel-changed.dlq";

    public static final String TRACKING_BOOKING_QUEUE = "mego.tracking.booking.queue";
    public static final String TRACKING_BOOKING_DLQ = "mego.tracking.booking.dlq";

    @Value("${app.outbox.exchange:mego.events.exchange}")
    private String exchangeName;

    @Bean
    public TopicExchange megoEventsExchange() {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public TopicExchange megoDeadLetterExchange() {
        return new TopicExchange(DLX_NAME, true, false);
    }

    @Bean
    public Queue aiHotelChangedDlq() {
        return QueueBuilder.durable(AI_HOTEL_DLQ).build();
    }

    @Bean
    public Queue aiHotelChangedQueue() {
        return QueueBuilder.durable(AI_HOTEL_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", "dlq.HOTEL_CHANGED")
                .build();
    }

    @Bean
    public Binding aiHotelChangedBinding(Queue aiHotelChangedQueue, TopicExchange megoEventsExchange) {
        return BindingBuilder.bind(aiHotelChangedQueue).to(megoEventsExchange).with("HOTEL_CHANGED");
    }

    @Bean
    public Binding aiHotelChangedDlqBinding(Queue aiHotelChangedDlq, TopicExchange megoDeadLetterExchange) {
        return BindingBuilder.bind(aiHotelChangedDlq).to(megoDeadLetterExchange).with("dlq.HOTEL_CHANGED");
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

