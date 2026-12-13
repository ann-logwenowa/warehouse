package com.example.warehouse.dao.jdbc;

import com.example.warehouse.dto.DocumentItemView;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Document statements that work on a connection supplied by the caller, so that they can run
 * both standalone and inside a transaction. Stateless; never closes the connection.
 */
final class DocumentQueries {

	private static final String INSERT =
			"INSERT INTO stock_documents (doc_type, status, created_by, created_at, note) "
					+ "VALUES (?, ?, ?, ?, ?)";
	// Single table only: FOR UPDATE does not combine reliably with joins.
	private static final String LOCK =
			"SELECT id FROM stock_documents WHERE id = ? FOR UPDATE";
	private static final String SELECT_HEADER =
			"SELECT d.doc_type, d.status, u.username, d.created_at, d.posted_at, d.note "
					+ "FROM stock_documents d JOIN users u ON u.id = d.created_by "
					+ "WHERE d.id = ?";
	private static final String SELECT_ITEMS =
			"SELECT i.product_id, p.sku, p.name, i.quantity, i.unit_price "
					+ "FROM stock_document_items i JOIN products p ON p.id = i.product_id "
					+ "WHERE i.document_id = ? ORDER BY i.id";
	private static final String INSERT_ITEM =
			"INSERT INTO stock_document_items (document_id, product_id, quantity, unit_price) "
					+ "VALUES (?, ?, ?, ?)";
	private static final String UPDATE_STATUS =
			"UPDATE stock_documents SET status = ?, posted_at = ? WHERE id = ? AND status = ?";
	private static final String UPDATE_ITEM_QUANTITY =
			"UPDATE stock_document_items SET quantity = ? WHERE document_id = ? AND product_id = ?";
	private static final String DELETE_ITEM =
			"DELETE FROM stock_document_items WHERE document_id = ? AND product_id = ?";

	private DocumentQueries() {
	}

	static long insert(Connection connection, DocumentType type, long createdBy,
	                   LocalDateTime createdAt, String note) throws SQLException {
		try (PreparedStatement statement =
				     connection.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
			statement.setString(1, type.name());
			statement.setString(2, DocumentStatus.DRAFT.name());
			statement.setLong(3, createdBy);
			statement.setObject(4, createdAt);
			statement.setString(5, note);
			statement.executeUpdate();
			return JdbcSupport.generatedId(statement);
		} catch (SQLException e) {
			if (JdbcSupport.isForeignKeyViolation(e)) {
				throw new EntityNotFoundException("User", createdBy);
			}
			throw e;
		}
	}

	static void insertItem(Connection connection, long documentId, long productId,
	                       int quantity, BigDecimal unitPrice) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(INSERT_ITEM)) {
			statement.setLong(1, documentId);
			statement.setLong(2, productId);
			statement.setInt(3, quantity);
			statement.setBigDecimal(4, unitPrice);
			statement.executeUpdate();
		} catch (SQLException e) {
			if (JdbcSupport.isUniqueViolation(e)) {
				throw new DuplicateEntityException(
						"This product is already in the document; change its quantity instead");
			}
			throw e;
		}
	}

	/** Locks the document row until the transaction ends. */
	static boolean lock(Connection connection, long id) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(LOCK)) {
			statement.setLong(1, id);
			try (ResultSet rs = statement.executeQuery()) {
				return rs.next();
			}
		}
	}

	static Optional<DocumentView> read(Connection connection, long id) throws SQLException {
		Optional<Header> header = readHeader(connection, id);
		if (header.isEmpty()) {
			return Optional.empty();
		}
		List<DocumentItemView> items = readItems(connection, id);
		BigDecimal total = BigDecimal.ZERO.setScale(2);
		for (DocumentItemView item : items) {
			total = total.add(item.lineTotal());
		}
		Header h = header.get();
		return Optional.of(new DocumentView(id, h.type(), h.status(), h.createdBy(),
				h.createdAt(), h.postedAt(), h.note(), items, total));
	}

	static boolean updateStatus(Connection connection, long id, DocumentStatus expected,
	                            DocumentStatus next, LocalDateTime postedAt) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(UPDATE_STATUS)) {
			statement.setString(1, next.name());
			if (postedAt == null) {
				statement.setNull(2, Types.TIMESTAMP);
			} else {
				statement.setObject(2, postedAt);
			}
			statement.setLong(3, id);
			statement.setString(4, expected.name());
			return statement.executeUpdate() > 0;
		}
	}

	static boolean updateItemQuantity(Connection connection, long documentId, long productId,
	                                  int quantity) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(UPDATE_ITEM_QUANTITY)) {
			statement.setInt(1, quantity);
			statement.setLong(2, documentId);
			statement.setLong(3, productId);
			return statement.executeUpdate() > 0;
		}
	}

	static boolean deleteItem(Connection connection, long documentId, long productId)
			throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(DELETE_ITEM)) {
			statement.setLong(1, documentId);
			statement.setLong(2, productId);
			return statement.executeUpdate() > 0;
		}
	}

	private static Optional<Header> readHeader(Connection connection, long id)
			throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(SELECT_HEADER)) {
			statement.setLong(1, id);
			try (ResultSet rs = statement.executeQuery()) {
				if (!rs.next()) {
					return Optional.empty();
				}
				return Optional.of(new Header(
						DocumentType.valueOf(rs.getString("doc_type")),
						DocumentStatus.valueOf(rs.getString("status")),
						rs.getString("username"),
						rs.getObject("created_at", LocalDateTime.class),
						rs.getObject("posted_at", LocalDateTime.class),
						rs.getString("note")));
			}
		}
	}

	private static List<DocumentItemView> readItems(Connection connection, long documentId)
			throws SQLException {
		List<DocumentItemView> items = new ArrayList<>();
		try (PreparedStatement statement = connection.prepareStatement(SELECT_ITEMS)) {
			statement.setLong(1, documentId);
			try (ResultSet rs = statement.executeQuery()) {
				while (rs.next()) {
					int quantity = rs.getInt("quantity");
					BigDecimal unitPrice = rs.getBigDecimal("unit_price");
					items.add(new DocumentItemView(
							rs.getLong("product_id"),
							rs.getString("sku"),
							rs.getString("name"),
							quantity,
							unitPrice,
							unitPrice.multiply(BigDecimal.valueOf(quantity))));
				}
			}
		}
		return items;
	}

	/** Header columns of a document, used only while assembling a DocumentView. */
	private record Header(DocumentType type, DocumentStatus status, String createdBy,
	                      LocalDateTime createdAt, LocalDateTime postedAt, String note) {
	}
}