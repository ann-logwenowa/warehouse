package com.example.warehouse.dto;

import java.math.BigDecimal;

/**
 * Input for creating or updating a product.
 * Wrapper types (Long, Integer) are used on purpose: a missing JSON field arrives as null
 * and is reported by validation instead of silently becoming 0.
 */
public record ProductRequest(String sku,
                             String name,
                             Long categoryId,
                             Integer quantity,
                             BigDecimal purchasePrice,
                             BigDecimal salePrice) {
}