package com.example.warehouse.dto;

import com.example.warehouse.model.DocumentType;

import java.math.BigDecimal;

public record UserActivityRow(String username,
                              DocumentType type,
                              long documentCount,
                              long units,
                              BigDecimal value) {
}