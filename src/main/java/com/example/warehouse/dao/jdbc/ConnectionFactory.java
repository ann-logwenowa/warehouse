package com.example.warehouse.dao.jdbc;

import com.example.warehouse.config.AppConfig;
import com.example.warehouse.exception.DataAccessException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Opens a new database connection for every operation. The caller must close it. */
public final class ConnectionFactory {

	private final AppConfig config;

	public ConnectionFactory(AppConfig config) {
		this.config = config;
	}

	public Connection open() {
		try {
			return DriverManager.getConnection(
					config.dbUrl(), config.dbUser(), config.dbPassword());
		} catch (SQLException e) {
			throw new DataAccessException("Cannot connect to the database", e);
		}
	}
}