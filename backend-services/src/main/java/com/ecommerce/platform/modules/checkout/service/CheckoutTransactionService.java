package com.ecommerce.platform.modules.checkout.service;

import com.ecommerce.platform.modules.auth.security.AuthenticatedUser;
import com.ecommerce.platform.modules.cart.dto.CartItemDto;
import com.ecommerce.platform.modules.cart.dto.CartResponse;
import com.ecommerce.platform.modules.cart.service.CartService;
import com.ecommerce.platform.modules.checkout.model.CheckoutOrder;
import com.ecommerce.platform.modules.checkout.model.CheckoutOrderItem;
import com.ecommerce.platform.modules.checkout.model.OrderStatus;
import com.ecommerce.platform.modules.checkout.model.PaymentProvider;
import com.ecommerce.platform.modules.checkout.model.PaymentStatus;
import com.ecommerce.platform.modules.checkout.model.PaymentTransaction;
import com.ecommerce.platform.modules.checkout.model.WebhookEventLog;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentResponse;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyResponse;
import com.ecommerce.platform.modules.checkout.repository.CheckoutOrderRepository;
import com.ecommerce.platform.modules.checkout.repository.PaymentTransactionRepository;
import com.ecommerce.platform.modules.checkout.repository.WebhookEventLogRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class CheckoutTransactionService {

    private final CheckoutOrderRepository checkoutOrderRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final WebhookEventLogRepository webhookEventLogRepository;
    private final CartService cartService;

    public CheckoutTransactionService(CheckoutOrderRepository checkoutOrderRepository,
                                      PaymentTransactionRepository paymentTransactionRepository,
                                      WebhookEventLogRepository webhookEventLogRepository,
                                      CartService cartService) {
        this.checkoutOrderRepository = checkoutOrderRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.webhookEventLogRepository = webhookEventLogRepository;
        this.cartService = cartService;
    }

    @Transactional
    public PreparedCheckout prepareCheckout(AuthenticatedUser user,
                                            CartResponse cart,
                                            PaymentProvider provider,
                                            String currency) {
        CheckoutOrder order = buildOrderSnapshot(user, cart, currency);
        CheckoutOrder savedOrder = Objects.requireNonNull(
                checkoutOrderRepository.save(order),
                "Saved order must not be null"
        );

        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setOrder(savedOrder);
        transaction.setProvider(provider);
        transaction.setStatus(PaymentStatus.PENDING);
        transaction.setIdempotencyKey(UUID.randomUUID().toString());
        paymentTransactionRepository.save(transaction);
        savedOrder.setPaymentTransaction(transaction);

        return new PreparedCheckout(savedOrder.getId(), savedOrder.getCurrency(), transaction.getIdempotencyKey());
    }

    @Transactional
    public void finalizePaymentCreation(Long orderId, PaymentResponse response) {
        PaymentTransaction transaction = findTransactionByOrderId(orderId);
        if (response.provider() != null) {
            transaction.setProvider(response.provider());
        }
        if (response.status() != null && transaction.getStatus() == PaymentStatus.PENDING) {
            transaction.setStatus(response.status());
        }
        transaction.setProviderSessionId(blankToNull(response.providerReferenceId()));
        transaction.setPaymentIntentId(blankToNull(response.paymentReferenceId()));
        transaction.setExpiresAt(response.expiresAt());
        paymentTransactionRepository.save(transaction);
    }

    @Transactional
    public void markPaymentCreationFailed(Long orderId, String reason) {
        PaymentTransaction transaction = findTransactionByOrderId(orderId);
        if (transaction.getStatus() == PaymentStatus.SUCCEEDED) {
            return;
        }
        transaction.setStatus(PaymentStatus.FAILED);
        transaction.setFailureReason(blankToNull(reason));
        transaction.getOrder().setStatus(OrderStatus.FAILED);
        paymentTransactionRepository.save(transaction);
        checkoutOrderRepository.save(transaction.getOrder());
    }

    @Transactional
    public void applyWebhook(PaymentProvider provider, String eventId, PaymentVerifyResponse event) {
        PaymentTransaction transaction = findTransaction(provider, event)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Payment transaction is not available yet; retry webhook"
                ));

        if (webhookEventLogRepository.existsByEventId(eventId)) {
            return;
        }

        webhookEventLogRepository.saveAndFlush(new WebhookEventLog(eventId, event.eventType()));

        if (transaction.getStatus() == PaymentStatus.SUCCEEDED) {
            return;
        }

        if (event.providerReferenceId() != null && !event.providerReferenceId().isBlank()) {
            transaction.setProviderSessionId(event.providerReferenceId());
        }
        if (event.paymentReferenceId() != null && !event.paymentReferenceId().isBlank()) {
            transaction.setPaymentIntentId(event.paymentReferenceId());
        }
        transaction.setLastWebhookEventId(eventId);

        CheckoutOrder order = transaction.getOrder();
        PaymentStatus nextStatus = event.paymentStatus();

        if (nextStatus == PaymentStatus.SUCCEEDED) {
            transaction.setStatus(PaymentStatus.SUCCEEDED);
            order.setStatus(OrderStatus.PAID);
            paymentTransactionRepository.save(transaction);
            checkoutOrderRepository.save(order);
            cartService.clearByUserId(order.getUserId());
            return;
        }

        if (nextStatus == PaymentStatus.EXPIRED) {
            transaction.setStatus(PaymentStatus.EXPIRED);
            paymentTransactionRepository.save(transaction);
            if (order.getStatus() != OrderStatus.PAID) {
                order.setStatus(OrderStatus.EXPIRED);
                checkoutOrderRepository.save(order);
            }
            return;
        }

        if (nextStatus == PaymentStatus.FAILED) {
            transaction.setStatus(PaymentStatus.FAILED);
            transaction.setFailureReason(blankToNull(event.message()));
            paymentTransactionRepository.save(transaction);
            if (order.getStatus() != OrderStatus.PAID) {
                order.setStatus(OrderStatus.FAILED);
                checkoutOrderRepository.save(order);
            }
        }
    }

    private PaymentTransaction findTransactionByOrderId(Long orderId) {
        return paymentTransactionRepository.findByOrderIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment transaction not found"));
    }

    private Optional<PaymentTransaction> findTransaction(PaymentProvider provider, PaymentVerifyResponse event) {
        String providerReference = blankToNull(event.providerReferenceId());
        if (providerReference != null) {
            Optional<PaymentTransaction> match =
                    paymentTransactionRepository.findByProviderAndProviderSessionId(provider, providerReference);
            if (match.isPresent()) {
                return match;
            }
        }

        String paymentReference = blankToNull(event.paymentReferenceId());
        if (paymentReference != null) {
            Optional<PaymentTransaction> match =
                    paymentTransactionRepository.findByProviderAndPaymentIntentId(provider, paymentReference);
            if (match.isPresent()) {
                return match;
            }
        }

        if (event.merchantOrderId() != null) {
            return paymentTransactionRepository.findByProviderAndOrderId(provider, event.merchantOrderId());
        }
        return Optional.empty();
    }

    private CheckoutOrder buildOrderSnapshot(AuthenticatedUser user, CartResponse cart, String currency) {
        CheckoutOrder order = new CheckoutOrder();
        order.setUserId(user.getId());
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setCurrency(currency);
        order.setTotalAmount(BigDecimal.ZERO);

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CartItemDto item : cart.items()) {
            CheckoutOrderItem snapshot = new CheckoutOrderItem();
            snapshot.setProductId(item.id());
            snapshot.setTitle(item.title());
            snapshot.setUnitPrice(item.price());
            snapshot.setFinalUnitPrice(item.finalPrice());
            snapshot.setQuantity(item.quantity());
            snapshot.setProductDiscountPercentage(item.productDiscount() != null
                    ? item.productDiscount().percentage() : BigDecimal.ZERO);
            snapshot.setUserDiscountPercentage(defaultDecimal(item.userDiscountPercentage()));
            snapshot.setEmployeeDiscountPercentage(defaultDecimal(item.employeeDiscountPercentage()));
            snapshot.setTotalDiscountPercentage(defaultDecimal(item.totalDiscountPercentage()));
            order.addItem(snapshot);

            totalAmount = totalAmount.add(item.finalPrice().multiply(BigDecimal.valueOf(item.quantity())));
        }
        order.setTotalAmount(totalAmount);
        return order;
    }

    private BigDecimal defaultDecimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank() || "null".equalsIgnoreCase(value)) {
            return null;
        }
        return value;
    }

    public record PreparedCheckout(Long orderId, String currency, String idempotencyKey) {
    }
}
