package com.example.warehouse.dto;

/** Input for creating or updating a category. */
public record CategoryRequest(String name, String description) {
}