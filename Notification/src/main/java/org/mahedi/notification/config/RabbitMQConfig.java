package org.mahedi.notification.config;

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
     * - Publishes events to the product exchange
     * - Consumes events from the order exchange
    */

    // Consumed
    public static final String ORDER_EXCHANGE = "order.exchange";
    public static final String NOTIFICATION_QUEUE = "notification.queue";
    public static final String ORDER_CONFIRMED_NOTIFICATION_ROUTING_KEY = "notification.order.confirmed";
    public static final String ORDER_CANCELLED_NOTIFICATION_ROUTING_KEY = "notification.order.cancelled";


    // Notification consumes from this exchange
    @Bean
    public TopicExchange orderExchange() { return new TopicExchange(ORDER_EXCHANGE); }

    @Bean
    public Queue notificationQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(NOTIFICATION_QUEUE + ".dlq")
                .build();
    }

     @Bean
     public Queue notificationDlq() {
         return QueueBuilder.durable(NOTIFICATION_QUEUE + ".dlq").build();
     }


    @Bean
    public Declarables orderNotificationBindings() {
        return new Declarables(
                BindingBuilder.bind(notificationQueue())
                        .to(orderExchange())
                        .with(ORDER_CONFIRMED_NOTIFICATION_ROUTING_KEY),
                BindingBuilder.bind(notificationQueue())
                        .to(orderExchange())
                        .with(ORDER_CANCELLED_NOTIFICATION_ROUTING_KEY)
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