package com.example.warehouse.service.impl;

import static com.example.warehouse.service.impl.ValidationRules.optionalText;
import static com.example.warehouse.service.impl.ValidationRules.pageParams;
import static com.example.warehouse.service.impl.ValidationRules.positiveQuantity;
import static com.example.warehouse.service.impl.ValidationRules.requiredId;

import com.example.warehouse.dao.StockDocumentDao;
import com.example.warehouse.dao.StockTransaction;
import com.example.warehouse.dao.TransactionManager;
import com.example.warehouse.dto.DocumentFilter;
import com.example.warehouse.dto.DocumentItemRequest;
import com.example.warehouse.dto.DocumentItemView;
import com.example.warehouse.dto.DocumentRequest;
import com.example.warehouse.dto.DocumentSummary;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.dto.DocumentWithItemsRequest;
import com.example.warehouse.dto.Page;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.BusinessRuleException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.exception.InsufficientStockException;
import com.example.warehouse.exception.InvalidStatusTransitionException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;
import com.example.warehouse.model.Product;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.service.DocumentService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.logging.Logger;

public final class DocumentServiceImpl implements DocumentService {

	private static final Logger LOG = Logger.getLogger(DocumentServiceImpl.class.getName());
	private static final int MAX_ITEMS = 200;

	private final StockDocumentDao documentDao;
	private final TransactionManager transactionManager;
	private final AccessControl accessControl;

	/**
	 * Level 1 of race protection: one operation that changes a document or stock at a time
	 * inside this application. An instance field on purpose (not static): the single service
	 * object is created in Main and shared by all request threads. Level 2 is the row
	 * locking (SELECT ... FOR UPDATE) in the database, which also protects against other
	 * processes.
	 */
	private final ReentrantLock stockLock = new ReentrantLock();

	public DocumentServiceImpl(StockDocumentDao documentDao, TransactionManager transactionManager,
	                           AccessControl accessControl) {
		this.documentDao = documentDao;
		this.transactionManager = transactionManager;
		this.accessControl = accessControl;
	}

