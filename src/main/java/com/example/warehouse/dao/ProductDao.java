package com.example.warehouse.dao;

import com.example.warehouse.model.Product;
import com.example.warehouse.dto.Page;
import com.example.warehouse.dto.ProductFilter;
import com.example.warehouse.dto.ProductView;

import java.util.Optional;

public interface ProductDao {

	Optional<Product> findById(long id);

	/** Inserts a new product and returns it with the generated id. */
	Product insert(Product product);

	/** Filters, sorts and paginates entirely in SQL. */
	Page<ProductView> search(ProductFilter filter);

	/** Updates catalog fields only. Stock quantity is never changed here. */
	boolean update(Product product);

	boolean delete(long id);
}