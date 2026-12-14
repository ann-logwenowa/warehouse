package com.example.warehouse.dto;

import java.util.List;

/**
 * A finished report. Every cell is a String (TEXT columns), a Long (COUNT columns) or a
 * BigDecimal (MONEY columns); a cell that has no meaningful value is an empty String.
 * The totals list has one cell per column.
 */
public record ReportTable(String title,
                          String subtitle,
                          List<ReportColumn> columns,
                          List<List<Object>> rows,
                          List<Object> totals) {
}