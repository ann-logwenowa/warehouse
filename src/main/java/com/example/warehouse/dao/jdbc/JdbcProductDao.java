package com.example.warehouse.dao.jdbc;

import com.example.warehouse.dao.ProductDao;
import com.example.warehouse.exception.DataAccessException;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.EntityInUseException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.model.Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Optional;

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