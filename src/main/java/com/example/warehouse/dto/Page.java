package com.example.warehouse.dto;

import java.util.List;

/** One page of results plus the total number of matching rows. */
public record Page<T>(List<T> items, long totalItems, int page, int pageSize) {
}