package com.example.warehouse.dao.jdbc;

import static com.example.warehouse.dao.jdbc.JdbcSupport.bind;
import static com.example.warehouse.dao.jdbc.JdbcSupport.count;

import com.example.warehouse.dao.StockDocumentDao;
import com.example.warehouse.dto.DocumentFilter;
import com.example.warehouse.dto.DocumentItemView;
import com.example.warehouse.dto.DocumentSummary;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.dto.Page;
import com.example.warehouse.exception.DataAccessException;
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

public final class JdbcStockDocumentDao implements StockDocumentDao {

	private static final String INSERT =
			"INSERT INTO stock_documents (doc_type, status, created_by, created_at, note) "
					+ "VALUES (?, ?, ?, ?, ?)";
	private static final String SELECT_HEADER =
			"SELECT d.doc_type, d.status, u.username, d.created_at, d.posted_at, d.note "
					+ "FROM stock_documents d JOIN users u ON u.id = d.created_by "
					+ "WHERE d.id = ?";
	private static final String SELECT_ITEMS =
			"SELECT i.product_id, p.sku, p.name, i.quantity, i.unit_price "
					+ "FROM stock_document_items i JOIN products p ON p.id = i.product_id "
					+ "WHERE i.document_id = ? ORDER BY i.id";
	private static final String COUNT_DOCUMENTS =
			"SELECT COUNT(*) FROM stock_documents d";
	private static final String SELECT_SUMMARY =
			"SELECT d.id, d.doc_type, d.status, u.username, d.created_at, d.posted_at, d.note, "
					+ "COUNT(i.id) AS item_count, "
					+ "COALESCE(SUM(i.quantity * i.unit_price), 0) AS total "
					+ "FROM stock_documents d "
					+ "JOIN users u ON u.id = d.created_by "
					+ "LEFT JOIN stock_document_items i ON i.document_id = d.id";
	private static final String GROUP_AND_ORDER =
			" GROUP BY d.id, d.doc_type, d.status, u.username, d.created_at, d.posted_at, d.note"
					+ " ORDER BY d.created_at DESC, d.id DESC";
	private static final String INSERT_ITEM =
			"INSERT INTO stock_document_items (document_id, product_id, quantity, unit_price) "
					+ "VALUES (?, ?, ?, ?)";
	private static final String UPDATE_ITEM_QUANTITY =
			"UPDATE stock_document_items SET quantity = ? WHERE document_id = ? AND product_id = ?";
	private static final String DELETE_ITEM =
			"DELETE FROM stock_document_items WHERE document_id = ? AND product_id = ?";
	private static final String UPDATE_STATUS =
			"UPDATE stock_documents SET status = ?, posted_at = ? WHERE id = ? AND status = ?";

	private final ConnectionFactory connectionFactory;

	public JdbcStockDocumentDao(ConnectionFactory connectionFactory) {
		this.connectionFactory = connectionFactory;
	}

	@Override
	public long insert(DocumentType type, long createdBy, LocalDateTime createdAt, String note) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement =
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
			throw new DataAccessException("Cannot create document", e);
		}
	}

	@Override
	public Optional<DocumentView> findById(long id) {
		try (Connection connection = connectionFactory.open()) {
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
		} catch (SQLException e) {
			throw new DataAccessException("Cannot load document " + id, e);
		}
	}

	@Override
	public Page<DocumentSummary> search(DocumentFilter filter) {
		List<String> conditions = new ArrayList<>();
		List<Object> params = new ArrayList<>();
		if (filter.type() != null) {
			conditions.add("d.doc_type = ?");
			params.add(filter.type().name());
		}
		if (filter.status() != null) {
			conditions.add("d.status = ?");
			params.add(filter.status().name());
		}
		String where = conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);

		try (Connection connection = connectionFactory.open()) {
			long total = count(connection, COUNT_DOCUMENTS + where, params);

			List<DocumentSummary> items = new ArrayList<>();
			String pageSql = SELECT_SUMMARY + where + GROUP_AND_ORDER + " LIMIT ? OFFSET ?";
			try (PreparedStatement statement = connection.prepareStatement(pageSql)) {
				int next = bind(statement, params);
				statement.setInt(next, filter.pageSize());
				statement.setLong(next + 1, (long) (filter.page() - 1) * filter.pageSize());
				try (ResultSet rs = statement.executeQuery()) {
					while (rs.next()) {
						items.add(mapSummary(rs));
					}
				}
			}
			return new Page<>(items, total, filter.page(), filter.pageSize());
		} catch (SQLException e) {
			throw new DataAccessException("Cannot search documents", e);
		}
	}

	@Override
	public void addItem(long documentId, long productId, int quantity, BigDecimal unitPrice) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(INSERT_ITEM)) {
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
			throw new DataAccessException("Cannot add document item", e);
		}
	}

	@Override
	public boolean updateItemQuantity(long documentId, long productId, int quantity) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(UPDATE_ITEM_QUANTITY)) {
			statement.setInt(1, quantity);
			statement.setLong(2, documentId);
			statement.setLong(3, productId);
			return statement.executeUpdate() > 0;
		} catch (SQLException e) {
			throw new DataAccessException("Cannot update document item", e);
		}
	}

	@Override
	public boolean removeItem(long documentId, long productId) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(DELETE_ITEM)) {
			statement.setLong(1, documentId);
			statement.setLong(2, productId);
			return statement.executeUpdate() > 0;
		} catch (SQLException e) {
			throw new DataAccessException("Cannot remove document item", e);
		}
	}

	@Override
	public boolean updateStatus(long id, DocumentStatus expected, DocumentStatus next,
	                            LocalDateTime postedAt) {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(UPDATE_STATUS)) {
			statement.setString(1, next.name());
			if (postedAt == null) {
				statement.setNull(2, Types.TIMESTAMP);
			} else {
				statement.setObject(2, postedAt);
			}
			statement.setLong(3, id);
			statement.setString(4, expected.name());
			return statement.executeUpdate() > 0;
		} catch (SQLException e) {
			throw new DataAccessException("Cannot change status of document " + id, e);
		}
	}

	private Optional<Header> readHeader(Connection connection, long id) throws SQLException {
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

	private List<DocumentItemView> readItems(Connection connection, long documentId)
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

	private DocumentSummary mapSummary(ResultSet rs) throws SQLException {
		return new DocumentSummary(
				rs.getLong("id"),
				DocumentType.valueOf(rs.getString("doc_type")),
				DocumentStatus.valueOf(rs.getString("status")),
				rs.getString("username"),
				rs.getObject("created_at", LocalDateTime.class),
				rs.getObject("posted_at", LocalDateTime.class),
				rs.getString("note"),
				rs.getInt("item_count"),
				rs.getBigDecimal("total").setScale(2));
	}

	/** Header columns of a document, used only while assembling a DocumentView. */
	private record Header(DocumentType type, DocumentStatus status, String createdBy,
	                      LocalDateTime createdAt, LocalDateTime postedAt, String note) {
	}
}