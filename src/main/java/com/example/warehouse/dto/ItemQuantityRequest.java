package com.example.warehouse.dto;

/** Input for changing the quantity of an existing document line. */
public record ItemQuantityRequest(Integer quantity) {
}