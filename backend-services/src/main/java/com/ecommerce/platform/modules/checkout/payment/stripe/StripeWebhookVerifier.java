package com.ecommerce.platform.modules.checkout.payment.stripe;

import com.ecommerce.platform.modules.checkout.payment.core.HmacSignatureVerifier;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@Component
public class StripeWebhookVerifier {

    private static final long DEFAULT_TOLERANCE_SECONDS = 300;

    private final StripeProperties stripeProperties;
    private final ObjectMapper objectMapper;

    public StripeWebhookVerifier(StripeProperties stripeProperties, ObjectMapper objectMapper) {
        this.stripeProperties = stripeProperties;
        this.objectMapper = objectMapper;
    }

    public StripeWebhookEvent verifyAndParse(String payload, String signatureHeader) {
        if (stripeProperties.webhookSecret() == null || stripeProperties.webhookSecret().isBlank()) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Stripe webhook secret is not configured");
        }
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "Missing Stripe-Signature header");
        }

        ParsedSignature parsed = parseSignatureHeader(signatureHeader);
        if (parsed.timestamp() == null || parsed.v1Signatures().isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid Stripe-Signature header");
        }

        long ts;
        try {
            ts = Long.parseLong(parsed.timestamp());
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid Stripe signature timestamp");
        }

        long now = Instant.now().getEpochSecond();
        if (Math.abs(now - ts) > DEFAULT_TOLERANCE_SECONDS) {
            throw new ResponseStatusException(BAD_REQUEST, "Stripe signature timestamp outside tolerance");
        }

        String signedPayload = parsed.timestamp() + "." + payload;
        String expectedSignature = HmacSignatureVerifier.hmacSha256Hex(
                stripeProperties.webhookSecret(),
                signedPayload,
                "Unable to verify Stripe webhook signature"
        );
        if (!HmacSignatureVerifier.matchesAnyHex(expectedSignature, parsed.v1Signatures())) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid Stripe webhook signature");
        }

        try {
            JsonNode root = objectMapper.readTree(payload);
            String eventId = root.path("id").asString(null);
            String type = root.path("type").asString(null);
            JsonNode dataObject = root.path("data").path("object");
            if (eventId == null || type == null || dataObject.isMissingNode()) {
                throw new ResponseStatusException(BAD_REQUEST, "Malformed Stripe webhook payload");
            }
            return new StripeWebhookEvent(eventId, type, dataObject);
        } catch (JacksonException ex) {
            throw new ResponseStatusException(BAD_REQUEST, "Unable to parse Stripe webhook payload");
        }
    }

    private ParsedSignature parseSignatureHeader(String signatureHeader) {
        String timestamp = null;
        List<String> v1Signatures = new ArrayList<>();
        for (String token : signatureHeader.split(",")) {
            String[] kv = token.trim().split("=", 2);
            if (kv.length != 2) {
                continue;
            }
            if ("t".equals(kv[0])) {
                timestamp = kv[1];
            } else if ("v1".equals(kv[0]) && !kv[1].isBlank()) {
                v1Signatures.add(kv[1]);
            }
        }
        return new ParsedSignature(timestamp, v1Signatures);
    }

    private record ParsedSignature(String timestamp, List<String> v1Signatures) {
    }
}
