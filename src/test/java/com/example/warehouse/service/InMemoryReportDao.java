package com.example.warehouse.service;

import com.example.warehouse.dao.ReportDao;
import com.example.warehouse.dto.CategoryStockRow;
import com.example.warehouse.dto.ProductSalesRow;
import com.example.warehouse.dto.UserActivityRow;

import java.time.LocalDateTime;
import java.util.List;

/** Hand-written test double: returns rows prepared by the test and remembers the parameters. */
final class InMemoryReportDao implements ReportDao {

	List<CategoryStockRow> categoryRows = List.of();
	List<ProductSalesRow> salesRows = List.of();
	List<UserActivityRow> activityRows = List.of();

	LocalDateTime lastFrom;
	LocalDateTime lastTo;
	long lastMinUnits;
	int lastLimit;

	@Override
	public List<CategoryStockRow> stockByCategory() {
		return categoryRows;
	}

	@Override
	public List<ProductSalesRow> salesByProduct(LocalDateTime from, LocalDateTime to,
	                                            long minUnits, int limit) {
		lastFrom = from;
		lastTo = to;
		lastMinUnits = minUnits;
		lastLimit = limit;
		return salesRows;
	}

	@Override
	public List<UserActivityRow> activityByUser(LocalDateTime from, LocalDateTime to) {
		lastFrom = from;
		lastTo = to;
		return activityRows;
	}
}