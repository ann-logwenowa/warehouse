package com.example.warehouse.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.CategoryStockRow;
import com.example.warehouse.dto.ColumnType;
import com.example.warehouse.dto.ProductSalesRow;
import com.example.warehouse.dto.ReportTable;
import com.example.warehouse.dto.UserActivityRow;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.AccessDeniedException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.DocumentType;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.service.impl.ReportServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

class ReportServiceTest {

	private static final UserView ADMIN = new UserView(1, "admin", "Admin", Role.ADMIN, true);
	private static final UserView KEEPER =
			new UserView(2, "keeper", "Keeper", Role.STOREKEEPER, true);
	/** The "today" of every test: 2026-12-14. */
	private static final Clock CLOCK =
			Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC);

	private InMemoryReportDao dao;
	private ReportService service;

	@BeforeEach
	void setUp() {
		dao = new InMemoryReportDao();
		service = new ReportServiceImpl(dao, new AccessControl(), CLOCK);
	}

	@Test
	void stockByCategoryBuildsRowsAndTotals() {
		dao.categoryRows = List.of(
				new CategoryStockRow("Beverages", 2, 30, new BigDecimal("24.00"),
						new BigDecimal("45.00"), new BigDecimal("1.95")),
				new CategoryStockRow("Snacks", 1, 10, new BigDecimal("9.00"),
						new BigDecimal("19.90"), new BigDecimal("1.99")));

		ReportTable table = service.stockByCategory(KEEPER);

		assertEquals(6, table.columns().size());
		assertEquals(ColumnType.MONEY, table.columns().get(3).type());
		assertEquals(List.of("Beverages", 2L, 30L, new BigDecimal("24.00"),
				new BigDecimal("45.00"), new BigDecimal("1.95")), table.rows().get(0));
		assertEquals(List.of("Total", 3L, 40L, new BigDecimal("33.00"),
				new BigDecimal("64.90"), ""), table.totals());
	}

	@Test
	void stockByCategoryWithoutCategoriesHasZeroTotals() {
		ReportTable table = service.stockByCategory(KEEPER);

		assertTrue(table.rows().isEmpty());
		assertEquals(List.of("Total", 0L, 0L, new BigDecimal("0.00"),
				new BigDecimal("0.00"), ""), table.totals());
	}

	@Test
	void topProductsBuildsRowsAndLeavesDocumentTotalEmpty() {
		dao.salesRows = List.of(
				new ProductSalesRow("SKU-001", "Cola 0.5L", "Beverages", 3, 12,
						new BigDecimal("18.00"), new BigDecimal("1.50")),
				new ProductSalesRow("SKU-004", "Cookies", "Snacks", 1, 4,
						new BigDecimal("4.80"), new BigDecimal("1.20")));

		ReportTable table = service.topProducts(KEEPER, null, null, null);

		assertEquals(7, table.columns().size());
		assertEquals(List.of("SKU-001", "Cola 0.5L", "Beverages", 3L, 12L,
				new BigDecimal("18.00"), new BigDecimal("1.50")), table.rows().get(0));
		assertEquals(List.of("Total", "", "", "", 16L, new BigDecimal("22.80"), ""),
				table.totals());
	}

	@Test
	void activityByUserBuildsRowsAndTotals() {
		dao.activityRows = List.of(
				new UserActivityRow("admin", DocumentType.RECEIPT, 2, 50, new BigDecimal("40.00")),
				new UserActivityRow("keeper", DocumentType.SALE, 3, 9, new BigDecimal("13.50")));

		ReportTable table = service.activityByUser(ADMIN, null, null);

		assertEquals(List.of("admin", "RECEIPT", 2L, 50L, new BigDecimal("40.00")),
				table.rows().get(0));
		assertEquals(List.of("Total", "", 5L, 59L, new BigDecimal("53.50")), table.totals());
	}

	@Test
	void everyReportRequiresLogin() {
		assertThrows(AccessDeniedException.class, () -> service.stockByCategory(null));
		assertThrows(AccessDeniedException.class,
				() -> service.topProducts(null, null, null, null));
		assertThrows(AccessDeniedException.class,
				() -> service.activityByUser(null, null, null));
	}

	@Test
	void activityReportIsForAdministratorsOnly() {
		assertThrows(AccessDeniedException.class,
				() -> service.activityByUser(KEEPER, null, null));
		assertDoesNotThrow(() -> service.activityByUser(ADMIN, null, null));
	}

	@Test
	void periodDefaultsToTheLastThirtyDaysIncludingToday() {
		service.topProducts(KEEPER, null, null, null);

		assertEquals(LocalDateTime.of(2026, 11, 15, 0, 0), dao.lastFrom);
		assertEquals(LocalDateTime.of(2026, 12, 15, 0, 0), dao.lastTo);
		assertEquals(1, dao.lastMinUnits);
		assertEquals(50, dao.lastLimit);
	}

	@Test
	void explicitPeriodIncludesTheWholeLastDay() {
		service.topProducts(KEEPER, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 3L);

		assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), dao.lastFrom);
		assertEquals(LocalDateTime.of(2026, 12, 6, 0, 0), dao.lastTo);
		assertEquals(3, dao.lastMinUnits);
	}

	@Test
	void onlyEndDateGivenStartsThirtyDaysBeforeIt() {
		service.activityByUser(ADMIN, null, LocalDate.of(2026, 6, 30));

		assertEquals(LocalDateTime.of(2026, 6, 1, 0, 0), dao.lastFrom);
		assertEquals(LocalDateTime.of(2026, 7, 1, 0, 0), dao.lastTo);
	}

	@Test
	void subtitleStatesThePeriodThatWasUsed() {
		ReportTable table = service.topProducts(KEEPER, null, null, null);

		assertTrue(table.subtitle().contains("2026-11-15"));
		assertTrue(table.subtitle().contains("2026-12-14"));
	}

	@Test
	void rejectsStartDateAfterEndDate() {
		assertThrows(ValidationException.class, () -> service.topProducts(KEEPER,
				LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1), null));
	}

	@Test
	void acceptsPeriodOfExactlyThreeHundredSixtySixDays() {
		assertDoesNotThrow(() -> service.topProducts(KEEPER,
				LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), null));
	}

	@Test
	void rejectsPeriodLongerThanThreeHundredSixtySixDays() {
		assertThrows(ValidationException.class, () -> service.topProducts(KEEPER,
				LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 2), null));
	}

	@Test
	void rejectsDatesOutsideTheSupportedRange() {
		assertThrows(ValidationException.class, () -> service.topProducts(KEEPER,
				LocalDate.of(1999, 12, 31), LocalDate.of(2000, 1, 5), null));
		assertThrows(ValidationException.class, () -> service.activityByUser(ADMIN,
				LocalDate.of(2100, 12, 25), LocalDate.of(2101, 1, 5)));
	}

	@ParameterizedTest
	@ValueSource(longs = {0, -1, 1_000_001})
	void rejectsInvalidMinimumUnits(long minUnits) {
		assertThrows(ValidationException.class,
				() -> service.topProducts(KEEPER, null, null, minUnits));
	}
}