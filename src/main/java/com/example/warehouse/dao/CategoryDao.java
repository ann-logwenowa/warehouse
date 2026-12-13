package com.example.warehouse.dao;

import com.example.warehouse.model.Category;

import java.util.List;
import java.util.Optional;

public interface CategoryDao {

	List<Category> findAll();

	Optional<Category> findById(long id);

	/** Inserts a new category and returns it with the generated id. */
	Category insert(Category category);

	/** @return true if a row was updated, false if no category has this id */
	boolean update(Category category);

	/** @return true if a row was deleted, false if no category has this id */
	boolean delete(long id);
}