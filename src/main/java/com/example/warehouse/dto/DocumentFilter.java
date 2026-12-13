package com.example.warehouse.dto;

import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;

/** Criteria for the document list. Null type or status means "any". Pages start at 1. */
public record DocumentFilter(DocumentType type, DocumentStatus status, int page, int pageSize) {
}