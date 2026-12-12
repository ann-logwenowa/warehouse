package com.example.warehouse.dao.jdbc;

import com.example.warehouse.exception.DataAccessException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Logger;

/** Creates missing tables by running db/schema.sql from the classpath. */
public final class DatabaseInitializer {

	private static final Logger LOG = Logger.getLogger(DatabaseInitializer.class.getName());
	private static final String SCHEMA_RESOURCE = "/db/schema.sql";

	private final ConnectionFactory connectionFactory;

	public DatabaseInitializer(ConnectionFactory connectionFactory) {
		this.connectionFactory = connectionFactory;
	}

	public void initialize() {
		String[] statements = splitStatements(readSchema());
		try (Connection connection = connectionFactory.open();
		     Statement statement = connection.createStatement()) {
			for (String sql : statements) {
				statement.execute(sql);
			}
		} catch (SQLException e) {
			throw new DataAccessException("Cannot apply database schema", e);
		}
		LOG.info("Database schema is up to date (" + statements.length + " statements)");
	}

	private String readSchema() {
		try (InputStream in = DatabaseInitializer.class.getResourceAsStream(SCHEMA_RESOURCE)) {
			if (in == null) {
				throw new DataAccessException("Resource not found: " + SCHEMA_RESOURCE, null);
			}
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new DataAccessException("Cannot read " + SCHEMA_RESOURCE, e);
		}
	}

	private String[] splitStatements(String script) {
		StringBuilder withoutComments = new StringBuilder();
		for (String line : script.split("\\R")) {
			if (!line.trim().startsWith("--")) {
				withoutComments.append(line).append('\n');
			}
		}
		return java.util.Arrays.stream(withoutComments.toString().split(";"))
				.map(String::trim)
				.filter(part -> !part.isEmpty())
				.toArray(String[]::new);
	}
}