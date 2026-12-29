package com.ecommerce.platform.common.media;

public final class MediaUrlResolver {

    private static final String DEFAULT_BASE_URL = "/images/";

    private MediaUrlResolver() {
    }

    public static String normalizeBaseUrl(String mediaPublicBaseUrl) {
        if (mediaPublicBaseUrl == null || mediaPublicBaseUrl.isBlank()) {
            return DEFAULT_BASE_URL;
        }
        String trimmed = mediaPublicBaseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed + "/";
    }

    public static String resolveMediaUrl(String raw, String mediaPublicBaseUrl) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String trimmedRaw = raw.trim();
        if (trimmedRaw.startsWith("http://") || trimmedRaw.startsWith("https://")) {
            return trimmedRaw;
        }
        String normalizedBase = normalizeBaseUrl(mediaPublicBaseUrl);
        String relative = trimmedRaw;
        while (relative.startsWith("/")) {
            relative = relative.substring(1);
        }
        if (relative.startsWith("images/")) {
            relative = relative.substring("images/".length());
        }
        return normalizedBase + relative;
    }
}
