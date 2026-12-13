package com.example.warehouse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.CategoryRequest;
import com.example.warehouse.dto.ProductRequest;
import com.example.warehouse.dto.ProductView;
import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.AccessDeniedException;
import com.example.warehouse.model.Category;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.security.PasswordHasher;
import com.example.warehouse.service.impl.CategoryServiceImpl;
import com.example.warehouse.service.impl.ProductServiceImpl;
import com.example.warehouse.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

class ServiceAccessTest {

	private static final UserView ADMIN = new UserView(1, "admin", "Admin", Role.ADMIN, true);
	private static final UserView KEEPER =
			new UserView(2, "keeper", "Keeper", Role.STOREKEEPER, true);
	private static final RegisterRequest SEED =
			new RegisterRequest("admin", "Demo Admin", "Admin12345", Role.ADMIN);

	private Category category;
	private CategoryService categories;
	private ProductService products;
	private UserService users;

	@BeforeEach
	void setUp() {
		AccessControl accessControl = new AccessControl();
		InMemoryCategoryDao categoryDao = new InMemoryCategoryDao();
		category = categoryDao.insert(new Category(0, "Beverages", null));
		categories = new CategoryServiceImpl(categoryDao, accessControl);
		products = new ProductServiceImpl(new InMemoryProductDao(), categoryDao, accessControl);
		users = new UserServiceImpl(new InMemoryUserDao(), new PasswordHasher(), accessControl);
	}

	private ProductRequest productRequest() {
		return new ProductRequest("SKU-001", "Cola 0.5L", category.id(),
				new BigDecimal("0.80"), new BigDecimal("1.50"));
	}

	@Test
	void storekeeperCanViewCatalog() {
		assertEquals(1, categories.findAll(KEEPER).size());
	}

	@Test
	void anonymousUserCannotViewCatalog() {
		assertThrows(AccessDeniedException.class, () -> categories.findAll(null));
	}

	@Test
	void inactiveUserIsDenied() {
		UserView blocked = new UserView(3, "blocked", "Blocked", Role.ADMIN, false);

		assertThrows(AccessDeniedException.class, () -> categories.findAll(blocked));
	}

	@Test
	void storekeeperCannotCreateCategory() {
		assertThrows(AccessDeniedException.class,
				() -> categories.create(KEEPER, new CategoryRequest("Snacks", null)));
	}

	@Test
	void storekeeperCanCreateProduct() {
		ProductView created = products.create(KEEPER, productRequest());

		assertEquals("SKU-001", created.sku());
	}

	@Test
	void storekeeperCannotDeleteProduct() {
		ProductView created = products.create(ADMIN, productRequest());

		assertThrows(AccessDeniedException.class, () -> products.delete(KEEPER, created.id()));
	}

	@Test
	void storekeeperCannotRegisterUsers() {
		assertThrows(AccessDeniedException.class, () -> users.register(KEEPER, SEED));
	}

	@Test
	void seedCreatesUserOnceAndSkipsExisting() {
		assertTrue(users.seedIfAbsent(SEED));
		assertFalse(users.seedIfAbsent(SEED));
	}

	@Test
	void seededUserCanLogIn() {
		users.seedIfAbsent(SEED);

		assertEquals(Role.ADMIN, users.authenticate("admin", "Admin12345").role());
	}
}