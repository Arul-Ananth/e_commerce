package com.ecommerce.platform.common.media;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MediaUrlResolverTest {

    private static final String AZURE_BLOB_BASE =
            "https://stecommercearul.blob.core.windows.net/product-images/";

    @Test
    void resolvesRelativeImagesPathAgainstAzureBlobBaseUrl() {
        String resolved = MediaUrlResolver.resolveMediaUrl("/images/laptop1.jpg", AZURE_BLOB_BASE);
        assertThat(resolved)
                .isEqualTo("https://stecommercearul.blob.core.windows.net/product-images/laptop1.jpg");
    }

    @Test
    void normalizesBaseUrlWithoutTrailingSlashAndAvoidsDoubleSlashes() {
        String resolved = MediaUrlResolver.resolveMediaUrl(
                "/images/earbuds1.jpg",
                "  https://stecommercearul.blob.core.windows.net/product-images  "
        );
        assertThat(resolved)
                .isEqualTo("https://stecommercearul.blob.core.windows.net/product-images/earbuds1.jpg");
    }

    @Test
    void returnsAlreadyAbsoluteUrlsUnchanged() {
        assertThat(MediaUrlResolver.resolveMediaUrl("https://cdn.example.com/p/1.jpg", AZURE_BLOB_BASE))
                .isEqualTo("https://cdn.example.com/p/1.jpg");
        assertThat(MediaUrlResolver.resolveMediaUrl("http://localhost:8080/images/1.jpg", AZURE_BLOB_BASE))
                .isEqualTo("http://localhost:8080/images/1.jpg");
    }

    @Test
    void fallsBackToDefaultImagesPrefixWhenBaseUrlIsBlankOrNull() {
        assertThat(MediaUrlResolver.resolveMediaUrl("/images/laptop1.jpg", ""))
                .isEqualTo("/images/laptop1.jpg");
        assertThat(MediaUrlResolver.resolveMediaUrl("/images/laptop1.jpg", "   "))
                .isEqualTo("/images/laptop1.jpg");
        assertThat(MediaUrlResolver.resolveMediaUrl("laptop1.jpg", null))
                .isEqualTo("/images/laptop1.jpg");
    }

    @Test
    void returnsNullOrBlankRawUrlAsIs() {
        assertThat(MediaUrlResolver.resolveMediaUrl(null, AZURE_BLOB_BASE)).isNull();
        assertThat(MediaUrlResolver.resolveMediaUrl("", AZURE_BLOB_BASE)).isEmpty();
        assertThat(MediaUrlResolver.resolveMediaUrl("   ", AZURE_BLOB_BASE)).isEqualTo("   ");
    }
}
