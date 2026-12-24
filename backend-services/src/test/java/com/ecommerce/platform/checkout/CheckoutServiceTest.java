package com.ecommerce.platform.checkout;

import com.ecommerce.platform.modules.auth.security.AuthenticatedUser;
import com.ecommerce.platform.modules.cart.dto.CartItemDto;
import com.ecommerce.platform.modules.cart.dto.CartResponse;
import com.ecommerce.platform.modules.cart.service.CartService;
import com.ecommerce.platform.modules.checkout.model.PaymentProvider;
import com.ecommerce.platform.modules.checkout.model.PaymentStatus;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentResponse;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentService;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentServiceResolver;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyResponse;
import com.ecommerce.platform.modules.checkout.repository.CheckoutOrderRepository;
import com.ecommerce.platform.modules.checkout.service.CheckoutService;
import com.ecommerce.platform.modules.checkout.service.CheckoutTransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CheckoutServiceTest {

    @Test
    void commits_pending_checkout_before_calling_payment_provider() {
        CartService cartService = mock(CartService.class);
        CheckoutOrderRepository orderRepository = mock(CheckoutOrderRepository.class);
        PaymentServiceResolver resolver = mock(PaymentServiceResolver.class);
        CheckoutTransactionService transactionService = mock(CheckoutTransactionService.class);
        PaymentService paymentService = mock(PaymentService.class);
        AuthenticatedUser user = sampleUser();

        CartResponse cart = sampleCart();
        PaymentResponse paymentResponse = samplePaymentResponse();

        when(cartService.getCart(user)).thenReturn(cart);
        when(resolver.resolveConfigured()).thenReturn(paymentService);
        when(paymentService.getProvider()).thenReturn(PaymentProvider.STRIPE);
        when(transactionService.prepareCheckout(user, cart, PaymentProvider.STRIPE, "usd"))
                .thenReturn(new CheckoutTransactionService.PreparedCheckout(42L, "usd", "idem-42"));
        when(paymentService.createPayment(any())).thenReturn(paymentResponse);

        CheckoutService service = new CheckoutService(
                cartService, orderRepository, resolver, transactionService, "usd"
        );

        var response = service.createCheckoutSession(user);

        assertEquals(42L, response.orderId());
        var ordered = inOrder(transactionService, paymentService);
        ordered.verify(transactionService).prepareCheckout(user, cart, PaymentProvider.STRIPE, "usd");
        ordered.verify(paymentService).createPayment(any());
        ordered.verify(transactionService).finalizePaymentCreation(42L, paymentResponse);
    }

    @Test
    void finalize_failure_does_not_mark_live_payment_session_as_failed() {
        CartService cartService = mock(CartService.class);
        CheckoutOrderRepository orderRepository = mock(CheckoutOrderRepository.class);
        PaymentServiceResolver resolver = mock(PaymentServiceResolver.class);
        CheckoutTransactionService transactionService = mock(CheckoutTransactionService.class);
        PaymentService paymentService = mock(PaymentService.class);
        AuthenticatedUser user = sampleUser();
        CartResponse cart = sampleCart();
        PaymentResponse paymentResponse = samplePaymentResponse();

        when(cartService.getCart(user)).thenReturn(cart);
        when(resolver.resolveConfigured()).thenReturn(paymentService);
        when(paymentService.getProvider()).thenReturn(PaymentProvider.STRIPE);
        when(transactionService.prepareCheckout(user, cart, PaymentProvider.STRIPE, "usd"))
                .thenReturn(new CheckoutTransactionService.PreparedCheckout(42L, "usd", "idem-42"));
        when(paymentService.createPayment(any())).thenReturn(paymentResponse);
        doThrow(new RuntimeException("transient DB error"))
                .when(transactionService).finalizePaymentCreation(42L, paymentResponse);

        CheckoutService service = new CheckoutService(
                cartService, orderRepository, resolver, transactionService, "usd"
        );

        assertThrows(RuntimeException.class, () -> service.createCheckoutSession(user));
        verify(transactionService, never()).markPaymentCreationFailed(anyLong(), anyString());
    }

    @Test
    void duplicate_webhook_race_is_ignored_idempotently() {
        CartService cartService = mock(CartService.class);
        CheckoutOrderRepository orderRepository = mock(CheckoutOrderRepository.class);
        PaymentServiceResolver resolver = mock(PaymentServiceResolver.class);
        CheckoutTransactionService transactionService = mock(CheckoutTransactionService.class);
        PaymentService paymentService = mock(PaymentService.class);

        PaymentVerifyResponse verifyResponse = new PaymentVerifyResponse(
                PaymentProvider.STRIPE, "evt_1", "checkout.session.completed", true,
                "cs_1", "pi_1", 42L, PaymentStatus.SUCCEEDED, "paid"
        );
        when(resolver.resolveByGateway("stripe")).thenReturn(paymentService);
        when(paymentService.getProvider()).thenReturn(PaymentProvider.STRIPE);
        when(paymentService.verifyPayment(any())).thenReturn(verifyResponse);
        doThrow(new DataIntegrityViolationException("duplicate event_id"))
                .when(transactionService).applyWebhook(PaymentProvider.STRIPE, "STRIPE:evt_1", verifyResponse);

        CheckoutService service = new CheckoutService(
                cartService, orderRepository, resolver, transactionService, "usd"
        );

        assertDoesNotThrow(() -> service.processPaymentWebhook("stripe", "{}", "sig"));
    }

    private AuthenticatedUser sampleUser() {
        return new AuthenticatedUser(7L, "user@test.com", "User", List.of("ROLE_USER"),
                BigDecimal.ZERO, null, null, true, true);
    }

    private CartResponse sampleCart() {
        CartItemDto item = new CartItemDto(
                10L, "Camera", BigDecimal.TEN, BigDecimal.TEN, null, 1,
                null, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
        );
        return new CartResponse(List.of(item));
    }

    private PaymentResponse samplePaymentResponse() {
        return new PaymentResponse(
                PaymentProvider.STRIPE,
                PaymentStatus.PENDING,
                "https://checkout.test/session",
                "cs_test_42",
                null,
                null,
                "created"
        );
    }
}
