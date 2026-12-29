package com.ecommerce.platform.catalog;

import com.ecommerce.platform.common.dto.PageResponse;
import com.ecommerce.platform.modules.catalog.dto.response.ProductListItemResponse;
import com.ecommerce.platform.modules.catalog.dto.response.ProductResponse;
import com.ecommerce.platform.modules.catalog.model.Product;
import com.ecommerce.platform.modules.catalog.repository.ProductImageRow;
import com.ecommerce.platform.modules.catalog.repository.ProductRepository;
import com.ecommerce.platform.modules.catalog.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProductServiceMediaUrlTest {

    private static final String AZURE_BLOB_BASE =
            "https://stecommercearul.blob.core.windows.net/product-images/";

    @Test
    void resolvesImagesAcrossListDetailAndPrimaryImageLookups() {
        ProductRepository productRepository = mock(ProductRepository.class);
        ProductService productService = new ProductService(productRepository, AZURE_BLOB_BASE);

        Product product = new Product();
        product.setId(1L);
        product.setName("Pro Laptop");
        product.setDescription("Fast laptop");
        product.setCategory("Electronics");
        product.setPrice(new BigDecimal("1299.99"));
        product.setImages(List.of("/images/laptop1.jpg", "https://cdn.example.com/custom.jpg"));

        when(productRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(product)));
        when(productRepository.findImageRowsByProductIds(List.of(1L))).thenReturn(List.of(
                new ProductImageRow(1L, "/images/laptop1.jpg"),
                new ProductImageRow(1L, "https://cdn.example.com/custom.jpg")
        ));
        when(productRepository.findDetailedById(1L)).thenReturn(Optional.of(product));

        PageResponse<ProductListItemResponse> listResponse = productService.getProducts(null, 0, 10);
        assertThat(listResponse.items()).hasSize(1);
        assertThat(listResponse.items().getFirst().images()).containsExactly(
                "https://stecommercearul.blob.core.windows.net/product-images/laptop1.jpg",
                "https://cdn.example.com/custom.jpg"
        );

        ProductResponse detailResponse = productService.getProductById(1L);
        assertThat(detailResponse.images()).containsExactly(
                "https://stecommercearul.blob.core.windows.net/product-images/laptop1.jpg",
                "https://cdn.example.com/custom.jpg"
        );

        Map<Long, String> primaryImages = productService.getPrimaryImagesByProductIds(List.of(1L));
        assertThat(primaryImages.get(1L))
                .isEqualTo("https://stecommercearul.blob.core.windows.net/product-images/laptop1.jpg");
    }
}
