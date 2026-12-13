package com.example.warehouse.dao.jdbc;

import com.example.warehouse.dao.ProductDao;
import com.example.warehouse.exception.DataAccessException;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.EntityInUseException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.model.Product;
import com.example.warehouse.dto.Page;
import com.example.warehouse.dto.ProductFilter;
import com.example.warehouse.dto.ProductSortField;
import com.example.warehouse.dto.ProductView;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;

public final class JdbcProductDao implements ProductDao {

	private static final String SELECT_BY_ID =
			"SELECT id, sku, name, category_id, quantity, purchase_price, sale_price, created_at "
					+ "FROM products WHERE id = ?";
	private static final String INSERT =
			"INSERT INTO products (sku, name, category_id, quantity, purchase_price, "
					+ "sale_price, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)";
	private static final String UPDATE =
			"UPDATE products SET sku = ?, name = ?, category_id = ?, "
					+ "purchase_price = ?, sale_price = ? WHERE id = ?";
	private static final String DELETE =
			"DELETE FROM products WHERE id = ?";
	private static final String FROM_PRODUCTS_WITH_CATEGORY =
			" FROM products p JOIN categories c ON c.id = p.category_id";
	private static final String SELECT_VIEW =
			"SELECT p.id, p.sku, p.name, p.category_id, c.name AS category_name, "
					+ "p.quantity, p.purchase_price, p.sale_price" + FROM_PRODUCTS_WITH_CATEGORY;
	private static final String COUNT_VIEW =
			"SELECT COUNT(*)" + FROM_PRODUCTS_WITH_CATEGORY;

	private final ConnectionFactory connectionFactory;

	public JdbcProductDao(ConnectionFactory connectionFactory) {
		this.connectionFactory = connectionFactory;
	}

