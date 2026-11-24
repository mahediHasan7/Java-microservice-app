package org.mahedi.payment.messaging.publisher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.payment.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    /**
     * Publishes to the payment exchange. When called inside a transaction, the message
     * is sent only after the commit, so a rolled-back change never leaks an event.
     */
    public void publish(String routingKey, Object payload) {
        Runnable send = () -> {
            log.info("SENDING EVENT {}", payload);

            rabbitTemplate.convertAndSend(RabbitMQConfig.PAYMENT_EXCHANGE, routingKey, payload);
        };


        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            log.info("Transaction active. Event will be sent after commit.");
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    log.info("Transaction committed. Publishing event.");
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}