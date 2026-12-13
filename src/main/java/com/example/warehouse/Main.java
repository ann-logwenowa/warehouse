package com.example.warehouse;

import com.example.warehouse.config.AppConfig;
import com.example.warehouse.dao.CategoryDao;
import com.example.warehouse.dao.ProductDao;
import com.example.warehouse.dao.jdbc.ConnectionFactory;
import com.example.warehouse.dao.jdbc.DatabaseInitializer;
import com.example.warehouse.dao.jdbc.JdbcCategoryDao;
import com.example.warehouse.dao.jdbc.JdbcProductDao;
import com.example.warehouse.dto.*;
import com.example.warehouse.exception.WarehouseException;
import com.example.warehouse.model.Category;
import com.example.warehouse.model.Product;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Main {

	private static final Logger LOG = Logger.getLogger(Main.class.getName());

	private static void show(ProductDao dao, ProductFilter filter) {
		Page<ProductView> page = dao.search(filter);
		LOG.info("total=" + page.totalItems() + ", page=" + page.page());
		page.items().forEach(item -> LOG.info("  " + item));
	}

	public static void main(String[] args) {
		try {
			AppConfig config = AppConfig.load(Path.of("config.properties"));
			ConnectionFactory connectionFactory = new ConnectionFactory(config);
			new DatabaseInitializer(connectionFactory).initialize();
			CategoryDao categoryDao = new JdbcCategoryDao(connectionFactory);
			ProductDao productDao = new JdbcProductDao(connectionFactory);

			Category beverages = categoryDao.insert(new Category(0, "Beverages", null));
			Category snacks = categoryDao.insert(new Category(0, "Snacks", null));
			LocalDateTime now = LocalDateTime.now();
			productDao.insert(new Product(0, "SKU-001", "Cola 0.5L", beverages.id(), 20,
					new BigDecimal("0.80"), new BigDecimal("1.50"), now));
			productDao.insert(new Product(0, "SKU-002", "Orange Juice 1L", beverages.id(), 0,
					new BigDecimal("1.20"), new BigDecimal("2.40"), now));
			productDao.insert(new Product(0, "SKU-003", "Potato Chips", snacks.id(), 15,
					new BigDecimal("0.90"), new BigDecimal("1.99"), now));
			productDao.insert(new Product(0, "SKU-004", "Chocolate Bar", snacks.id(), 5,
					new BigDecimal("0.40"), new BigDecimal("0.99"), now));
			productDao.insert(new Product(0, "SKU-005", "Mineral Water", beverages.id(), 50,
					new BigDecimal("0.25"), new BigDecimal("0.70"), now));
			productDao.insert(new Product(0, "SKU-006", "Печенье овсяное", snacks.id(), 8,
					new BigDecimal("0.60"), new BigDecimal("1.20"), now));

			LOG.info("--- text 'cola' (case-insensitive) ---");
			show(productDao, new ProductFilter("cola", null, null, null, false,
					ProductSortField.NAME, SortDirection.ASC, 1, 10));
			LOG.info("--- all, by sale price DESC, page 2 of size 2 ---");
			show(productDao, new ProductFilter(null, null, null, null, false,
					ProductSortField.SALE_PRICE, SortDirection.DESC, 2, 2));
			LOG.info("--- beverages in stock ---");
			show(productDao, new ProductFilter(null, beverages.id(), null, null, true,
					ProductSortField.QUANTITY, SortDirection.DESC, 1, 10));
			LOG.info("--- price from 1.00 to 2.50 ---");
			show(productDao, new ProductFilter(null, null, new BigDecimal("1.00"), new BigDecimal("2.50"),
					false, ProductSortField.SALE_PRICE, SortDirection.ASC, 1, 10));
			LOG.info("--- cyrillic text 'ПЕЧЕНЬЕ' ---");
			show(productDao, new ProductFilter("ПЕЧЕНЬЕ", null, null, null, false,
					ProductSortField.NAME, SortDirection.ASC, 1, 10));
			LOG.info("--- text '%' must match nothing ---");
			show(productDao, new ProductFilter("%", null, null, null, false,
					ProductSortField.NAME, SortDirection.ASC, 1, 10));


			Category category = categoryDao.insert(new Category(0, "Beverages", "Drinks"));
			LOG.info("Saved category: " + category);

			Product product = productDao.insert(new Product(0, "SKU-001", "Cola 0.5L", category.id(), 0,
					new BigDecimal("0.80"), new BigDecimal("1.50"), LocalDateTime.now()));
			LOG.info("Saved product: " + productDao.findById(product.id()).orElseThrow());
			LOG.info("Application is ready");
		} catch (WarehouseException e) {
			LOG.log(Level.SEVERE, "Application failed to start: " + e.getMessage(), e);
		}


	}
}