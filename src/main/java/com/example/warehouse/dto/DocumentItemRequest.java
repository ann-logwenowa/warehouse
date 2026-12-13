package com.example.warehouse.dto;

/** Input for adding a product line to a draft. The price is taken from the catalog. */
public record DocumentItemRequest(Long productId, Integer quantity) {
}