package com.example.warehouse.dto;

import com.example.warehouse.model.DocumentType;

import java.util.List;

/** Input for creating a draft together with all its lines in one step. */
public record DocumentWithItemsRequest(DocumentType type, String note,
                                       List<DocumentItemRequest> items) {
}