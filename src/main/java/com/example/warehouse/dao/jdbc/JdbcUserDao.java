package com.example.warehouse.dao.jdbc;

import com.example.warehouse.dao.UserDao;
import com.example.warehouse.exception.DataAccessException;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.model.Role;
import com.example.warehouse.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Optional;

public final class JdbcUserDao implements UserDao {

	private static final String SELECT_BY_USERNAME =
			"SELECT id, username, full_name, role, password_hash, password_salt, active, "
					+ "created_at FROM users WHERE username = ?";
	private static final String INSERT =
			"INSERT INTO users (username, full_name, role, password_hash, password_salt, "
					+ "active, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)";

	private final ConnectionFactory connectionFactory;

	public JdbcUserDao(ConnectionFactory connectionFactory) {
		this.connectionFactory = connectionFactory;
	}

	@Override
	public Optional<User> findByUsername(String username) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(SELECT_BY_USERNAME)) {
			statement.setString(1, username);
			try (ResultSet rs = statement.executeQuery()) {
				return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
			}
		} catch (SQLException e) {
			throw new DataAccessException("Cannot load user", e);
		}
	}

	@Override
	public User insert(User user) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement =
				     connection.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
			statement.setString(1, user.username());
			statement.setString(2, user.fullName());
			statement.setString(3, user.role().name());
			statement.setString(4, user.passwordHash());
			statement.setString(5, user.passwordSalt());
			statement.setBoolean(6, user.active());
			statement.setObject(7, user.createdAt());
			statement.executeUpdate();
			return new User(JdbcSupport.generatedId(statement), user.username(),
					user.fullName(), user.role(), user.passwordHash(), user.passwordSalt(),
					user.active(), user.createdAt());
		} catch (SQLException e) {
			if (JdbcSupport.isUniqueViolation(e)) {
				throw new DuplicateEntityException(
						"User '" + user.username() + "' already exists");
			}
			throw new DataAccessException("Cannot insert user", e);
		}
	}

	private User mapRow(ResultSet rs) throws SQLException {
		return new User(
				rs.getLong("id"),
				rs.getString("username"),
				rs.getString("full_name"),
				Role.valueOf(rs.getString("role")),
				rs.getString("password_hash"),
				rs.getString("password_salt"),
				rs.getBoolean("active"),
				rs.getObject("created_at", LocalDateTime.class));
	}
}