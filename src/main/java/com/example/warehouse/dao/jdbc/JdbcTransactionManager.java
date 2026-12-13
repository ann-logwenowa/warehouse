package com.example.warehouse.dao.jdbc;

import com.example.warehouse.dao.TransactionManager;
import com.example.warehouse.exception.DataAccessException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Runs work in one JDBC transaction: setAutoCommit(false) -> commit() or rollback(). */
public final class JdbcTransactionManager implements TransactionManager {

	private static final Logger LOG = Logger.getLogger(JdbcTransactionManager.class.getName());

	private final ConnectionFactory connectionFactory;

	public JdbcTransactionManager(ConnectionFactory connectionFactory) {
		this.connectionFactory = connectionFactory;
	}

	@Override
	public <T> T execute(Work<T> work) {
		try (Connection connection = connectionFactory.open()) {
			try {
				connection.setAutoCommit(false);
				T result = work.run(new JdbcStockTransaction(connection));
				connection.commit();
				return result;
			} catch (RuntimeException | SQLException e) {
				rollback(connection, e);
				throw e;
			} finally {
				connection.setAutoCommit(true);
			}
		} catch (SQLException e) {
			throw new DataAccessException("Database transaction failed", e);
		}
	}

	private void rollback(Connection connection, Exception cause) {
		try {
			connection.rollback();
			LOG.info("Transaction rolled back: " + cause.getMessage());
		} catch (SQLException rollbackError) {
			cause.addSuppressed(rollbackError);
			LOG.log(Level.SEVERE, "Rollback failed", rollbackError);
		}
	}
}