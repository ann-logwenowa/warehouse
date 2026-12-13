package com.example.warehouse.web;

import com.example.warehouse.dto.ProductFilter;
import com.example.warehouse.dto.ProductSortField;
import com.example.warehouse.dto.SortDirection;
import com.example.warehouse.service.ProductService;

/** Read-only product endpoints for now; create, update and delete come in stage 14. */
public final class ProductController {

	private final ProductService productService;

	public ProductController(ProductService productService) {
		this.productService = productService;
	}

	public void register(Router router) {
		router.add("GET", "/api/products", this::list);
		router.add("GET", "/api/products/{id}", this::get);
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
}