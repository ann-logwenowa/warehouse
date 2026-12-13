package com.example.warehouse.service;

import com.example.warehouse.dto.CategoryRequest;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.model.Category;

import java.util.List;

public interface CategoryService {

	List<Category> findAll(UserView actor);

	Category get(UserView actor, long id);

	Category create(UserView actor, CategoryRequest request);

	Category update(UserView actor, long id, CategoryRequest request);

	void delete(UserView actor, long id);
}