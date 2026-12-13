package com.example.warehouse.service;

import com.example.warehouse.dto.Page;
import com.example.warehouse.dto.ProductFilter;
import com.example.warehouse.dto.ProductRequest;
import com.example.warehouse.dto.ProductView;
import com.example.warehouse.dto.UserView;

public interface ProductService {

	Page<ProductView> search(UserView actor, ProductFilter filter);

	ProductView get(UserView actor, long id);

	ProductView create(UserView actor, ProductRequest request);

	ProductView update(UserView actor, long id, ProductRequest request);

	void delete(UserView actor, long id);
}