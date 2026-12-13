package com.example.warehouse.dto;

import java.math.BigDecimal;

/** One product line of a document, ready for display. */
public record DocumentItemView(long productId,
                               String sku,
                               String productName,
                               int quantity,
                               BigDecimal unitPrice,
                               BigDecimal lineTotal) {
}