package com.ecommerce.platform.modules.catalog.api;

import com.ecommerce.platform.modules.catalog.model.Discount;
import com.ecommerce.platform.modules.catalog.model.Product;
import com.ecommerce.platform.modules.catalog.repository.ProductRepository;
import com.ecommerce.platform.modules.catalog.service.ProductService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CatalogApi {

    private final ProductRepository productRepository;
    private final ProductService productService;

    public CatalogApi(ProductRepository productRepository, ProductService productService) {
        this.productRepository = productRepository;
        this.productService = productService;
    }

    @Transactional(readOnly = true)
    public Map<Long, CatalogCartProduct> getProductsForCart(List<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Set<Long> requested = productIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        return productRepository.findAllById(requested).stream()
                .collect(Collectors.toMap(
                        Product::getId,
                        this::toCartProduct,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));
    }

    @Transactional(readOnly = true)
    public void requireProductExists(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
        }
    }

    @Transactional(readOnly = true)
    public CatalogDiscount getBestActiveDiscount(Long productId) {
        LocalDate today = LocalDate.now();
        Product product = productRepository.findForCartMutationById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        return product.getDiscounts().stream()
                .filter(discount -> discount.isActiveOn(today))
                .max(Comparator.comparing(Discount::getPercentage))
                .map(this::toDiscount)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public CatalogDiscount getActiveDiscount(Long productId, Long discountId) {
        LocalDate today = LocalDate.now();
        Product product = productRepository.findForCartMutationById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        return product.getDiscounts().stream()
                .filter(discount -> discount.getId().equals(discountId))
                .filter(discount -> discount.isActiveOn(today))
                .findFirst()
                .map(this::toDiscount)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or inactive discount"));
    }

    @Transactional(readOnly = true)
    public Map<Long, CatalogDiscount> getDiscountsById(List<Long> discountIds) {
        if (discountIds.isEmpty()) {
            return Map.of();
        }
        Set<Long> requested = discountIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CatalogDiscount> discounts = new LinkedHashMap<>();
        for (Product product : productRepository.findProductsWithDiscountIds(requested)) {
            for (Discount discount : product.getDiscounts()) {
                if (requested.contains(discount.getId())) {
                    discounts.put(discount.getId(), toDiscount(discount));
                }
            }
        }
        return discounts;
    }

    public Map<Long, String> getPrimaryImagesByProductIds(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        List<Long> canonicalIds = productIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        return productService.getPrimaryImagesByProductIds(canonicalIds);
    }

    private CatalogCartProduct toCartProduct(Product product) {
        return new CatalogCartProduct(product.getId(), product.getName(), product.getPrice());
    }

    private CatalogDiscount toDiscount(Discount discount) {
        return new CatalogDiscount(
                discount.getId(),
                discount.getDescription(),
                discount.getPercentage(),
                discount.getStartDate(),
                discount.getEndDate()
        );
    }
}
