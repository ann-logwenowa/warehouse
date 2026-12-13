package com.example.warehouse.dto;

import java.math.BigDecimal;

/**
 * Search criteria for the product list. Null criteria are ignored.
 * Page numbers start at 1. Values are checked by the service layer before reaching the DAO.
 */
public record ProductFilter(String search,
                            Long categoryId,
                            BigDecimal minSalePrice,
                            BigDecimal maxSalePrice,
                            boolean inStockOnly,
                            ProductSortField sortBy,
                            SortDirection sortDirection,
                            int page,
                            int pageSize) {
}