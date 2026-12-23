package com.ecommerce.platform.checkout;

import com.ecommerce.platform.modules.cart.service.CartService;
import com.ecommerce.platform.modules.checkout.model.CheckoutOrder;
import com.ecommerce.platform.modules.checkout.model.OrderStatus;
import com.ecommerce.platform.modules.checkout.model.PaymentProvider;
import com.ecommerce.platform.modules.checkout.model.PaymentStatus;
import com.ecommerce.platform.modules.checkout.model.PaymentTransaction;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyResponse;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentResponse;
import com.ecommerce.platform.modules.checkout.repository.CheckoutOrderRepository;
import com.ecommerce.platform.modules.checkout.repository.PaymentTransactionRepository;
import com.ecommerce.platform.modules.checkout.repository.WebhookEventLogRepository;
import com.ecommerce.platform.modules.checkout.service.CheckoutTransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CheckoutTransactionServiceTest {

    private CheckoutOrderRepository orderRepository;
    private PaymentTransactionRepository paymentRepository;
    private WebhookEventLogRepository eventRepository;
    private CartService cartService;
    private CheckoutTransactionService service;

    @BeforeEach
    void setUp() {
        orderRepository = mock(CheckoutOrderRepository.class);
        paymentRepository = mock(PaymentTransactionRepository.class);
        eventRepository = mock(WebhookEventLogRepository.class);
        cartService = mock(CartService.class);
        service = new CheckoutTransactionService(orderRepository, paymentRepository, eventRepository, cartService);
    }

    @Test
    void unmatched_webhook_is_retryable_and_is_not_recorded_as_processed() {
        PaymentVerifyResponse event = event(42L);
        when(paymentRepository.findByProviderAndProviderSessionId(PaymentProvider.STRIPE, "unknown-session"))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByProviderAndPaymentIntentId(PaymentProvider.STRIPE, "unknown-payment"))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByProviderAndOrderId(PaymentProvider.STRIPE, 42L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.applyWebhook(PaymentProvider.STRIPE, "STRIPE:evt_42", event)
        );

        assertEquals(503, exception.getStatusCode().value());
        verify(eventRepository, never()).saveAndFlush(any());
    }

    @Test
    void merchant_order_id_matches_before_provider_references_are_saved() {
        PaymentVerifyResponse event = event(42L);
        PaymentTransaction transaction = new PaymentTransaction();
        CheckoutOrder order = new CheckoutOrder();
        order.setUserId(7L);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        transaction.setOrder(order);
        transaction.setProvider(PaymentProvider.STRIPE);
        transaction.setStatus(PaymentStatus.PENDING);

        when(paymentRepository.findByProviderAndProviderSessionId(PaymentProvider.STRIPE, "unknown-session"))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByProviderAndPaymentIntentId(PaymentProvider.STRIPE, "unknown-payment"))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByProviderAndOrderId(PaymentProvider.STRIPE, 42L))
                .thenReturn(Optional.of(transaction));
        when(eventRepository.existsByEventId("STRIPE:evt_42")).thenReturn(false);

        service.applyWebhook(PaymentProvider.STRIPE, "STRIPE:evt_42", event);

        assertEquals(PaymentStatus.SUCCEEDED, transaction.getStatus());
        assertEquals(OrderStatus.PAID, order.getStatus());
        verify(eventRepository).saveAndFlush(any());
        verify(cartService).clearByUserId(7L);
    }

    @Test
    void duplicate_event_does_not_apply_transition_again() {
        PaymentVerifyResponse event = event(42L);
        PaymentTransaction transaction = mock(PaymentTransaction.class);

        when(paymentRepository.findByProviderAndProviderSessionId(PaymentProvider.STRIPE, "unknown-session"))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByProviderAndPaymentIntentId(PaymentProvider.STRIPE, "unknown-payment"))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByProviderAndOrderId(PaymentProvider.STRIPE, 42L))
                .thenReturn(Optional.of(transaction));
        when(eventRepository.existsByEventId("STRIPE:evt_42")).thenReturn(true);

        service.applyWebhook(PaymentProvider.STRIPE, "STRIPE:evt_42", event);

        verify(eventRepository, never()).saveAndFlush(any());
        verify(transaction, never()).setStatus(any());
        verify(cartService, never()).clearByUserId(any());
    }

    @Test
    void payment_creation_finalization_does_not_downgrade_early_webhook_success() {
        CheckoutOrder order = new CheckoutOrder();
        order.setStatus(OrderStatus.PAID);
        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setOrder(order);
        transaction.setProvider(PaymentProvider.STRIPE);
        transaction.setStatus(PaymentStatus.SUCCEEDED);
        when(paymentRepository.findByOrderIdForUpdate(42L)).thenReturn(Optional.of(transaction));

        PaymentResponse providerResponse = new PaymentResponse(
                PaymentProvider.STRIPE,
                PaymentStatus.PENDING,
                "https://checkout.test/session",
                "cs_42",
                "pi_42",
                null,
                "created"
        );

        service.finalizePaymentCreation(42L, providerResponse);

        assertEquals(PaymentStatus.SUCCEEDED, transaction.getStatus());
        assertEquals("cs_42", transaction.getProviderSessionId());
        assertEquals("pi_42", transaction.getPaymentIntentId());
    }

    private PaymentVerifyResponse event(Long orderId) {
        return new PaymentVerifyResponse(
                PaymentProvider.STRIPE,
                "evt_42",
                "checkout.session.completed",
                true,
                "unknown-session",
                "unknown-payment",
                orderId,
                PaymentStatus.SUCCEEDED,
                "paid"
        );
    }
}
