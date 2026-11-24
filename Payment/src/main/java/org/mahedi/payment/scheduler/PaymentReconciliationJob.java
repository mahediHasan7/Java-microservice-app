package org.mahedi.payment.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.mahedi.payment.entity.Payment;
import org.mahedi.payment.enums.PaymentStatus;
import org.mahedi.payment.repository.PaymentRepository;
import org.mahedi.payment.service.PaymentService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Safety net for missed webhooks: periodically asks Stripe about every payment that is still
 * CREATED and applies the result. Covers a closed browser tab before the redirect, expired
 * sessions (which never redirect), async payments, and a Stripe CLI that was not running.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "payment.reconcile.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentReconciliationJob {

    private final PaymentRepository repository;
    private final PaymentService service;

    @Scheduled(fixedDelayString = "${payment.reconcile.interval-ms:30000}")
    public void reconcile() {
        for (Payment payment : repository.findByStatus(PaymentStatus.CREATED)) {
            try {
                service.syncWithStripe(payment.getStripeSessionId());
            } catch (Exception e) {
                log.warn("Reconcile failed for order {}", payment.getOrderId(), e);
            }
        }
    }
}

