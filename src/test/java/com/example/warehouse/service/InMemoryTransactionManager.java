package com.example.warehouse.service;

import com.example.warehouse.dao.StockTransaction;
import com.example.warehouse.dao.TransactionManager;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;
import com.example.warehouse.model.Product;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/** Hand-written test double: snapshot before the work, restore it if the work throws. */
final class InMemoryTransactionManager implements TransactionManager {

	private final InMemoryProductDao products;
	private final InMemoryStockDocumentDao documents;
	private int commits;
	private int rollbacks;

	InMemoryTransactionManager(InMemoryProductDao products, InMemoryStockDocumentDao documents) {
		this.products = products;
		this.documents = documents;
	}

	@Override
	public <T> T execute(Work<T> work) {
		Runnable restoreProducts = products.snapshot();
		Runnable restoreDocuments = documents.snapshot();
		try {
			T result = work.run(new Transaction());
			commits++;
			return result;
		} catch (RuntimeException e) {
			restoreProducts.run();
			restoreDocuments.run();
			rollbacks++;
			throw e;
		}
	}

	int commits() {
		return commits;
	}

	int rollbacks() {
		return rollbacks;
	}

	private final class Transaction implements StockTransaction {

		@Override
		public long insertDocument(DocumentType type, long createdBy, LocalDateTime createdAt,
		                           String note) {
			return documents.insert(type, createdBy, createdAt, note);
		}

		@Override
		public void insertItem(long documentId, long productId, int quantity,
		                       BigDecimal unitPrice) {
			documents.addItem(documentId, productId, quantity, unitPrice);
		}

		@Override
		public boolean updateItemQuantity(long documentId, long productId, int quantity) {
			return documents.updateItemQuantity(documentId, productId, quantity);
		}

		@Override
		public boolean removeItem(long documentId, long productId) {
			return documents.removeItem(documentId, productId);
		}

		@Override
		public Optional<DocumentView> lockDocument(long documentId) {
			return documents.findById(documentId);
		}

		@Override
		public Map<Long, Product> findProducts(Collection<Long> productIds) {
			return read(productIds);
		}

		@Override
		public Map<Long, Product> lockProducts(Collection<Long> productIds) {
			return read(productIds);
		}

		@Override
		public void setProductQuantity(long productId, int quantity) {
			products.setQuantity(productId, quantity);
		}

		@Override
		public boolean updateDocumentStatus(long id, DocumentStatus expected,
		                                    DocumentStatus next, LocalDateTime postedAt) {
			return documents.updateStatus(id, expected, next, postedAt);
		}

		private Map<Long, Product> read(Collection<Long> productIds) {
			Map<Long, Product> result = new LinkedHashMap<>();
			for (long id : new TreeSet<>(productIds)) {
				products.findById(id).ifPresent(product -> result.put(id, product));
			}
			return result;
		}
	}
}