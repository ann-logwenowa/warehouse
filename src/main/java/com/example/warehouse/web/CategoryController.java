package com.example.warehouse.web;

import com.example.warehouse.dto.CategoryRequest;
import com.example.warehouse.service.CategoryService;

/** Category endpoints. Permissions are enforced by the service, not here. */
public final class CategoryController {

	private final CategoryService categoryService;

	public CategoryController(CategoryService categoryService) {
		this.categoryService = categoryService;
	}

	public void register(Router router) {
		router.add("GET", "/api/categories", this::list);
		router.add("GET", "/api/categories/{id}", this::get);
		router.add("POST", "/api/categories", this::create);
		router.add("PUT", "/api/categories/{id}", this::update);
		router.add("DELETE", "/api/categories/{id}", this::delete);
	}

	private ApiResponse list(RequestContext context) {
		return ApiResponse.ok(categoryService.findAll(context.user()));
	}

	private ApiResponse get(RequestContext context) {
		return ApiResponse.ok(categoryService.get(context.user(), context.pathLong("id")));
	}

	private ApiResponse create(RequestContext context) {
		return ApiResponse.created(
				categoryService.create(context.user(), context.body(CategoryRequest.class)));
	}

	private ApiResponse update(RequestContext context) {
		return ApiResponse.ok(categoryService.update(context.user(), context.pathLong("id"),
				context.body(CategoryRequest.class)));
	}

	private ApiResponse delete(RequestContext context) {
		categoryService.delete(context.user(), context.pathLong("id"));
		return ApiResponse.noContent();
	}
}