	@Override
	public Optional<Product> findById(long id) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID)) {
			statement.setLong(1, id);
			try (ResultSet rs = statement.executeQuery()) {
				return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
			}
		} catch (SQLException e) {
			throw new DataAccessException("Cannot load product " + id, e);
		}
	}

	@Override
	public Product insert(Product product) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement =
				     connection.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
			statement.setString(1, product.sku());
			statement.setString(2, product.name());
			statement.setLong(3, product.categoryId());
			statement.setInt(4, product.quantity());
			statement.setBigDecimal(5, product.purchasePrice());
			statement.setBigDecimal(6, product.salePrice());
			statement.setObject(7, product.createdAt());
			statement.executeUpdate();
			return new Product(JdbcSupport.generatedId(statement), product.sku(),
					product.name(), product.categoryId(), product.quantity(),
					product.purchasePrice(), product.salePrice(), product.createdAt());
		} catch (SQLException e) {
			throw translate(e, product, "Cannot insert product");
		}
	}

	@Override
	public boolean update(Product product) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(UPDATE)) {
			statement.setString(1, product.sku());
			statement.setString(2, product.name());
			statement.setLong(3, product.categoryId());
			statement.setBigDecimal(4, product.purchasePrice());
			statement.setBigDecimal(5, product.salePrice());
			statement.setLong(6, product.id());
			return statement.executeUpdate() > 0;
		} catch (SQLException e) {
			throw translate(e, product, "Cannot update product " + product.id());
		}
	}

	@Override
	public boolean delete(long id) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(DELETE)) {
			statement.setLong(1, id);
			return statement.executeUpdate() > 0;
		} catch (SQLException e) {
			if (JdbcSupport.isForeignKeyViolation(e)) {
				throw new EntityInUseException(
						"Product is used in stock documents and cannot be deleted");
			}
			throw new DataAccessException("Cannot delete product " + id, e);
		}
	}

	@Override
	public Page<ProductView> search(ProductFilter filter) {
		List<String> conditions = new ArrayList<>();
		List<Object> params = new ArrayList<>();

		if (filter.search() != null && !filter.search().isBlank()) {
			String pattern = "%" + escapeLike(filter.search().trim()) + "%";
			conditions.add("(LOWER(p.sku) LIKE LOWER(?) ESCAPE '\\' "
					+ "OR LOWER(p.name) LIKE LOWER(?) ESCAPE '\\')");
			params.add(pattern);
			params.add(pattern);
		}
		if (filter.categoryId() != null) {
			conditions.add("p.category_id = ?");
			params.add(filter.categoryId());
		}
		if (filter.minSalePrice() != null) {
			conditions.add("p.sale_price >= ?");
			params.add(filter.minSalePrice());
		}
		if (filter.maxSalePrice() != null) {
			conditions.add("p.sale_price <= ?");
			params.add(filter.maxSalePrice());
		}
		if (filter.inStockOnly()) {
			conditions.add("p.quantity > 0");
		}

		String where = conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
		// Column and direction come from enums (a fixed whitelist), never from user text.
		// p.id is a tie-breaker so that page boundaries stay stable.
		String orderBy = " ORDER BY " + sortColumn(filter.sortBy()) + " "
				+ filter.sortDirection().name() + ", p.id ASC";

		try (Connection connection = connectionFactory.open()) {
			long total = count(connection, COUNT_VIEW + where, params);

			List<ProductView> items = new ArrayList<>();
			String pageSql = SELECT_VIEW + where + orderBy + " LIMIT ? OFFSET ?";
			try (PreparedStatement statement = connection.prepareStatement(pageSql)) {
				int next = bind(statement, params);
				statement.setInt(next, filter.pageSize());
				statement.setLong(next + 1, (long) (filter.page() - 1) * filter.pageSize());
				try (ResultSet rs = statement.executeQuery()) {
					while (rs.next()) {
						items.add(mapView(rs));
					}
				}
			}
			return new Page<>(items, total, filter.page(), filter.pageSize());
		} catch (SQLException e) {
			throw new DataAccessException("Cannot search products", e);
		}
	}

	private long count(Connection connection, String sql, List<Object> params)
			throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(sql)) {
			bind(statement, params);
			try (ResultSet rs = statement.executeQuery()) {
				rs.next();
				return rs.getLong(1);
			}
		}
	}

	/** Binds values to the ? placeholders in order and returns the next free index. */
	private int bind(PreparedStatement statement, List<Object> params) throws SQLException {
		int index = 1;
		for (Object param : params) {
			statement.setObject(index++, param);
		}
		return index;
	}

	private String sortColumn(ProductSortField field) {
		return switch (field) {
			case SKU -> "p.sku";
			case NAME -> "p.name";
			case CATEGORY -> "c.name";
			case QUANTITY -> "p.quantity";
			case PURCHASE_PRICE -> "p.purchase_price";
			case SALE_PRICE -> "p.sale_price";
		};
	}

	/** Makes %, _ and \ in user text match literally inside LIKE. */
	private String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

	private ProductView mapView(ResultSet rs) throws SQLException {
		return new ProductView(
				rs.getLong("id"),
				rs.getString("sku"),
				rs.getString("name"),
				rs.getLong("category_id"),
				rs.getString("category_name"),
				rs.getInt("quantity"),
				rs.getBigDecimal("purchase_price"),
				rs.getBigDecimal("sale_price"));
	}

	private RuntimeException translate(SQLException e, Product product, String message) {
		if (JdbcSupport.isUniqueViolation(e)) {
			return new DuplicateEntityException(
					"Product with SKU '" + product.sku() + "' already exists");
		}
		if (JdbcSupport.isForeignKeyViolation(e)) {
			return new EntityNotFoundException("Category", product.categoryId());
		}
		return new DataAccessException(message, e);
	}

	private Product mapRow(ResultSet rs) throws SQLException {
		return new Product(
				rs.getLong("id"),
				rs.getString("sku"),
				rs.getString("name"),
				rs.getLong("category_id"),
				rs.getInt("quantity"),
				rs.getBigDecimal("purchase_price"),
				rs.getBigDecimal("sale_price"),
				rs.getObject("created_at", LocalDateTime.class));
	}
}