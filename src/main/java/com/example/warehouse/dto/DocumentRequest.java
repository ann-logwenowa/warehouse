package com.example.warehouse.dto;

import com.example.warehouse.model.DocumentType;

/** Input for creating a draft document. */
public record DocumentRequest(DocumentType type, String note) {
}