package com.example.warehouse.dto;

import java.math.BigDecimal;

public record ProductSalesRow(String sku,
                              String productName,
                              String categoryName,
                              long documentCount,
                              long units,
                              BigDecimal revenue,
                              BigDecimal averageUnitPrice) {
}