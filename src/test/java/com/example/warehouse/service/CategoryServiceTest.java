package com.example.warehouse.service;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.CategoryRequest;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.Category;
import com.example.warehouse.service.impl.CategoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CategoryServiceTest {
	private static final UserView ADMIN = new UserView(1, "admin", "Admin", Role.ADMIN, true);
	private CategoryService service;

	@BeforeEach
	void setUp() {
		service = new CategoryServiceImpl(new InMemoryCategoryDao(), new AccessControl());
	}

	@Test
	void createTrimsNameAndStoresCategory() {
		Category created = service.create(ADMIN, new CategoryRequest("  Beverages  ", "Drinks"));

		assertEquals("Beverages", created.name());
		assertTrue(created.id() > 0);
		assertEquals(1, service.findAll(ADMIN).size());
	}

	@Test
	void createRejectsBlankName() {
		assertThrows(ValidationException.class,
				() -> service.create(ADMIN, new CategoryRequest("   ", null)));
	}

	@Test
	void createRejectsDuplicateName() {
		service.create(ADMIN, new CategoryRequest("Snacks", null));

		assertThrows(DuplicateEntityException.class,
				() -> service.create(ADMIN, new CategoryRequest("Snacks", null)));
	}

	@Test
	void getThrowsWhenCategoryDoesNotExist() {
		assertThrows(EntityNotFoundException.class, () -> service.get(ADMIN, 42));
	}

	@Test
	void updateChangesNameAndClearsBlankDescription() {
		Category created = service.create(ADMIN, new CategoryRequest("Snacks", "Old"));

		Category updated = service.update(ADMIN, created.id(), new CategoryRequest("Sweets", "  "));

		assertEquals("Sweets", service.get(ADMIN, created.id()).name());
		assertNull(updated.description());
	}

	@Test
	void deleteThrowsWhenCategoryDoesNotExist() {
		assertThrows(EntityNotFoundException.class, () -> service.delete(ADMIN, 42));
	}
}