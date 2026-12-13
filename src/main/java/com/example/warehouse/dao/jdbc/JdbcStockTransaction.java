package com.example.warehouse.dao.jdbc;

import com.example.warehouse.dao.StockTransaction;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.exception.DataAccessException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;
import com.example.warehouse.model.Product;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** Operations of one transaction. Uses the connection it is given and never closes it. */
final class JdbcStockTransaction implements StockTransaction {

	// Only "?" placeholders are appended to this text, never user data.
	private static final String SELECT_PRODUCTS =
			"SELECT id, sku, name, category_id, quantity, purchase_price, sale_price, created_at "
					+ "FROM products WHERE id IN (";
	private static final String UPDATE_QUANTITY =
			"UPDATE products SET quantity = ? WHERE id = ?";

	private final Connection connection;

	JdbcStockTransaction(Connection connection) {
		this.connection = connection;
	}

	@Override
	public long insertDocument(DocumentType type, long createdBy, LocalDateTime createdAt,
	                           String note) {
		try {
			return DocumentQueries.insert(connection, type, createdBy, createdAt, note);
		} catch (SQLException e) {
			throw new DataAccessException("Cannot create document", e);
		}
	}

	@Override
	public void insertItem(long documentId, long productId, int quantity, BigDecimal unitPrice) {
		try {
			DocumentQueries.insertItem(connection, documentId, productId, quantity, unitPrice);
		} catch (SQLException e) {
			throw new DataAccessException("Cannot add document item", e);
		}
	}

	@Override
	public Optional<DocumentView> lockDocument(long documentId) {
		try {
			if (!DocumentQueries.lock(connection, documentId)) {
				return Optional.empty();
			}
			return DocumentQueries.read(connection, documentId);
		} catch (SQLException e) {
			throw new DataAccessException("Cannot lock document " + documentId, e);
		}
	}

	@Override
	public Map<Long, Product> findProducts(Collection<Long> productIds) {
		return select(productIds, false);
	}

	@Override
	public Map<Long, Product> lockProducts(Collection<Long> productIds) {
		return select(productIds, true);
	}

	@Override
	public void setProductQuantity(long productId, int quantity) {
		try (PreparedStatement statement = connection.prepareStatement(UPDATE_QUANTITY)) {
			statement.setInt(1, quantity);
			statement.setLong(2, productId);
			if (statement.executeUpdate() == 0) {
				throw new EntityNotFoundException("Product", productId);
			}
		} catch (SQLException e) {
			throw new DataAccessException("Cannot update stock of product " + productId, e);
		}
	}

	@Override
	public boolean updateDocumentStatus(long id, DocumentStatus expected, DocumentStatus next,
	                                    LocalDateTime postedAt) {
		try {
			return DocumentQueries.updateStatus(connection, id, expected, next, postedAt);
		} catch (SQLException e) {
			throw new DataAccessException("Cannot change status of document " + id, e);
		}
	}

	@Override
	public boolean updateItemQuantity(long documentId, long productId, int quantity) {
		try {
			return DocumentQueries.updateItemQuantity(connection, documentId, productId, quantity);
		} catch (SQLException e) {
			throw new DataAccessException("Cannot update document item", e);
		}
	}

	@Override
	public boolean removeItem(long documentId, long productId) {
		try {
			return DocumentQueries.deleteItem(connection, documentId, productId);
		} catch (SQLException e) {
			throw new DataAccessException("Cannot remove document item", e);
		}
	}

	private Map<Long, Product> select(Collection<Long> productIds, boolean forUpdate) {
		// A sorted set: no duplicates, and rows are always locked in the same (id) order.
		Set<Long> ids = new TreeSet<>(productIds);
		Map<Long, Product> result = new LinkedHashMap<>();
		if (ids.isEmpty()) {
			return result;
		}
		String placeholders = String.join(", ", Collections.nCopies(ids.size(), "?"));
		String sql = SELECT_PRODUCTS + placeholders + ") ORDER BY id"
				+ (forUpdate ? " FOR UPDATE" : "");
		List<Object> params = new ArrayList<>(ids);
		try (PreparedStatement statement = connection.prepareStatement(sql)) {
			JdbcSupport.bind(statement, params);
			try (ResultSet rs = statement.executeQuery()) {
				while (rs.next()) {
					Product product = JdbcProductDao.mapRow(rs);
					result.put(product.id(), product);
				}
			}
			return result;
		} catch (SQLException e) {
			throw new DataAccessException("Cannot read products", e);
		}
	}
}