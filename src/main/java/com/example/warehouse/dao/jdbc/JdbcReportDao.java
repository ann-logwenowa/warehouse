package com.example.warehouse.dao.jdbc;

import com.example.warehouse.dao.ReportDao;
import com.example.warehouse.dto.CategoryStockRow;
import com.example.warehouse.dto.ProductSalesRow;
import com.example.warehouse.dto.UserActivityRow;
import com.example.warehouse.exception.DataAccessException;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class JdbcReportDao implements ReportDao {

	// LEFT JOIN keeps categories that have no products; COALESCE turns their NULL sums into 0.
	private static final String STOCK_BY_CATEGORY =
			"SELECT c.name AS category_name, "
					+ "COUNT(p.id) AS product_count, "
					+ "COALESCE(SUM(p.quantity), 0) AS total_units, "
					+ "COALESCE(SUM(p.quantity * p.purchase_price), 0) AS purchase_value, "
					+ "COALESCE(SUM(p.quantity * p.sale_price), 0) AS retail_value, "
					+ "COALESCE(AVG(p.sale_price), 0) AS average_sale_price "
					+ "FROM categories c "
					+ "LEFT JOIN products p ON p.category_id = c.id "
					+ "GROUP BY c.id, c.name "
					+ "ORDER BY c.name";

	// WHERE filters lines before grouping; HAVING filters whole groups after SUM is known.
	// COUNT(DISTINCT d.id): a document with several lines would otherwise be counted per line.
	private static final String SALES_BY_PRODUCT =
			"SELECT p.sku, p.name AS product_name, c.name AS category_name, "
					+ "COUNT(DISTINCT d.id) AS document_count, "
					+ "SUM(i.quantity) AS units, "
					+ "SUM(i.quantity * i.unit_price) AS revenue, "
					+ "AVG(i.unit_price) AS average_unit_price "
					+ "FROM stock_document_items i "
					+ "JOIN stock_documents d ON d.id = i.document_id "
					+ "JOIN products p ON p.id = i.product_id "
					+ "JOIN categories c ON c.id = p.category_id "
					+ "WHERE d.doc_type = ? AND d.status = ? AND d.posted_at >= ? AND d.posted_at < ? "
					+ "GROUP BY p.id, p.sku, p.name, c.name "
					+ "HAVING SUM(i.quantity) >= ? "
					+ "ORDER BY revenue DESC, p.sku "
					+ "LIMIT ?";

	private static final String ACTIVITY_BY_USER =
			"SELECT u.username, d.doc_type, "
					+ "COUNT(DISTINCT d.id) AS document_count, "
					+ "SUM(i.quantity) AS units, "
					+ "SUM(i.quantity * i.unit_price) AS total_value "
					+ "FROM stock_documents d "
					+ "JOIN users u ON u.id = d.created_by "
					+ "JOIN stock_document_items i ON i.document_id = d.id "
					+ "WHERE d.status = ? AND d.posted_at >= ? AND d.posted_at < ? "
					+ "GROUP BY u.id, u.username, d.doc_type "
					+ "ORDER BY u.username, d.doc_type";

	private final ConnectionFactory connectionFactory;

	public JdbcReportDao(ConnectionFactory connectionFactory) {
		this.connectionFactory = connectionFactory;
	}

	@Override
	public List<CategoryStockRow> stockByCategory() {
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(STOCK_BY_CATEGORY);
		     ResultSet rs = statement.executeQuery()) {
			List<CategoryStockRow> result = new ArrayList<>();
			while (rs.next()) {
				result.add(new CategoryStockRow(
						rs.getString("category_name"),
						rs.getLong("product_count"),
						rs.getLong("total_units"),
						money(rs, "purchase_value"),
						money(rs, "retail_value"),
						money(rs, "average_sale_price")));
			}
			return result;
		} catch (SQLException e) {
			throw new DataAccessException("Cannot build the stock report", e);
		}
	}

	@Override
	public List<ProductSalesRow> salesByProduct(LocalDateTime from, LocalDateTime to,
	                                            long minUnits, int limit) {
		List<Object> params = List.of(DocumentType.SALE.name(), DocumentStatus.POSTED.name(),
				from, to, minUnits, limit);
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(SALES_BY_PRODUCT)) {
			JdbcSupport.bind(statement, params);
			try (ResultSet rs = statement.executeQuery()) {
				List<ProductSalesRow> result = new ArrayList<>();
				while (rs.next()) {
					result.add(new ProductSalesRow(
							rs.getString("sku"),
							rs.getString("product_name"),
							rs.getString("category_name"),
							rs.getLong("document_count"),
							rs.getLong("units"),
							money(rs, "revenue"),
							money(rs, "average_unit_price")));
				}
				return result;
			}
		} catch (SQLException e) {
			throw new DataAccessException("Cannot build the sales report", e);
		}
	}

	@Override
	public List<UserActivityRow> activityByUser(LocalDateTime from, LocalDateTime to) {
		List<Object> params = List.of(DocumentStatus.POSTED.name(), from, to);
		try (Connection connection = connectionFactory.open();
		     PreparedStatement statement = connection.prepareStatement(ACTIVITY_BY_USER)) {
			JdbcSupport.bind(statement, params);
			try (ResultSet rs = statement.executeQuery()) {
				List<UserActivityRow> result = new ArrayList<>();
				while (rs.next()) {
					result.add(new UserActivityRow(
							rs.getString("username"),
							DocumentType.valueOf(rs.getString("doc_type")),
							rs.getLong("document_count"),
							rs.getLong("units"),
							money(rs, "total_value")));
				}
				return result;
			}
		} catch (SQLException e) {
			throw new DataAccessException("Cannot build the activity report", e);
		}
	}

	/** Amounts always leave the DAO with exactly two decimals, whatever the database returns. */
	private static BigDecimal money(ResultSet rs, String column) throws SQLException {
		return rs.getBigDecimal(column).setScale(2, RoundingMode.HALF_UP);
	}
}