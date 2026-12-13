package com.example.warehouse.service.impl;

import static com.example.warehouse.service.impl.ValidationRules.optionalText;
import static com.example.warehouse.service.impl.ValidationRules.requiredText;

import com.example.warehouse.dao.CategoryDao;
import com.example.warehouse.dto.CategoryRequest;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.Category;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.service.CategoryService;

import java.util.List;
import java.util.logging.Logger;

public final class CategoryServiceImpl implements CategoryService {

	private static final Logger LOG = Logger.getLogger(CategoryServiceImpl.class.getName());

	private final CategoryDao categoryDao;
	private final AccessControl accessControl;

	public CategoryServiceImpl(CategoryDao categoryDao, AccessControl accessControl) {
		this.categoryDao = categoryDao;
		this.accessControl = accessControl;
	}

	@Override
	public List<Category> findAll(UserView actor) {
		accessControl.requireAuthenticated(actor);
		return categoryDao.findAll();
	}

	@Override
	public Category get(UserView actor, long id) {
		accessControl.requireAuthenticated(actor);
		return categoryDao.findById(id)
				.orElseThrow(() -> new EntityNotFoundException("Category", id));
	}

	@Override
	public Category create(UserView actor, CategoryRequest request) {
		accessControl.requireRole(actor, Role.ADMIN);
		Category saved = categoryDao.insert(clean(0, request));
		LOG.info("Category created: id=" + saved.id() + " by " + actor.username());
		return saved;
	}

	@Override
	public Category update(UserView actor, long id, CategoryRequest request) {
		accessControl.requireRole(actor, Role.ADMIN);
		Category clean = clean(id, request);
		if (!categoryDao.update(clean)) {
			throw new EntityNotFoundException("Category", id);
		}
		LOG.info("Category updated: id=" + id + " by " + actor.username());
		return clean;
	}

	@Override
	public void delete(UserView actor, long id) {
		accessControl.requireRole(actor, Role.ADMIN);
		if (!categoryDao.delete(id)) {
			throw new EntityNotFoundException("Category", id);
		}
		LOG.info("Category deleted: id=" + id + " by " + actor.username());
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