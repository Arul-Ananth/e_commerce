package com.ecommerce.platform.modules.checkout.payment.razorpay;

import com.ecommerce.platform.modules.checkout.model.PaymentProvider;
import com.ecommerce.platform.modules.checkout.model.PaymentStatus;
import com.ecommerce.platform.modules.checkout.payment.core.HmacSignatureVerifier;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentRequest;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentResponse;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentService;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyRequest;
import com.ecommerce.platform.modules.checkout.payment.core.PaymentVerifyResponse;
import com.ecommerce.platform.modules.checkout.payment.core.WebhookPayloadUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@Service
public class RazorpayPaymentService implements PaymentService {

    private final RazorpayProperties razorpayProperties;
    private final ObjectMapper objectMapper;

    public RazorpayPaymentService(RazorpayProperties razorpayProperties, ObjectMapper objectMapper) {
        this.razorpayProperties = razorpayProperties;
        this.objectMapper = objectMapper;
    }

    @Override
    public PaymentProvider getProvider() {
        return PaymentProvider.RAZORPAY;
    }

    @Override
    public PaymentResponse createPayment(PaymentRequest request) {
        if (razorpayProperties.keyId() == null || razorpayProperties.keyId().isBlank()
                || razorpayProperties.keySecret() == null || razorpayProperties.keySecret().isBlank()) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Razorpay is not configured");
        }

        String providerOrderId = "rzp_order_" + UUID.randomUUID();
        String checkoutUrl = UriComponentsBuilder.fromUriString(razorpayProperties.checkoutBaseUrl())
                .queryParam("orderRef", providerOrderId)
                .queryParam("orderId", request.orderId())
                .queryParam("keyId", razorpayProperties.keyId())
                .toUriString();

        return new PaymentResponse(
                PaymentProvider.RAZORPAY,
                PaymentStatus.PENDING,
                checkoutUrl,
                providerOrderId,
                null,
                null,
                "Razorpay order created"
        );
    }

    @Override
    public PaymentVerifyResponse verifyPayment(PaymentVerifyRequest request) {
        if (razorpayProperties.webhookSecret() == null || razorpayProperties.webhookSecret().isBlank()) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Razorpay webhook secret is not configured");
        }
        if (request.signature() == null || request.signature().isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "Missing X-Razorpay-Signature header");
        }

        String expectedSignature = HmacSignatureVerifier.hmacSha256Hex(
                razorpayProperties.webhookSecret(),
                request.payload(),
                "Unable to verify Razorpay webhook signature"
        );
        if (!HmacSignatureVerifier.matchesHex(expectedSignature, request.signature())) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid Razorpay webhook signature");
        }

        try {
            JsonNode root = objectMapper.readTree(request.payload());
            String eventType = root.path("event").asString("");
            JsonNode paymentEntity = root.path("payload").path("payment").path("entity");
            String orderId = WebhookPayloadUtils.blankToNull(paymentEntity.path("order_id").asString(null));
            String paymentId = WebhookPayloadUtils.blankToNull(paymentEntity.path("id").asString(null));
            String eventId = WebhookPayloadUtils.blankToNull(root.path("id").asString(null));
            if (eventId == null) {
                eventId = WebhookPayloadUtils.blankToNull(root.path("event_id").asString(null));
            }
            if (eventId == null && paymentId != null && !eventType.isBlank()) {
                eventId = eventType + ":" + paymentId;
            }
            if (eventId == null) {
                throw new ResponseStatusException(BAD_REQUEST, "Missing Razorpay webhook event ID");
            }
            Long merchantOrderId = readMerchantOrderId(root, paymentEntity);

            if ("payment.captured".equals(eventType) || "order.paid".equals(eventType)) {
                return new PaymentVerifyResponse(
                        PaymentProvider.RAZORPAY,
                        eventId,
                        eventType,
                        true,
                        orderId,
                        paymentId,
                        merchantOrderId,
                        PaymentStatus.SUCCEEDED,
                        "Razorpay payment captured"
                );
            }

            if ("payment.failed".equals(eventType)) {
                return new PaymentVerifyResponse(
                        PaymentProvider.RAZORPAY,
                        eventId,
                        eventType,
                        true,
                        orderId,
                        paymentId,
                        merchantOrderId,
                        PaymentStatus.FAILED,
                        "Razorpay payment failed"
                );
            }

            return new PaymentVerifyResponse(
                    PaymentProvider.RAZORPAY,
                    eventId,
                    eventType,
                    false,
                    orderId,
                    paymentId,
                    merchantOrderId,
                    PaymentStatus.PENDING,
                    "Unhandled Razorpay event type"
            );
        } catch (JacksonException ex) {
            throw new ResponseStatusException(BAD_REQUEST, "Unable to parse Razorpay webhook payload");
        }
    }

    private Long readMerchantOrderId(JsonNode root, JsonNode paymentEntity) {
        String rawOrderId = WebhookPayloadUtils.blankToNull(paymentEntity.path("notes").path("orderId").asString(null));
        if (rawOrderId == null) {
            JsonNode orderEntity = root.path("payload").path("order").path("entity");
            rawOrderId = WebhookPayloadUtils.blankToNull(orderEntity.path("notes").path("orderId").asString(null));
            if (rawOrderId == null) {
                rawOrderId = WebhookPayloadUtils.blankToNull(orderEntity.path("receipt").asString(null));
            }
        }
        return WebhookPayloadUtils.parseLongOrNull(rawOrderId);
    }
}
