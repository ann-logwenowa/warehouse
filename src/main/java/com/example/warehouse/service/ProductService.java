package com.example.warehouse.service;

import com.example.warehouse.dto.Page;
import com.example.warehouse.dto.ProductFilter;
import com.example.warehouse.dto.ProductRequest;
import com.example.warehouse.dto.ProductView;

public interface ProductService {

	Page<ProductView> search(ProductFilter filter);

	ProductView get(long id);

	ProductView create(ProductRequest request);

	ProductView update(long id, ProductRequest request);

	void delete(long id);
}