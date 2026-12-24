package com.ecommerce.platform.modules.checkout.service;

import com.ecommerce.platform.modules.auth.security.AuthenticatedUser;
import com.ecommerce.platform.modules.cart.dto.CartResponse;
import com.ecommerce.platform.modules.cart.service.CartService;
import com.ecommerce.platform.modules.checkout.dto.CheckoutResponse;
import com.ecommerce.platform.modules.checkout.dto.CheckoutStatusResponse;
import com.ecommerce.platform.modules.checkout.model.CheckoutOrder;
import com.ecommerce.platform.modules.checkout.model.OrderStatus;
import com.ecommerce.platform.modules.checkout.model.PaymentStatus;
import com.ecommerce.platform.modules.checkout.model.PaymentTransaction;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentLineItem;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentRequest;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentResponse;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentService;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentServiceResolver;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyRequest;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyResponse;
import com.ecommerce.platform.modules.checkout.repository.CheckoutOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Optional;

@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final CartService cartService;
    private final CheckoutOrderRepository checkoutOrderRepository;
    private final PaymentServiceResolver paymentServiceResolver;
    private final CheckoutTransactionService checkoutTransactionService;
    private final String defaultCurrency;

    public CheckoutService(CartService cartService,
                           CheckoutOrderRepository checkoutOrderRepository,
                           PaymentServiceResolver paymentServiceResolver,
                           CheckoutTransactionService checkoutTransactionService,
                           @Value("${app.payment.default-currency:usd}") String defaultCurrency) {
        this.cartService = cartService;
        this.checkoutOrderRepository = checkoutOrderRepository;
        this.paymentServiceResolver = paymentServiceResolver;
        this.checkoutTransactionService = checkoutTransactionService;
        this.defaultCurrency = defaultCurrency;
    }

    public CheckoutResponse createCheckoutSession(AuthenticatedUser user) {
        CartResponse cart = cartService.getCart(user);
        if (cart.items().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart is empty");
        }

        PaymentService paymentService = paymentServiceResolver.resolveConfigured();
        CheckoutTransactionService.PreparedCheckout prepared = checkoutTransactionService.prepareCheckout(
                user,
                cart,
                paymentService.getProvider(),
                resolveCurrency()
        );

        PaymentRequest paymentRequest = new PaymentRequest(
                prepared.orderId(),
                prepared.currency(),
                cart.items().stream()
                        .map(item -> new PaymentLineItem(item.title(), item.finalPrice(), item.quantity()))
                        .toList(),
                prepared.idempotencyKey()
        );

        PaymentResponse response;
        try {
            response = paymentService.createPayment(paymentRequest);
        } catch (RuntimeException ex) {
            String reason = ex instanceof ResponseStatusException responseStatusException
                    ? responseStatusException.getReason()
                    : ex.getMessage();
            try {
                checkoutTransactionService.markPaymentCreationFailed(prepared.orderId(), reason);
            } catch (RuntimeException markEx) {
                log.error("Failed to mark payment creation failed for orderId={}", prepared.orderId(), markEx);
                ex.addSuppressed(markEx);
            }
            throw ex;
        }

        checkoutTransactionService.finalizePaymentCreation(prepared.orderId(), response);

        return new CheckoutResponse(
                prepared.orderId(),
                OrderStatus.PENDING_PAYMENT.name(),
                response.checkoutUrl(),
                response.expiresAt() != null ? response.expiresAt().toString() : null
        );
    }

    @Transactional(readOnly = true)
    public CheckoutStatusResponse getOrderStatus(Long orderId, AuthenticatedUser requester) {
        CheckoutOrder order = checkoutOrderRepository.findDetailedById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        boolean isOwner = order.getUserId().equals(requester.getId());
        boolean isAdmin = requester.hasRole("ROLE_ADMIN");
        if (!isOwner && !isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to view this order");
        }

        PaymentStatus paymentStatus = Optional.ofNullable(order.getPaymentTransaction())
                .map(PaymentTransaction::getStatus)
                .orElse(PaymentStatus.PENDING);

        return new CheckoutStatusResponse(
                order.getId(),
                order.getStatus().name(),
                paymentStatus.name(),
                statusMessage(order.getStatus(), paymentStatus)
        );
    }

    public void processPaymentWebhook(String gateway, String payload, String signatureHeader) {
        PaymentService paymentService = paymentServiceResolver.resolveByGateway(gateway);
        PaymentVerifyResponse event = paymentService.verifyPayment(new PaymentVerifyRequest(payload, signatureHeader));

        if (!event.supportedEvent()) {
            log.info("Ignoring unhandled webhook type={} provider={}", event.eventType(), paymentService.getProvider());
            return;
        }

        String eventId = paymentService.getProvider().name() + ":" + event.eventId();
        try {
            checkoutTransactionService.applyWebhook(paymentService.getProvider(), eventId, event);
        } catch (DataIntegrityViolationException ex) {
            log.info("Ignoring duplicate webhook race eventId={}", eventId);
        }
    }

    private String statusMessage(OrderStatus orderStatus, PaymentStatus paymentStatus) {
        if (orderStatus == OrderStatus.PAID && paymentStatus == PaymentStatus.SUCCEEDED) {
            return "Payment completed";
        }
        if (orderStatus == OrderStatus.EXPIRED) {
            return "Checkout session expired";
        }
        if (orderStatus == OrderStatus.FAILED) {
            return "Payment failed";
        }
        return "Awaiting payment";
    }

    private String resolveCurrency() {
        if (defaultCurrency == null || defaultCurrency.isBlank()) {
            return "usd";
        }
        return defaultCurrency.trim().toLowerCase(Locale.ROOT);
    }
}
