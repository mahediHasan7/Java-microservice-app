package org.mahedi.payment.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    //! Publish an event to the exchange that owns the event, not the service that needs it.
    /**
     * The publisher owns the exchange and the routing key.
     * The consumer owns its queue and the binding. A binding connects a queue to an exchange using a routing key.
     * Bindings are declared in the consuming service, not the publishing service.
     * This service:
     * - Publishes events to the payment exchange
     * - Consumes events from the order exchange
     */

    // Published
    public static final String PAYMENT_EXCHANGE = "payment.exchange";
    public static final String PAYMENT_SESSION_CREATED_ROUTING_KEY = "payment.session.created";
    public static final String PAYMENT_FAILED_ROUTING_KEY = "payment.failed";
    public static final String PAYMENT_SUCCEEDED_ROUTING_KEY = "payment.succeeded";
    public static final String PAYMENT_REFUNDED_ROUTING_KEY = "payment.refunded";

    // Consumed
    public static final String ORDER_EXCHANGE = "order.exchange";
    public static final String PAYMENT_REQUESTED_ROUTING_KEY = "payment.requested";
    public static final String PAYMENT_REQUESTED_QUEUE = "payment.request.queue";


    @Bean
    public TopicExchange paymentExchange() { return new TopicExchange(PAYMENT_EXCHANGE, true, false); }

    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(ORDER_EXCHANGE, true, false);
    }

    @Bean
    public Queue paymentRequestedQueue() {
        // Messages rejected after retries go to the DLQ via the default exchange.
        return QueueBuilder.durable(PAYMENT_REQUESTED_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(PAYMENT_REQUESTED_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue paymentRequestedDlq() {
        return QueueBuilder.durable(PAYMENT_REQUESTED_QUEUE + ".dlq").build();
    }

    @Bean
    public Binding paymentRequestedBinding() {
        return BindingBuilder.bind(paymentRequestedQueue())
                .to(orderExchange())
                .with(PAYMENT_REQUESTED_ROUTING_KEY);
    }


    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(
            ConnectionFactory connectionFactory,
            MessageConverter messageConverter) {

        RabbitTemplate rabbitTemplate =
                new RabbitTemplate(connectionFactory);

        rabbitTemplate.setMessageConverter(
                messageConverter);

        rabbitTemplate.setBeforePublishPostProcessors(
                (MessagePostProcessor) message -> {
                    message.getMessageProperties()
                            .setDeliveryMode(
                                    MessageDeliveryMode.PERSISTENT);
                    // Remove Spring type headers to avoid deserialization issues in other services
                    message.getMessageProperties().getHeaders().remove("__TypeId__");
                    message.getMessageProperties().getHeaders().remove("__ContentTypeId__");
                    message.getMessageProperties().getHeaders().remove("__KeyTypeId__");
                    return message;
                });

        return rabbitTemplate;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter messageConverter) {

        SimpleRabbitListenerContainerFactory factory =
                new SimpleRabbitListenerContainerFactory();

        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);

        return factory;
    }
}