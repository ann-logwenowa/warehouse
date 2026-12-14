package com.example.warehouse.service.impl;

import com.example.warehouse.dao.ReportDao;
import com.example.warehouse.dto.CategoryStockRow;
import com.example.warehouse.dto.ColumnType;
import com.example.warehouse.dto.ProductSalesRow;
import com.example.warehouse.dto.ReportColumn;
import com.example.warehouse.dto.ReportTable;
import com.example.warehouse.dto.UserActivityRow;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.service.ReportService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import java.util.logging.Logger;

public final class ReportServiceImpl implements ReportService {

	private static final Logger LOG = Logger.getLogger(ReportServiceImpl.class.getName());
	private static final int DEFAULT_PERIOD_DAYS = 30;
	private static final int MAX_PERIOD_DAYS = 366;
	private static final long DEFAULT_MIN_UNITS = 1;
	private static final long MAX_MIN_UNITS = 1_000_000;
	private static final int TOP_PRODUCTS_LIMIT = 50;
	private static final LocalDate EARLIEST_DATE = LocalDate.of(2000, 1, 1);
	private static final LocalDate LATEST_DATE = LocalDate.of(2100, 12, 31);
	private static final String TOTAL = "Total";

	private final ReportDao reportDao;
	private final AccessControl accessControl;
	private final Clock clock;

	public ReportServiceImpl(ReportDao reportDao, AccessControl accessControl, Clock clock) {
		this.reportDao = reportDao;
		this.accessControl = accessControl;
		this.clock = clock;
	}

	/** A validated period of whole days; both ends are included. */
	private record DateRange(LocalDate from, LocalDate to) {

		LocalDateTime start() {
			return from.atStartOfDay();
		}

		/** The first moment after the last day, so the whole last day is included. */
		LocalDateTime endExclusive() {
			return to.plusDays(1).atStartOfDay();
		}

		String describe() {
			return "Period: " + from + " – " + to;
		}
	}

	@Override
	public ReportTable stockByCategory(UserView actor) {
		accessControl.requireAuthenticated(actor);
		List<CategoryStockRow> rows = reportDao.stockByCategory();
		LOG.info("Report built: stock-by-category by " + actor.username());

		return new ReportTable(
				"Stock value by category",
				"Valued at the current catalog prices",
				List.of(new ReportColumn("Category", ColumnType.TEXT),
						new ReportColumn("Products", ColumnType.COUNT),
						new ReportColumn("Units in stock", ColumnType.COUNT),
						new ReportColumn("Purchase value", ColumnType.MONEY),
						new ReportColumn("Retail value", ColumnType.MONEY),
						new ReportColumn("Average sale price", ColumnType.MONEY)),
				rows.stream().map(row -> List.<Object>of(row.categoryName(), row.productCount(),
						row.totalUnits(), row.purchaseValue(), row.retailValue(),
						row.averageSalePrice())).toList(),
				// An average of averages would be meaningless, so that cell stays empty.
				List.of(TOTAL,
						sumCount(rows, CategoryStockRow::productCount),
						sumCount(rows, CategoryStockRow::totalUnits),
						sumMoney(rows, CategoryStockRow::purchaseValue),
						sumMoney(rows, CategoryStockRow::retailValue),
						""));
	}

	@Override
	public ReportTable topProducts(UserView actor, LocalDate from, LocalDate to, Long minUnits) {
		accessControl.requireAuthenticated(actor);
		DateRange range = resolve(from, to);
		long threshold = minUnits == null ? DEFAULT_MIN_UNITS : minUnits;
		if (threshold < 1 || threshold > MAX_MIN_UNITS) {
			throw new ValidationException(
					"Minimum units must be between 1 and " + MAX_MIN_UNITS);
		}
		List<ProductSalesRow> rows = reportDao.salesByProduct(
				range.start(), range.endExclusive(), threshold, TOP_PRODUCTS_LIMIT);
		LOG.info("Report built: top-products by " + actor.username());

		return new ReportTable(
				"Best-selling products",
				range.describe() + ". Posted sales only, products with at least " + threshold
						+ " unit(s) sold, top " + TOP_PRODUCTS_LIMIT + " by revenue",
				List.of(new ReportColumn("SKU", ColumnType.TEXT),
						new ReportColumn("Product", ColumnType.TEXT),
						new ReportColumn("Category", ColumnType.TEXT),
						new ReportColumn("Documents", ColumnType.COUNT),
						new ReportColumn("Units sold", ColumnType.COUNT),
						new ReportColumn("Revenue", ColumnType.MONEY),
						new ReportColumn("Average unit price", ColumnType.MONEY)),
				rows.stream().map(row -> List.<Object>of(row.sku(), row.productName(),
						row.categoryName(), row.documentCount(), row.units(), row.revenue(),
						row.averageUnitPrice())).toList(),
				// One document can contain several products, so summing per-product document
				// counts would count it more than once: that cell stays empty.
				List.of(TOTAL, "", "", "",
						sumCount(rows, ProductSalesRow::units),
						sumMoney(rows, ProductSalesRow::revenue),
						""));
	}

	@Override
	public ReportTable activityByUser(UserView actor, LocalDate from, LocalDate to) {
		accessControl.requireRole(actor, Role.ADMIN);
		DateRange range = resolve(from, to);
		List<UserActivityRow> rows = reportDao.activityByUser(range.start(), range.endExclusive());
		LOG.info("Report built: user-activity by " + actor.username());

		return new ReportTable(
				"Posted documents by author",
				range.describe() + ". Posted documents only, grouped by who created them",
				List.of(new ReportColumn("User", ColumnType.TEXT),
						new ReportColumn("Document type", ColumnType.TEXT),
						new ReportColumn("Documents", ColumnType.COUNT),
						new ReportColumn("Units", ColumnType.COUNT),
						new ReportColumn("Value", ColumnType.MONEY)),
				rows.stream().map(row -> List.<Object>of(row.username(), row.type().name(),
						row.documentCount(), row.units(), row.value())).toList(),
				// A document has exactly one author and one type, so these counts do not overlap.
				List.of(TOTAL, "",
						sumCount(rows, UserActivityRow::documentCount),
						sumCount(rows, UserActivityRow::units),
						sumMoney(rows, UserActivityRow::value)));
	}

	private DateRange resolve(LocalDate from, LocalDate to) {
		LocalDate end = to == null ? LocalDate.now(clock) : to;
		LocalDate start = from == null ? end.minusDays(DEFAULT_PERIOD_DAYS - 1L) : from;
		if (start.isBefore(EARLIEST_DATE) || end.isAfter(LATEST_DATE)) {
			throw new ValidationException("Dates must be between " + EARLIEST_DATE
					+ " and " + LATEST_DATE);
		}
		if (start.isAfter(end)) {
			throw new ValidationException("Start date must not be after end date");
		}
		if (ChronoUnit.DAYS.between(start, end) >= MAX_PERIOD_DAYS) {
			throw new ValidationException(
					"Period must not be longer than " + MAX_PERIOD_DAYS + " days");
		}
		return new DateRange(start, end);
	}

	private static <T> long sumCount(List<T> rows, ToLongFunction<T> getter) {
		return rows.stream().mapToLong(getter).sum();
	}

	private static <T> BigDecimal sumMoney(List<T> rows, Function<T, BigDecimal> getter) {
		return rows.stream().map(getter)
				.reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(2, RoundingMode.HALF_UP);
	}
}