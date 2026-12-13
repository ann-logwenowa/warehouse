package com.example.warehouse.dto;

import java.math.BigDecimal;

/** A product row prepared for display, including the category name. */
public record ProductView(long id,
                          String sku,
                          String name,
                          long categoryId,
                          String categoryName,
                          int quantity,
                          BigDecimal purchasePrice,
                          BigDecimal salePrice) {
}