	@Override
	public DocumentView createDraft(UserView actor, DocumentRequest request) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);
		if (request == null) {
			throw new ValidationException("Request body is required");
		}
		if (request.type() == null) {
			throw new ValidationException("Document type is required");
		}
		String note = optionalText(request.note(), "Note", 255);
		long id = documentDao.insert(request.type(), actor.id(), LocalDateTime.now(), note);
		LOG.info("Document created: id=" + id + ", type=" + request.type()
				+ " by " + actor.username());
		return load(id);
	}

	@Override
	public DocumentView createWithItems(UserView actor, DocumentWithItemsRequest request) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);
		if (request == null) {
			throw new ValidationException("Request body is required");
		}
		if (request.type() == null) {
			throw new ValidationException("Document type is required");
		}
		String note = optionalText(request.note(), "Note", 255);
		Map<Long, Integer> quantities = validateLines(request.items());
		DocumentType type = request.type();

		// No lock needed: nobody else can see the new document yet, and stock is not touched.
		long documentId = transactionManager.execute(tx -> {
			Map<Long, Product> products = tx.findProducts(quantities.keySet());
			for (Long productId : quantities.keySet()) {
				if (!products.containsKey(productId)) {
					throw new EntityNotFoundException("Product", productId);
				}
			}
			long id = tx.insertDocument(type, actor.id(), LocalDateTime.now(), note);
			for (Map.Entry<Long, Integer> line : quantities.entrySet()) {
				Product product = products.get(line.getKey());
				tx.insertItem(id, product.id(), line.getValue(), snapshotPrice(type, product));
			}
			return id;
		});
		LOG.info("Document created with " + quantities.size() + " items: id=" + documentId
				+ ", type=" + type + " by " + actor.username());
		return load(documentId);
	}

	@Override
	public DocumentView addItem(UserView actor, long documentId, DocumentItemRequest request) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);
		if (request == null) {
			throw new ValidationException("Request body is required");
		}
		long productId = requiredId(request.productId(), "Product");
		int quantity = positiveQuantity(request.quantity(), "Quantity");

		return withLock(() -> {
			transactionManager.execute(tx -> {
				DocumentView document = requireEditable(tx, documentId);
				Product product = tx.findProducts(List.of(productId)).get(productId);
				if (product == null) {
					throw new EntityNotFoundException("Product", productId);
				}
				tx.insertItem(documentId, productId, quantity,
						snapshotPrice(document.type(), product));
				return null;
			});
			LOG.info("Item added to document " + documentId + ": product=" + productId
					+ ", quantity=" + quantity + " by " + actor.username());
			return load(documentId);
		});
	}

	@Override
	public DocumentView changeItemQuantity(UserView actor, long documentId, long productId,
	                                       Integer quantity) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);
		int validQuantity = positiveQuantity(quantity, "Quantity");

		return withLock(() -> {
			transactionManager.execute(tx -> {
				requireEditable(tx, documentId);
				if (!tx.updateItemQuantity(documentId, productId, validQuantity)) {
					throw new EntityNotFoundException("Document item for product", productId);
				}
				return null;
			});
			LOG.info("Item quantity changed in document " + documentId + ": product=" + productId
					+ ", quantity=" + validQuantity + " by " + actor.username());
			return load(documentId);
		});
	}

	@Override
	public DocumentView removeItem(UserView actor, long documentId, long productId) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);

		return withLock(() -> {
			transactionManager.execute(tx -> {
				requireEditable(tx, documentId);
				if (!tx.removeItem(documentId, productId)) {
					throw new EntityNotFoundException("Document item for product", productId);
				}
				return null;
			});
			LOG.info("Item removed from document " + documentId + ": product=" + productId
					+ " by " + actor.username());
			return load(documentId);
		});
	}

	@Override
	public DocumentView post(UserView actor, long documentId) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);

		return withLock(() -> {
			transactionManager.execute(tx -> {
				postInTransaction(tx, documentId);
				return null;
			});
			LOG.info("Document posted: id=" + documentId + " by " + actor.username());
			return load(documentId);
		});
	}

	@Override
	public DocumentView cancel(UserView actor, long documentId) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);

		return withLock(() -> {
			transactionManager.execute(tx -> {
				DocumentView document = tx.lockDocument(documentId)
						.orElseThrow(() -> new EntityNotFoundException("Document", documentId));
				if (!document.status().canTransitionTo(DocumentStatus.CANCELLED)) {
					throw new InvalidStatusTransitionException(
							document.status(), DocumentStatus.CANCELLED);
				}
				// Defensive: the row is locked, so the status cannot have changed meanwhile.
				if (!tx.updateDocumentStatus(documentId, DocumentStatus.DRAFT,
						DocumentStatus.CANCELLED, null)) {
					throw new BusinessRuleException(
							"The document was changed by someone else. Reload and try again");
				}
				return null;
			});
			LOG.info("Document cancelled: id=" + documentId + " by " + actor.username());
			return load(documentId);
		});
	}

	@Override
	public DocumentView get(UserView actor, long documentId) {
		accessControl.requireAuthenticated(actor);
		return load(documentId);
	}

	@Override
	public Page<DocumentSummary> search(UserView actor, DocumentFilter filter) {
		accessControl.requireAuthenticated(actor);
		if (filter == null) {
			throw new ValidationException("Filter is required");
		}
		pageParams(filter.page(), filter.pageSize());
		return documentDao.search(filter);
	}

	/** All business rules of posting. Runs inside a transaction: any exception rolls it back. */
	private void postInTransaction(StockTransaction tx, long documentId) {
		DocumentView document = tx.lockDocument(documentId)
				.orElseThrow(() -> new EntityNotFoundException("Document", documentId));
		if (!document.status().canTransitionTo(DocumentStatus.POSTED)) {
			throw new InvalidStatusTransitionException(document.status(), DocumentStatus.POSTED);
		}
		if (document.items().isEmpty()) {
			throw new BusinessRuleException("Cannot post a document without items");
		}

		List<Long> productIds = document.items().stream()
				.map(DocumentItemView::productId)
				.toList();
		// Lock order everywhere: document first, then products by ascending id.
		Map<Long, Product> products = tx.lockProducts(productIds);

		// A receipt adds to the stock; a sale and a write-off take from it.
		int sign = document.type() == DocumentType.RECEIPT ? 1 : -1;
		for (DocumentItemView item : document.items()) {
			Product product = products.get(item.productId());
			if (product == null) {
				throw new EntityNotFoundException("Product", item.productId());
			}
			long newQuantity = (long) product.quantity() + (long) sign * item.quantity();
			if (newQuantity < 0) {
				throw new InsufficientStockException(
						product.sku(), product.quantity(), item.quantity());
			}
			if (newQuantity > Integer.MAX_VALUE) {
				throw new BusinessRuleException("Stock of " + product.sku()
						+ " would exceed the maximum allowed quantity");
			}
			tx.setProductQuantity(product.id(), (int) newQuantity);
		}

		if (!tx.updateDocumentStatus(documentId, DocumentStatus.DRAFT,
				DocumentStatus.POSTED, LocalDateTime.now())) {
			throw new BusinessRuleException(
					"The document was changed by someone else. Reload and try again");
		}
	}

	/** Locks the document row and checks that it is still a draft. */
	private DocumentView requireEditable(StockTransaction tx, long documentId) {
		DocumentView document = tx.lockDocument(documentId)
				.orElseThrow(() -> new EntityNotFoundException("Document", documentId));
		if (!document.status().isEditable()) {
			throw new BusinessRuleException("Document is " + document.status()
					+ " and can no longer be edited");
		}
		return document;
	}

	/** Validates the lines and returns productId -> quantity in the original order. */
	private Map<Long, Integer> validateLines(List<DocumentItemRequest> lines) {
		if (lines == null || lines.isEmpty()) {
			throw new ValidationException("Document must contain at least one item");
		}
		if (lines.size() > MAX_ITEMS) {
			throw new ValidationException("Document may contain at most " + MAX_ITEMS + " items");
		}
		Map<Long, Integer> quantities = new LinkedHashMap<>();
		for (DocumentItemRequest line : lines) {
			if (line == null) {
				throw new ValidationException("Item is required");
			}
			long productId = requiredId(line.productId(), "Product");
			int quantity = positiveQuantity(line.quantity(), "Quantity");
			if (quantities.putIfAbsent(productId, quantity) != null) {
				throw new ValidationException(
						"Product " + productId + " is listed more than once");
			}
		}
		return quantities;
	}

	/** The price is a snapshot of the catalog price at the moment the line is created. */
	private BigDecimal snapshotPrice(DocumentType type, Product product) {
		return type == DocumentType.SALE ? product.salePrice() : product.purchasePrice();
	}

	private DocumentView load(long documentId) {
		return documentDao.findById(documentId)
				.orElseThrow(() -> new EntityNotFoundException("Document", documentId));
	}

	private <T> T withLock(Supplier<T> action) {
		stockLock.lock();
		try {
			return action.get();
		} finally {
			stockLock.unlock();
		}
	}
}