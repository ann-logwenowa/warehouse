package com.example.warehouse.service.impl;

import static com.example.warehouse.service.impl.ValidationRules.optionalText;
import static com.example.warehouse.service.impl.ValidationRules.requiredText;

import com.example.warehouse.dao.CategoryDao;
import com.example.warehouse.dto.CategoryRequest;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.Category;
import com.example.warehouse.service.CategoryService;

import java.util.List;
import java.util.logging.Logger;

public final class CategoryServiceImpl implements CategoryService {

	private static final Logger LOG = Logger.getLogger(CategoryServiceImpl.class.getName());

	private final CategoryDao categoryDao;

	public CategoryServiceImpl(CategoryDao categoryDao) {
		this.categoryDao = categoryDao;
	}

	@Override
	public List<Category> findAll() {
		return categoryDao.findAll();
	}

	@Override
	public Category get(long id) {
		return categoryDao.findById(id)
				.orElseThrow(() -> new EntityNotFoundException("Category", id));
	}

	@Override
	public Category create(CategoryRequest request) {
		Category saved = categoryDao.insert(clean(0, request));
		LOG.info("Category created: id=" + saved.id());
		return saved;
	}

	@Override
	public Category update(long id, CategoryRequest request) {
		Category clean = clean(id, request);
		if (!categoryDao.update(clean)) {
			throw new EntityNotFoundException("Category", id);
		}
		LOG.info("Category updated: id=" + id);
		return clean;
	}

	@Override
	public void delete(long id) {
		if (!categoryDao.delete(id)) {
			throw new EntityNotFoundException("Category", id);
		}
		LOG.info("Category deleted: id=" + id);
	}

	private Category clean(long id, CategoryRequest request) {
		if (request == null) {
			throw new ValidationException("Request body is required");
		}
		return new Category(id,
				requiredText(request.name(), "Category name", 2, 100),
				optionalText(request.description(), "Description", 255));
	}
}