package com.ecommerce.platform.modules.checkout.payment.core;

import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

public final class HmacSignatureVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";

    private HmacSignatureVerifier() {
    }

    public static String hmacSha256Hex(String secret, String payload, String errorMessage) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new ResponseStatusException(BAD_REQUEST, errorMessage);
        }
    }

    public static boolean matchesHex(String expectedHex, String actualHex) {
        if (expectedHex == null || actualHex == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedHex.getBytes(StandardCharsets.UTF_8),
                actualHex.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static boolean matchesAnyHex(String expectedHex, List<String> candidates) {
        if (expectedHex == null || candidates == null || candidates.isEmpty()) {
            return false;
        }
        for (String candidate : candidates) {
            if (matchesHex(expectedHex, candidate)) {
                return true;
            }
        }
        return false;
    }
}
