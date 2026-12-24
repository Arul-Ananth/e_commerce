package com.ecommerce.platform.modules.checkout.payment.core;

public final class WebhookPayloadUtils {

    private WebhookPayloadUtils() {
    }

    public static String blankToNull(String value) {
        if (value == null || value.isBlank() || "null".equalsIgnoreCase(value)) {
            return null;
        }
        return value;
    }

    public static Long parseLongOrNull(String rawValue) {
        String value = blankToNull(rawValue);
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
