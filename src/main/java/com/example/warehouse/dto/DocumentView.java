package com.example.warehouse.dto;

import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** A full document with its lines. */
public record DocumentView(long id,
                           DocumentType type,
                           DocumentStatus status,
                           String createdBy,
                           LocalDateTime createdAt,
                           LocalDateTime postedAt,
                           String note,
                           List<DocumentItemView> items,
                           BigDecimal total) {
}