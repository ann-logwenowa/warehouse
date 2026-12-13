package com.example.warehouse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.warehouse.dto.ProductFilter;
import com.example.warehouse.dto.ProductRequest;
import com.example.warehouse.dto.ProductSortField;
import com.example.warehouse.dto.ProductView;
import com.example.warehouse.dto.SortDirection;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.Category;
import com.example.warehouse.model.Product;
import com.example.warehouse.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;

import java.math.BigDecimal;
import java.time.LocalDateTime;


class ProductServiceTest {
	private static final UserView ADMIN = new UserView(1, "admin", "Admin", Role.ADMIN, true);

	private InMemoryProductDao productDao;
	private Category category;
	private ProductService service;

	@BeforeEach
	void setUp() {
		InMemoryCategoryDao categoryDao = new InMemoryCategoryDao();
		category = categoryDao.insert(new Category(0, "Beverages", null));
		productDao = new InMemoryProductDao();
		service = new ProductServiceImpl(productDao, categoryDao, new AccessControl());
	}

	private ProductRequest request(String sku, String purchasePrice, String salePrice) {
		return new ProductRequest(sku, "Cola 0.5L", category.id(),
				new BigDecimal(purchasePrice), new BigDecimal(salePrice));
	}

	@Test
	void createNormalizesSkuAndScalesPrices() {
		ProductView view = service.create(ADMIN, request(" sku-001 ", "0.8", "1.5"));

		assertEquals("SKU-001", view.sku());
		assertEquals(new BigDecimal("0.80"), view.purchasePrice());
		assertEquals(new BigDecimal("1.50"), view.salePrice());
		assertEquals(0, view.quantity());
		assertEquals("Beverages", view.categoryName());
	}

	@ParameterizedTest
	@ValueSource(strings = {"ab", "SKU_001", "SKU 001", "артикул-1"})
	void createRejectsInvalidSku(String sku) {
		assertThrows(ValidationException.class,
				() -> service.create(ADMIN, request(sku, "0.80", "1.50")));
	}

	@ParameterizedTest
	@ValueSource(strings = {"-1", "0.001", "99999999999"})
	void createRejectsInvalidPurchasePrice(String price) {
		assertThrows(ValidationException.class,
				() -> service.create(ADMIN, request("SKU-001", price, "1.50")));
	}

	@Test
	void createRejectsSalePriceBelowPurchasePrice() {
		assertThrows(ValidationException.class,
				() -> service.create(ADMIN, request("SKU-001", "2.00", "1.50")));
	}

	@Test
	void createRejectsUnknownCategory() {
		ProductRequest request = new ProductRequest("SKU-001", "Cola", 999L,
				new BigDecimal("0.80"), new BigDecimal("1.50"));

		assertThrows(EntityNotFoundException.class, () -> service.create(ADMIN, request));
	}

	@Test
	void createRejectsMissingFields() {
		ProductRequest request = new ProductRequest("SKU-001", "Cola", null, null, null);

		assertThrows(ValidationException.class, () -> service.create(ADMIN, request));
	}

	@Test
	void createRejectsDuplicateSku() {
		service.create(ADMIN, request("SKU-001", "0.80", "1.50"));

		assertThrows(DuplicateEntityException.class,
				() -> service.create(ADMIN, request("SKU-001", "0.90", "1.60")));
	}

	@Test
	void getReturnsViewWithCategoryName() {
		ProductView created = service.create(ADMIN, request("SKU-001", "0.80", "1.50"));

		assertEquals(created, service.get(ADMIN, created.id()));
	}

	@Test
	void updateKeepsStockQuantity() {
		Product stored = productDao.insert(new Product(0, "SKU-001", "Cola", category.id(), 20,
				new BigDecimal("0.80"), new BigDecimal("1.50"), LocalDateTime.now()));
		ProductRequest change = new ProductRequest("SKU-001", "Cola Zero", category.id(),
				new BigDecimal("0.90"), new BigDecimal("1.60"));

		ProductView updated = service.update(ADMIN, stored.id(), change);

		assertEquals("Cola Zero", updated.name());
		assertEquals(20, updated.quantity());
		assertEquals(20, productDao.findById(stored.id()).orElseThrow().quantity());
	}

	@Test
	void updateThrowsWhenProductMissing() {
		assertThrows(EntityNotFoundException.class,
				() -> service.update(ADMIN, 42, request("SKU-001", "0.80", "1.50")));
	}

	@Test
	void deleteThrowsWhenProductMissing() {
		assertThrows(EntityNotFoundException.class, () -> service.delete(ADMIN, 42));
	}

	@Test
	void searchTrimsTextAndAppliesDefaults() {
		service.search(ADMIN, new ProductFilter("  cola  ", null, null, null, false,
				null, null, 1, 20));

		ProductFilter used = productDao.lastFilter();
		assertEquals("cola", used.search());
		assertEquals(ProductSortField.NAME, used.sortBy());
		assertEquals(SortDirection.ASC, used.sortDirection());
	}

	@Test
	void searchRejectsInvalidPriceRange() {
		ProductFilter filter = new ProductFilter(null, null, new BigDecimal("5.00"),
				new BigDecimal("1.00"), false, null, null, 1, 20);

		assertThrows(ValidationException.class, () -> service.search(ADMIN, filter));
	}

	@ParameterizedTest
	@CsvSource({"0,10", "1,0", "1,101"})
	void searchRejectsInvalidPaging(int page, int pageSize) {
		ProductFilter filter = new ProductFilter(null, null, null, null, false,
				null, null, page, pageSize);

		assertThrows(ValidationException.class, () -> service.search(ADMIN, filter));
	}
}