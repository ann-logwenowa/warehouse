package com.example.warehouse.service;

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

	private CategoryService service;

	@BeforeEach
	void setUp() {
		service = new CategoryServiceImpl(new InMemoryCategoryDao());
	}

	@Test
	void createTrimsNameAndStoresCategory() {
		Category created = service.create(new CategoryRequest("  Beverages  ", "Drinks"));

		assertEquals("Beverages", created.name());
		assertTrue(created.id() > 0);
		assertEquals(1, service.findAll().size());
	}

	@Test
	void createRejectsBlankName() {
		assertThrows(ValidationException.class,
				() -> service.create(new CategoryRequest("   ", null)));
	}

	@Test
	void createRejectsDuplicateName() {
		service.create(new CategoryRequest("Snacks", null));

		assertThrows(DuplicateEntityException.class,
				() -> service.create(new CategoryRequest("Snacks", null)));
	}

	@Test
	void getThrowsWhenCategoryDoesNotExist() {
		assertThrows(EntityNotFoundException.class, () -> service.get(42));
	}

	@Test
	void updateChangesNameAndClearsBlankDescription() {
		Category created = service.create(new CategoryRequest("Snacks", "Old"));

		Category updated = service.update(created.id(), new CategoryRequest("Sweets", "  "));

		assertEquals("Sweets", service.get(created.id()).name());
		assertNull(updated.description());
	}

	@Test
	void deleteThrowsWhenCategoryDoesNotExist() {
		assertThrows(EntityNotFoundException.class, () -> service.delete(42));
	}
}