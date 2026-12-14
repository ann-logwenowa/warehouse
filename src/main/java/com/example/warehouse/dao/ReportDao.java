package com.example.warehouse.dao;

import com.example.warehouse.dto.CategoryStockRow;
import com.example.warehouse.dto.ProductSalesRow;
import com.example.warehouse.dto.UserActivityRow;

import java.time.LocalDateTime;
import java.util.List;

/** Read-only analytical queries. All grouping and summing is done by the database. */
public interface ReportDao {

	/** One row per category, including categories without products. */
	List<CategoryStockRow> stockByCategory();

	/**
	 * Posted sales per product, best revenue first.
	 *
	 * @param from     start of the period, inclusive
	 * @param to       end of the period, exclusive
	 * @param minUnits products that sold fewer units are left out
	 * @param limit    maximum number of rows
	 */
	List<ProductSalesRow> salesByProduct(LocalDateTime from, LocalDateTime to,
	                                     long minUnits, int limit);

	/** Posted documents grouped by the user who created them and by document type. */
	List<UserActivityRow> activityByUser(LocalDateTime from, LocalDateTime to);
}