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
import com.ecommerce.platform.modules.checkout.repository.CheckoutOrderRepository;
import com.ecommerce.platform.modules.checkout.service.CheckoutService;
import com.ecommerce.platform.modules.checkout.service.CheckoutTransactionService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CheckoutServiceTest {

    @Test
    void commits_pending_checkout_before_calling_payment_provider() {
        CartService cartService = mock(CartService.class);
        CheckoutOrderRepository orderRepository = mock(CheckoutOrderRepository.class);
        PaymentServiceResolver resolver = mock(PaymentServiceResolver.class);
        CheckoutTransactionService transactionService = mock(CheckoutTransactionService.class);
        PaymentService paymentService = mock(PaymentService.class);
        AuthenticatedUser user = mock(AuthenticatedUser.class);

        CartItemDto item = new CartItemDto(
                10L, "Camera", BigDecimal.TEN, BigDecimal.TEN, null, 1,
                null, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
        );
        CartResponse cart = new CartResponse(List.of(item));
        PaymentResponse paymentResponse = new PaymentResponse(
                PaymentProvider.STRIPE,
                PaymentStatus.PENDING,
                "https://checkout.test/session",
                "cs_test_42",
                null,
                null,
                "created"
        );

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
}
