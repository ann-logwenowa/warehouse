package com.example.warehouse.service;

import com.example.warehouse.dao.ProductDao;
import com.example.warehouse.dto.Page;
import com.example.warehouse.dto.ProductFilter;
import com.example.warehouse.dto.ProductView;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.model.Product;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Hand-written test double: keeps products in memory instead of a database. */
final class InMemoryProductDao implements ProductDao {

	private final Map<Long, Product> storage = new TreeMap<>();
	private long nextId = 1;
	private ProductFilter lastFilter;

	@Override
	public Optional<Product> findById(long id) {
		return Optional.ofNullable(storage.get(id));
	}

	@Override
	public Product insert(Product product) {
		rejectDuplicateSku(product);
		Product saved = new Product(nextId++, product.sku(), product.name(),
				product.categoryId(), product.quantity(), product.purchasePrice(),
				product.salePrice(), product.createdAt());
		storage.put(saved.id(), saved);
		return saved;
	}

	@Override
	public boolean update(Product product) {
		if (!storage.containsKey(product.id())) {
			return false;
		}
		rejectDuplicateSku(product);
		storage.put(product.id(), product);
		return true;
	}

	@Override
	public boolean delete(long id) {
		return storage.remove(id) != null;
	}

	/** Remembers the filter the service passed in; tests inspect it via lastFilter(). */
	@Override
	public Page<ProductView> search(ProductFilter filter) {
		lastFilter = filter;
		return new Page<>(List.of(), 0, filter.page(), filter.pageSize());
	}

	ProductFilter lastFilter() {
		return lastFilter;
	}

	/** Test helper: changes the stock quantity directly, like the posting step does. */
	void setQuantity(long id, int quantity) {
		Product p = storage.get(id);
		storage.put(id, new Product(p.id(), p.sku(), p.name(), p.categoryId(), quantity,
				p.purchasePrice(), p.salePrice(), p.createdAt()));
	}

	/** Test helper: returns an action that restores the current contents. */
	Runnable snapshot() {
		Map<Long, Product> copy = new TreeMap<>(storage);
		return () -> {
			storage.clear();
			storage.putAll(copy);
		};
	}

	private void rejectDuplicateSku(Product candidate) {
		boolean taken = storage.values().stream()
				.anyMatch(existing -> existing.id() != candidate.id()
						&& existing.sku().equals(candidate.sku()));
		if (taken) {
			throw new DuplicateEntityException(
					"Product with SKU '" + candidate.sku() + "' already exists");
		}
	}
}