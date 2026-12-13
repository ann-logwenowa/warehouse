package com.example.warehouse;

import com.example.warehouse.config.AppConfig;
import com.example.warehouse.dao.CategoryDao;
import com.example.warehouse.dao.ProductDao;
import com.example.warehouse.dao.jdbc.ConnectionFactory;
import com.example.warehouse.dao.jdbc.DatabaseInitializer;
import com.example.warehouse.dao.jdbc.JdbcCategoryDao;
import com.example.warehouse.dao.jdbc.JdbcProductDao;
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

	public static void main(String[] args) {
		try {
			AppConfig config = AppConfig.load(Path.of("config.properties"));
			ConnectionFactory connectionFactory = new ConnectionFactory(config);
			new DatabaseInitializer(connectionFactory).initialize();
			CategoryDao categoryDao = new JdbcCategoryDao(connectionFactory);
			ProductDao productDao = new JdbcProductDao(connectionFactory);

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