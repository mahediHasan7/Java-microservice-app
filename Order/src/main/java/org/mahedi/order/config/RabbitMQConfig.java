package org.mahedi.order.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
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
     * - Publishes events to the order exchange
     * - Consumes events from the payment exchange and product exchange
    */

    // Published
    public static final String ORDER_EXCHANGE = "order.exchange";
    public static final String ORDER_CREATED_ROUTING_KEY = "order.created";
    public static final String PAYMENT_REQUESTED_ROUTING_KEY = "payment.requested";
    public static final String STOCK_ADJUSTMENT_ROUTING_KEY = "stock.adjustment";
    public static final String ORDER_CONFIRMED_NOTIFICATION_ROUTING_KEY = "notification.order.confirmed";
    public static final String ORDER_CANCELLED_NOTIFICATION_ROUTING_KEY = "notification.order.cancelled";

    // Consumed
    public static final String PRODUCT_EXCHANGE = "product.exchange";
    public static final String STOCK_RESULT_QUEUE = "stock.result.queue";
    public static final String STOCK_RESULT_ROUTING_KEY = "stock.result";

    public static final String PAYMENT_EXCHANGE = "payment.exchange";
    public static final String PAYMENT_EVENTS_QUEUE = "payment.events.queue";
    public static final String PAYMENT_SESSION_CREATED_ROUTING_KEY = "payment.session.created";
    public static final String PAYMENT_FAILED_ROUTING_KEY = "payment.failed";
    public static final String PAYMENT_SUCCEEDED_ROUTING_KEY = "payment.succeeded";
    public static final String PAYMENT_REFUNDED_ROUTING_KEY = "payment.refunded";


    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(ORDER_EXCHANGE);
    }

    @Bean
    public TopicExchange productExchange() { return new TopicExchange(PRODUCT_EXCHANGE); }

    @Bean
    public TopicExchange paymentExchange() { return new TopicExchange(PAYMENT_EXCHANGE); }

    @Bean
    public Queue stockResultQueue() {
        return new Queue(STOCK_RESULT_QUEUE, true);
    }

    @Bean
    public Binding stockResultBinding() {
        return BindingBuilder
                .bind(stockResultQueue())
                .to(productExchange())
                .with(STOCK_RESULT_ROUTING_KEY);}

    @Bean
    public Queue paymentEventsQueue() {
        return QueueBuilder.durable(PAYMENT_EVENTS_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(PAYMENT_EVENTS_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue paymentEventsDlq() {
        return QueueBuilder.durable(PAYMENT_EVENTS_QUEUE + ".dlq").build();
    }

    @Bean
    public Declarables paymentEventsBindings() {
        return new Declarables(
                BindingBuilder.bind(paymentEventsQueue()).to(paymentExchange()).with(PAYMENT_SESSION_CREATED_ROUTING_KEY),
                BindingBuilder.bind(paymentEventsQueue()).to(paymentExchange()).with(PAYMENT_FAILED_ROUTING_KEY),
                BindingBuilder.bind(paymentEventsQueue()).to(paymentExchange()).with(PAYMENT_SUCCEEDED_ROUTING_KEY),
                BindingBuilder.bind(paymentEventsQueue()).to(paymentExchange()).with(PAYMENT_REFUNDED_ROUTING_KEY)
        );
    }

    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate( ConnectionFactory connectionFactory, MessageConverter messageConverter) {

        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);

        rabbitTemplate.setMessageConverter(messageConverter);

        rabbitTemplate.setBeforePublishPostProcessors(
                (MessagePostProcessor) message -> {
                    message.getMessageProperties()
                            .setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    // Remove Spring type headers to avoid deserialization issues in other services
                    message.getMessageProperties().getHeaders().remove("__TypeId__");
                    message.getMessageProperties().getHeaders().remove("__ContentTypeId__");
                    message.getMessageProperties().getHeaders().remove("__KeyTypeId__");
                    return message;
                });

        return rabbitTemplate;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory( ConnectionFactory connectionFactory, MessageConverter messageConverter) {

        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();

        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);

        return factory;
    }
}