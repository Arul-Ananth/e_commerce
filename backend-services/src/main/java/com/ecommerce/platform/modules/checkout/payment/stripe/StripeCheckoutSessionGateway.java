package com.ecommerce.platform.modules.checkout.payment.stripe;

import com.ecommerce.platform.modules.checkout.payment.core.PaymentLineItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

import static org.springframework.http.HttpStatus.BAD_GATEWAY;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@Component
public class StripeCheckoutSessionGateway implements StripeCheckoutGateway {

    private static final Logger log = LoggerFactory.getLogger(StripeCheckoutSessionGateway.class);
    private static final long BASE_RETRY_DELAY_MS = 150L;

    private final StripeProperties stripeProperties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public StripeCheckoutSessionGateway(StripeProperties stripeProperties,
                                        ObjectMapper objectMapper,
                                        ObjectProvider<RestClient.Builder> restClientBuilderProvider) {
        this.stripeProperties = stripeProperties;
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(stripeProperties.connectTimeoutMs());
        requestFactory.setReadTimeout(stripeProperties.readTimeoutMs());

        this.restClient = restClientBuilderProvider.getIfAvailable(RestClient::builder)
                .baseUrl(stripeProperties.apiBaseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public StripeCheckoutSession createHostedCheckoutSession(Long orderId,
                                                             String currency,
                                                             List<PaymentLineItem> lineItems,
                                                             String idempotencyKey) {
        if (stripeProperties.secretKey() == null || stripeProperties.secretKey().isBlank()) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Stripe is not configured");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("mode", "payment");
        form.add("success_url", stripeProperties.successUrl() + "?session_id={CHECKOUT_SESSION_ID}");
        form.add("cancel_url", stripeProperties.cancelUrl());
        form.add("client_reference_id", String.valueOf(orderId));
        form.add("metadata[orderId]", String.valueOf(orderId));
        form.add("payment_intent_data[metadata][orderId]", String.valueOf(orderId));

        for (int i = 0; i < lineItems.size(); i++) {
            PaymentLineItem item = lineItems.get(i);
            form.add("line_items[" + i + "][price_data][currency]", currency.toLowerCase(Locale.ROOT));
            form.add("line_items[" + i + "][price_data][product_data][name]", item.name());
            form.add("line_items[" + i + "][price_data][unit_amount]", toStripeAmount(item.unitAmount()));
            form.add("line_items[" + i + "][quantity]", String.valueOf(item.quantity()));
        }

        String responseBody = executeWithRetry(form, idempotencyKey, orderId);

        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String sessionId = root.path("id").asString(null);
            String checkoutUrl = root.path("url").asString(null);
            String paymentIntentId = root.path("payment_intent").asString(null);
            Instant expiresAt = root.hasNonNull("expires_at")
                    ? Instant.ofEpochSecond(root.path("expires_at").asLong())
                    : null;

            if (sessionId == null || checkoutUrl == null) {
                throw new ResponseStatusException(BAD_GATEWAY, "Invalid Stripe checkout response");
            }

            return new StripeCheckoutSession(sessionId, checkoutUrl, paymentIntentId, expiresAt);
        } catch (JacksonException ex) {
            log.error("Unable to parse Stripe checkout response: {}", responseBody, ex);
            throw new ResponseStatusException(BAD_GATEWAY, "Failed to parse Stripe checkout response");
        }
    }

    private String executeWithRetry(MultiValueMap<String, String> form,
                                    String idempotencyKey,
                                    Long orderId) {
        int maxAttempts = Math.max(1, stripeProperties.maxAttempts());
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return Objects.requireNonNull(restClient.post()
                        .uri("/checkout/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stripeProperties.secretKey())
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form)
                        .retrieve()
                        .body(String.class), "Stripe response body must not be null");
            } catch (RestClientResponseException ex) {
                boolean retryableStatus = ex.getStatusCode().is5xxServerError()
                        || ex.getStatusCode().value() == HttpStatus.TOO_MANY_REQUESTS.value();
                boolean retryable = retryableStatus && attempt < maxAttempts;
                log.error(
                        "Stripe Checkout Session creation failed for orderId={} attempt={}/{} status={} body={}",
                        orderId,
                        attempt,
                        maxAttempts,
                        ex.getStatusCode(),
                        ex.getResponseBodyAsString(),
                        ex
                );
                if (!retryable) {
                    throw new ResponseStatusException(BAD_GATEWAY, "Failed to create Stripe checkout session");
                }
                sleepBeforeRetry(attempt);
            } catch (ResourceAccessException ex) {
                log.error("Stripe Checkout Session I/O error for orderId={} attempt={}/{}",
                        orderId, attempt, maxAttempts, ex);
                if (attempt >= maxAttempts) {
                    throw new ResponseStatusException(BAD_GATEWAY, "Failed to create Stripe checkout session");
                }
                sleepBeforeRetry(attempt);
            }
        }
        throw new ResponseStatusException(BAD_GATEWAY, "Failed to create Stripe checkout session");
    }

    private void sleepBeforeRetry(int attempt) {
        long backoffMs = BASE_RETRY_DELAY_MS * (1L << Math.min(attempt - 1, 5));
        long jitterMs = ThreadLocalRandom.current().nextLong(0, BASE_RETRY_DELAY_MS / 2);
        try {
            Thread.sleep(backoffMs + jitterMs);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(BAD_GATEWAY, "Interrupted while retrying Stripe checkout session");
        }
    }

    private String toStripeAmount(BigDecimal amount) {
        return amount.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).toPlainString();
    }
}
