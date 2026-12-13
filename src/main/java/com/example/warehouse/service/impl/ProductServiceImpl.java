package com.example.warehouse.service.impl;

import static com.example.warehouse.service.impl.ValidationRules.money;
import static com.example.warehouse.service.impl.ValidationRules.optionalText;
import static com.example.warehouse.service.impl.ValidationRules.requiredId;
import static com.example.warehouse.service.impl.ValidationRules.requiredText;

import com.example.warehouse.dao.CategoryDao;
import com.example.warehouse.dao.ProductDao;
import com.example.warehouse.dto.Page;
import com.example.warehouse.dto.ProductFilter;
import com.example.warehouse.dto.ProductRequest;
import com.example.warehouse.dto.ProductSortField;
import com.example.warehouse.dto.ProductView;
import com.example.warehouse.dto.SortDirection;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.Category;
import com.example.warehouse.model.Product;
import com.example.warehouse.service.ProductService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public final class ProductServiceImpl implements ProductService {

	private static final Logger LOG = Logger.getLogger(ProductServiceImpl.class.getName());
	private static final Pattern SKU_PATTERN = Pattern.compile("[A-Z0-9][A-Z0-9-]{2,29}");
	private static final int MAX_SEARCH_LENGTH = 100;
	private static final int MAX_PAGE_SIZE = 100;

	private final ProductDao productDao;
	private final CategoryDao categoryDao;

	public ProductServiceImpl(ProductDao productDao, CategoryDao categoryDao) {
		this.productDao = productDao;
		this.categoryDao = categoryDao;
	}

	@Override
	public Page<ProductView> search(ProductFilter filter) {
		return productDao.search(cleanFilter(filter));
	}

	@Override
	public ProductView get(long id) {
		Product product = productDao.findById(id)
				.orElseThrow(() -> new EntityNotFoundException("Product", id));
		return toView(product, requireCategory(product.categoryId()));
	}

	@Override
	public ProductView create(ProductRequest request) {
		ProductRequest clean = cleanRequest(request);
		Category category = requireCategory(clean.categoryId());
		// A new product always starts with zero stock; stock changes only through documents.
		Product saved = productDao.insert(new Product(0, clean.sku(), clean.name(),
				category.id(), 0, clean.purchasePrice(), clean.salePrice(), LocalDateTime.now()));
		LOG.info("Product created: id=" + saved.id() + ", sku=" + saved.sku());
		return toView(saved, category);
	}

	@Override
	public ProductView update(long id, ProductRequest request) {
		ProductRequest clean = cleanRequest(request);
		Category category = requireCategory(clean.categoryId());
		Product existing = productDao.findById(id)
				.orElseThrow(() -> new EntityNotFoundException("Product", id));
		Product updated = new Product(id, clean.sku(), clean.name(), category.id(),
				existing.quantity(), clean.purchasePrice(), clean.salePrice(), existing.createdAt());
		if (!productDao.update(updated)) {
			throw new EntityNotFoundException("Product", id);
		}
		LOG.info("Product updated: id=" + id);
		return toView(updated, category);
	}

	@Override
	public void delete(long id) {
		if (!productDao.delete(id)) {
			throw new EntityNotFoundException("Product", id);
		}
		LOG.info("Product deleted: id=" + id);
	}

	private ProductRequest cleanRequest(ProductRequest request) {
		if (request == null) {
			throw new ValidationException("Request body is required");
		}
		String sku = requiredText(request.sku(), "SKU", 3, 30).toUpperCase(Locale.ROOT);
		if (!SKU_PATTERN.matcher(sku).matches()) {
			throw new ValidationException(
					"SKU may contain only Latin letters A-Z, digits and hyphens");
		}
		String name = requiredText(request.name(), "Product name", 2, 150);
		long categoryId = requiredId(request.categoryId(), "Category");
		BigDecimal purchasePrice = money(request.purchasePrice(), "Purchase price");
		BigDecimal salePrice = money(request.salePrice(), "Sale price");
		if (salePrice.compareTo(purchasePrice) < 0) {
			throw new ValidationException("Sale price must not be lower than purchase price");
		}
		return new ProductRequest(sku, name, categoryId, purchasePrice, salePrice);
	}

	private ProductFilter cleanFilter(ProductFilter filter) {
		if (filter == null) {
			throw new ValidationException("Filter is required");
		}
		String search = optionalText(filter.search(), "Search text", MAX_SEARCH_LENGTH);
		BigDecimal min = filter.minSalePrice() == null
				? null : money(filter.minSalePrice(), "Minimum price");
		BigDecimal max = filter.maxSalePrice() == null
				? null : money(filter.maxSalePrice(), "Maximum price");
		if (min != null && max != null && min.compareTo(max) > 0) {
			throw new ValidationException("Minimum price must not exceed maximum price");
		}
		if (filter.page() < 1) {
			throw new ValidationException("Page must be 1 or greater");
		}
		if (filter.pageSize() < 1 || filter.pageSize() > MAX_PAGE_SIZE) {
			throw new ValidationException("Page size must be between 1 and " + MAX_PAGE_SIZE);
		}
		ProductSortField sortBy = filter.sortBy() == null ? ProductSortField.NAME : filter.sortBy();
		SortDirection direction = filter.sortDirection() == null
				? SortDirection.ASC : filter.sortDirection();
		return new ProductFilter(search, filter.categoryId(), min, max, filter.inStockOnly(),
				sortBy, direction, filter.page(), filter.pageSize());
	}

	private Category requireCategory(long categoryId) {
		return categoryDao.findById(categoryId)
				.orElseThrow(() -> new EntityNotFoundException("Category", categoryId));
	}

	private ProductView toView(Product product, Category category) {
		return new ProductView(product.id(), product.sku(), product.name(), category.id(),
				category.name(), product.quantity(), product.purchasePrice(), product.salePrice());
	}
}