package com.example.warehouse.web;

import com.example.warehouse.dto.ProductFilter;
import com.example.warehouse.dto.ProductRequest;
import com.example.warehouse.dto.ProductSortField;
import com.example.warehouse.dto.SortDirection;
import com.example.warehouse.service.ProductService;

/** Product endpoints. Permissions and validation live in the service. */
public final class ProductController {

	private final ProductService productService;

	public ProductController(ProductService productService) {
		this.productService = productService;
	}

	public void register(Router router) {
		router.add("GET", "/api/products", this::list);
		router.add("GET", "/api/products/{id}", this::get);
		router.add("POST", "/api/products", this::create);
		router.add("PUT", "/api/products/{id}", this::update);
		router.add("DELETE", "/api/products/{id}", this::delete);
	}

	private ApiResponse list(RequestContext context) {
		ProductFilter filter = new ProductFilter(
				context.queryString("q"),
				context.queryLong("categoryId"),
				context.queryDecimal("minPrice"),
				context.queryDecimal("maxPrice"),
				context.queryBoolean("inStock"),
				context.queryEnum("sort", ProductSortField.class),
				context.queryEnum("dir", SortDirection.class),
				context.queryInt("page", 1),
				context.queryInt("size", 20));
		return ApiResponse.ok(productService.search(context.user(), filter));
	}

	private ApiResponse get(RequestContext context) {
		return ApiResponse.ok(productService.get(context.user(), context.pathLong("id")));
	}

	private ApiResponse create(RequestContext context) {
		return ApiResponse.created(
				productService.create(context.user(), context.body(ProductRequest.class)));
	}

	private ApiResponse update(RequestContext context) {
		return ApiResponse.ok(productService.update(context.user(), context.pathLong("id"),
				context.body(ProductRequest.class)));
	}

	private ApiResponse delete(RequestContext context) {
		productService.delete(context.user(), context.pathLong("id"));
		return ApiResponse.noContent();
	}
}