package org.mahedi.product.config;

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
     * - Publishes events to the product exchange
     * - Consumes events from the order exchange
    */

    // Published
    public static final String PRODUCT_EXCHANGE = "product.exchange";
    public static final String STOCK_RESULT_ROUTING_KEY = "stock.result";


    // Consumed
    public static final String ORDER_EXCHANGE = "order.exchange";
    public static final String STOCK_ADJUSTMENT_QUEUE = "stock.adjustment.queue";
    public static final String ORDER_CREATED_ROUTING_KEY = "order.created";
    public static final String ORDER_CREATED_QUEUE = "order.created.queue";
    public static final String STOCK_ADJUSTMENT_ROUTING_KEY = "stock.adjustment";


    // Product publishes on this exchange
    @Bean
    public TopicExchange productExchange() { return new TopicExchange(PRODUCT_EXCHANGE); }

    // Product consumes from this exchange
    @Bean
    public TopicExchange orderExchange() { return new TopicExchange(ORDER_EXCHANGE); }

    @Bean
    public Queue orderCreatedQueue() {
        return QueueBuilder.durable(ORDER_CREATED_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(ORDER_CREATED_QUEUE + ".dlq")
                .build();
    }

     @Bean
     public Queue orderCreatedDlq() {
         return QueueBuilder.durable(ORDER_CREATED_QUEUE + ".dlq").build();
     }

    @Bean
    public Queue stockAdjustmentQueue() {
        return QueueBuilder.durable(STOCK_ADJUSTMENT_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(STOCK_ADJUSTMENT_QUEUE + ".dlq")
                .build();
    }

    @Bean
    public Queue stockAdjustmentDlq() {
        return QueueBuilder.durable(STOCK_ADJUSTMENT_QUEUE + ".dlq").build();
    }

    @Bean
    public Declarables paymentEventsBindings() {
        return new Declarables(
                BindingBuilder.bind(orderCreatedQueue()).to(orderExchange()).with(ORDER_CREATED_ROUTING_KEY),
                BindingBuilder.bind(stockAdjustmentQueue()).to(orderExchange()).with(STOCK_ADJUSTMENT_ROUTING_KEY)
        );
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