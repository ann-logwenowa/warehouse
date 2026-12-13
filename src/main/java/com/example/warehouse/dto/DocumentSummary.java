package com.example.warehouse.dto;

import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A document row for the list screen. */
public record DocumentSummary(long id,
                              DocumentType type,
                              DocumentStatus status,
                              String createdBy,
                              LocalDateTime createdAt,
                              LocalDateTime postedAt,
                              String note,
                              int itemCount,
                              BigDecimal total) {
}