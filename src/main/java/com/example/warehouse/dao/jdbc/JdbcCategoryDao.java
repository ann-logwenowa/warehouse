package com.example.warehouse.dao.jdbc;

import com.example.warehouse.dao.CategoryDao;
import com.example.warehouse.exception.DataAccessException;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.EntityInUseException;
import com.example.warehouse.model.Category;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcCategoryDao implements CategoryDao {

	private static final String SELECT_ALL =
			"SELECT id, name, description FROM categories ORDER BY name";
	private static final String SELECT_BY_ID =
			"SELECT id, name, description FROM categories WHERE id = ?";
	private static final String INSERT =
			"INSERT INTO categories (name, description) VALUES (?, ?)";
	private static final String UPDATE =
			"UPDATE categories SET name = ?, description = ? WHERE id = ?";
	private static final String DELETE =
			"DELETE FROM categories WHERE id = ?";

	private final ConnectionFactory connectionFactory;

	public JdbcCategoryDao(ConnectionFactory connectionFactory) {
		this.connectionFactory = connectionFactory;
	}

	@Override
	public List<Category> findAll() {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
		     ResultSet rs = statement.executeQuery()) {
			List<Category> result = new ArrayList<>();
			while (rs.next()) {
				result.add(mapRow(rs));
			}
			return result;
		} catch (SQLException e) {
			throw new DataAccessException("Cannot load categories", e);
		}
	}

	@Override
	public Optional<Category> findById(long id) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID)) {
			statement.setLong(1, id);
			try (ResultSet rs = statement.executeQuery()) {
				return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
			}
		} catch (SQLException e) {
			throw new DataAccessException("Cannot load category " + id, e);
		}
	}

	@Override
	public Category insert(Category category) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement =
				     connection.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
			statement.setString(1, category.name());
			statement.setString(2, category.description());
			statement.executeUpdate();
			return new Category(JdbcSupport.generatedId(statement),
					category.name(), category.description());
		} catch (SQLException e) {
			if (JdbcSupport.isUniqueViolation(e)) {
				throw new DuplicateEntityException(
						"Category '" + category.name() + "' already exists");
			}
			throw new DataAccessException("Cannot insert category", e);
		}
	}

	@Override
	public boolean update(Category category) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(UPDATE)) {
			statement.setString(1, category.name());
			statement.setString(2, category.description());
			statement.setLong(3, category.id());
			return statement.executeUpdate() > 0;
		} catch (SQLException e) {
			if (JdbcSupport.isUniqueViolation(e)) {
				throw new DuplicateEntityException(
						"Category '" + category.name() + "' already exists");
			}
			throw new DataAccessException("Cannot update category " + category.id(), e);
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
						"Category contains products and cannot be deleted");
			}
			throw new DataAccessException("Cannot delete category " + id, e);
		}
	}

	private Category mapRow(ResultSet rs) throws SQLException {
		return new Category(rs.getLong("id"), rs.getString("name"), rs.getString("description"));
	}
}