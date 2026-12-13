package com.example.warehouse.service;

import com.example.warehouse.dto.CategoryRequest;
import com.example.warehouse.model.Category;

import java.util.List;

public interface CategoryService {

	List<Category> findAll();

	Category get(long id);

	Category create(CategoryRequest request);

	Category update(long id, CategoryRequest request);

	void delete(long id);
}