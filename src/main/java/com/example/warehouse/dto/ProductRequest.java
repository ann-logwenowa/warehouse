package com.example.warehouse.dto;

import java.math.BigDecimal;

/**
 * Input for creating or updating a product.
 * Stock quantity is deliberately absent: it changes only through stock documents.
 * Wrapper types (Long) are used on purpose: a missing JSON field arrives as null
 * and is reported by validation instead of silently becoming 0.
 */
public record ProductRequest(String sku,
                             String name,
                             Long categoryId,
                             BigDecimal purchasePrice,
                             BigDecimal salePrice) {
}