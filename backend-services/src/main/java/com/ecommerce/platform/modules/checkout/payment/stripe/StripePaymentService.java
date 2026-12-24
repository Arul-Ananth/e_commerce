package com.ecommerce.platform.modules.checkout.payment.stripe;

import com.ecommerce.platform.modules.checkout.model.PaymentProvider;
import com.ecommerce.platform.modules.checkout.model.PaymentStatus;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentRequest;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentResponse;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentService;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyRequest;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyResponse;
import com.ecommerce.platform.modules.checkout.payment.core.WebhookPayloadUtils;
import org.springframework.stereotype.Service;

@Service
public class StripePaymentService implements PaymentService {

    private final StripeCheckoutGateway checkoutSessionGateway;
    private final StripeWebhookVerifier stripeWebhookVerifier;

    public StripePaymentService(StripeCheckoutGateway checkoutSessionGateway,
                                StripeWebhookVerifier stripeWebhookVerifier) {
        this.checkoutSessionGateway = checkoutSessionGateway;
        this.stripeWebhookVerifier = stripeWebhookVerifier;
    }

    @Override
    public PaymentProvider getProvider() {
        return PaymentProvider.STRIPE;
    }

    @Override
    public PaymentResponse createPayment(PaymentRequest request) {
        StripeCheckoutSession session = checkoutSessionGateway.createHostedCheckoutSession(
                request.orderId(),
                request.currency(),
                request.lineItems(),
                request.idempotencyKey()
        );

        return new PaymentResponse(
                PaymentProvider.STRIPE,
                PaymentStatus.PENDING,
                session.checkoutUrl(),
                session.sessionId(),
                session.paymentIntentId(),
                session.expiresAt(),
                "Stripe checkout session created"
        );
    }

    @Override
    public PaymentVerifyResponse verifyPayment(PaymentVerifyRequest request) {
        StripeWebhookEvent event = stripeWebhookVerifier.verifyAndParse(request.payload(), request.signature());
        String type = event.type();
        Long merchantOrderId = readMerchantOrderId(event);

        if ("checkout.session.completed".equals(type)) {
            return new PaymentVerifyResponse(
                    PaymentProvider.STRIPE,
                    event.eventId(),
                    type,
                    true,
                    event.dataObject().path("id").asString(null),
                    WebhookPayloadUtils.blankToNull(event.dataObject().path("payment_intent").asString(null)),
                    merchantOrderId,
                    PaymentStatus.SUCCEEDED,
                    "Stripe checkout session completed"
            );
        }

        if ("checkout.session.expired".equals(type)) {
            return new PaymentVerifyResponse(
                    PaymentProvider.STRIPE,
                    event.eventId(),
                    type,
                    true,
                    event.dataObject().path("id").asString(null),
                    null,
                    merchantOrderId,
                    PaymentStatus.EXPIRED,
                    "Stripe checkout session expired"
            );
        }

        if ("payment_intent.payment_failed".equals(type)) {
            return new PaymentVerifyResponse(
                    PaymentProvider.STRIPE,
                    event.eventId(),
                    type,
                    true,
                    null,
                    WebhookPayloadUtils.blankToNull(event.dataObject().path("id").asString(null)),
                    merchantOrderId,
                    PaymentStatus.FAILED,
                    "Stripe payment failed"
            );
        }

        return new PaymentVerifyResponse(
                PaymentProvider.STRIPE,
                event.eventId(),
                type,
                false,
                null,
                null,
                merchantOrderId,
                PaymentStatus.PENDING,
                "Unhandled Stripe event type"
        );
    }

    private Long readMerchantOrderId(StripeWebhookEvent event) {
        String rawOrderId = WebhookPayloadUtils.blankToNull(event.dataObject().path("client_reference_id").asString(null));
        if (rawOrderId == null) {
            rawOrderId = WebhookPayloadUtils.blankToNull(event.dataObject().path("metadata").path("orderId").asString(null));
        }
        return WebhookPayloadUtils.parseLongOrNull(rawOrderId);
    }
}
