package com.example.warehouse.service;

import com.example.warehouse.dao.CategoryDao;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.model.Category;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Hand-written test double: keeps categories in memory instead of a database. */
final class InMemoryCategoryDao implements CategoryDao {

	private final Map<Long, Category> storage = new TreeMap<>();
	private long nextId = 1;

	@Override
	public List<Category> findAll() {
		return new ArrayList<>(storage.values());
	}

	@Override
	public Optional<Category> findById(long id) {
		return Optional.ofNullable(storage.get(id));
	}

	@Override
	public Category insert(Category category) {
		rejectDuplicateName(category);
		Category saved = new Category(nextId++, category.name(), category.description());
		storage.put(saved.id(), saved);
		return saved;
	}

	@Override
	public boolean update(Category category) {
		if (!storage.containsKey(category.id())) {
			return false;
		}
		rejectDuplicateName(category);
		storage.put(category.id(), category);
		return true;
	}

	@Override
	public boolean delete(long id) {
		return storage.remove(id) != null;
	}

	private void rejectDuplicateName(Category candidate) {
		boolean taken = storage.values().stream()
				.anyMatch(existing -> existing.id() != candidate.id()
						&& existing.name().equals(candidate.name()));
		if (taken) {
			throw new DuplicateEntityException("Category '" + candidate.name() + "' already exists");
		}
	}
}