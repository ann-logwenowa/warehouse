package com.example.warehouse.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A catalog item (row of the products table). Prices are exact decimals, never double. */
public record Product(long id,
                      String sku,
                      String name,
                      long categoryId,
                      int quantity,
                      BigDecimal purchasePrice,
                      BigDecimal salePrice,
                      LocalDateTime createdAt) {
}