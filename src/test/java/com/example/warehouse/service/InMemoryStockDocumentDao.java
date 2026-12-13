package com.example.warehouse.service;

import com.example.warehouse.dao.ProductDao;
import com.example.warehouse.dao.StockDocumentDao;
import com.example.warehouse.dto.DocumentFilter;
import com.example.warehouse.dto.DocumentItemView;
import com.example.warehouse.dto.DocumentSummary;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.dto.Page;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;
import com.example.warehouse.model.Product;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Hand-written test double: keeps documents in memory instead of a database. */
final class InMemoryStockDocumentDao implements StockDocumentDao {

	private record Header(DocumentType type, DocumentStatus status, long createdBy,
	                      LocalDateTime createdAt, LocalDateTime postedAt, String note) {
	}

	private record Line(int quantity, BigDecimal unitPrice) {
	}

	private final Map<Long, Header> headers = new TreeMap<>();
	private final Map<Long, Map<Long, Line>> lines = new TreeMap<>();
	private final ProductDao productDao;
	private long nextId = 1;

	InMemoryStockDocumentDao(ProductDao productDao) {
		this.productDao = productDao;
	}

	@Override
	public long insert(DocumentType type, long createdBy, LocalDateTime createdAt, String note) {
		long id = nextId++;
		headers.put(id, new Header(type, DocumentStatus.DRAFT, createdBy, createdAt, null, note));
		lines.put(id, new LinkedHashMap<>());
		return id;
	}

	@Override
	public Optional<DocumentView> findById(long id) {
		Header header = headers.get(id);
		if (header == null) {
			return Optional.empty();
		}
		List<DocumentItemView> items = new ArrayList<>();
		BigDecimal total = BigDecimal.ZERO.setScale(2);
		for (Map.Entry<Long, Line> entry : lines.get(id).entrySet()) {
			Product product = productDao.findById(entry.getKey()).orElseThrow();
			Line line = entry.getValue();
			BigDecimal lineTotal = line.unitPrice().multiply(BigDecimal.valueOf(line.quantity()));
			items.add(new DocumentItemView(product.id(), product.sku(), product.name(),
					line.quantity(), line.unitPrice(), lineTotal));
			total = total.add(lineTotal);
		}
		return Optional.of(new DocumentView(id, header.type(), header.status(),
				"user-" + header.createdBy(), header.createdAt(), header.postedAt(),
				header.note(), items, total));
	}

	@Override
	public Page<DocumentSummary> search(DocumentFilter filter) {
		return new Page<>(List.of(), 0, filter.page(), filter.pageSize());
	}

	// The methods below are not part of StockDocumentDao: they emulate what the real
	// transaction does, and are used by InMemoryTransactionManager and by tests.

	void addItem(long documentId, long productId, int quantity, BigDecimal unitPrice) {
		Map<Long, Line> documentLines = lines.get(documentId);
		if (documentLines.containsKey(productId)) {
			throw new DuplicateEntityException("This product is already in the document");
		}
		documentLines.put(productId, new Line(quantity, unitPrice));
	}

	boolean updateItemQuantity(long documentId, long productId, int quantity) {
		Map<Long, Line> documentLines = lines.get(documentId);
		Line existing = documentLines.get(productId);
		if (existing == null) {
			return false;
		}
		documentLines.put(productId, new Line(quantity, existing.unitPrice()));
		return true;
	}

	boolean removeItem(long documentId, long productId) {
		return lines.get(documentId).remove(productId) != null;
	}

	boolean updateStatus(long id, DocumentStatus expected, DocumentStatus next,
	                     LocalDateTime postedAt) {
		Header header = headers.get(id);
		if (header == null || header.status() != expected) {
			return false;
		}
		headers.put(id, new Header(header.type(), next, header.createdBy(),
				header.createdAt(), postedAt, header.note()));
		return true;
	}

	/** Returns an action that restores the current contents (deep copy of the lines). */
	Runnable snapshot() {
		Map<Long, Header> savedHeaders = new TreeMap<>(headers);
		Map<Long, Map<Long, Line>> savedLines = new TreeMap<>();
		lines.forEach((id, documentLines) -> savedLines.put(id, new LinkedHashMap<>(documentLines)));
		long savedNextId = nextId;
		return () -> {
			headers.clear();
			headers.putAll(savedHeaders);
			lines.clear();
			savedLines.forEach((id, documentLines) ->
					lines.put(id, new LinkedHashMap<>(documentLines)));
			nextId = savedNextId;
		};
	}
}