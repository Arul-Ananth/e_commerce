package com.ecommerce.platform.checkout;

import com.ecommerce.platform.modules.checkout.payment.core.HmacSignatureVerifier;
import com.ecommerce.platform.modules.checkout.payment.stripe.StripeProperties;
import com.ecommerce.platform.modules.checkout.payment.stripe.StripeWebhookEvent;
import com.ecommerce.platform.modules.checkout.payment.stripe.StripeWebhookVerifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StripeWebhookVerifierTest {

    private static final String WEBHOOK_SECRET = "whsec_test_secret";

    private StripeWebhookVerifier verifier;

    @BeforeEach
    void setUp() {
        StripeProperties properties = new StripeProperties(
                "",
                WEBHOOK_SECRET,
                "https://api.stripe.com/v1",
                "http://localhost:5173/checkout/success",
                "http://localhost:5173/checkout/cancel",
                3000,
                10000,
                2
        );
        verifier = new StripeWebhookVerifier(properties, new ObjectMapper());
    }

    @Test
    void verify_and_parse_valid_signature() {
        String payload = """
                {
                  "id": "evt_123",
                  "type": "checkout.session.completed",
                  "data": {
                    "object": {
                      "id": "cs_test_123",
                      "payment_intent": "pi_test_123"
                    }
                  }
                }
                """;
        String header = buildSignatureHeader(payload, Instant.now().getEpochSecond());

        StripeWebhookEvent event = verifier.verifyAndParse(payload, header);

        assertEquals("evt_123", event.eventId());
        assertEquals("checkout.session.completed", event.type());
        assertEquals("cs_test_123", event.dataObject().path("id").asString());
    }

    @Test
    void accepts_valid_v1_signature_when_multiple_v1_signatures_present_during_rotation() {
        String payload = """
                {"id":"evt_rot","type":"checkout.session.completed","data":{"object":{"id":"cs_rot"}}}
                """;
        long ts = Instant.now().getEpochSecond();
        String validSig = HmacSignatureVerifier.hmacSha256Hex(WEBHOOK_SECRET, ts + "." + payload, "err");
        String header = "t=" + ts + ",v1=" + validSig + ",v1=old_or_next_rotated_signature";

        StripeWebhookEvent event = verifier.verifyAndParse(payload, header);

        assertEquals("evt_rot", event.eventId());
    }

    @Test
    void reject_missing_signature_header() {
        String payload = """
                {"id":"evt_123","type":"checkout.session.completed","data":{"object":{"id":"cs_test_123"}}}
                """;
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> verifier.verifyAndParse(payload, null));
        assertEquals(400, ex.getStatusCode().value());
    }

    @Test
    void reject_invalid_signature() {
        String payload = """
                {"id":"evt_123","type":"checkout.session.completed","data":{"object":{"id":"cs_test_123"}}}
                """;
        String badHeader = "t=" + Instant.now().getEpochSecond() + ",v1=bad_signature";

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> verifier.verifyAndParse(payload, badHeader));
        assertEquals(400, ex.getStatusCode().value());
    }

    private String buildSignatureHeader(String payload, long timestamp) {
        String signature = HmacSignatureVerifier.hmacSha256Hex(WEBHOOK_SECRET, timestamp + "." + payload, "err");
        return "t=" + timestamp + ",v1=" + signature;
    }
}
