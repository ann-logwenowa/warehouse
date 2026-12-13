package com.example.warehouse.dto;

/** Fields a product list may be sorted by. Anything else is impossible by construction. */
public enum ProductSortField {
	SKU,
	NAME,
	CATEGORY,
	QUANTITY,
	PURCHASE_PRICE,
	SALE_PRICE
}