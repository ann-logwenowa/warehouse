package com.example.warehouse.dto;

import java.math.BigDecimal;

public record CategoryStockRow(String categoryName,
                               long productCount,
                               long totalUnits,
                               BigDecimal purchaseValue,
                               BigDecimal retailValue,
                               BigDecimal averageSalePrice) {
}