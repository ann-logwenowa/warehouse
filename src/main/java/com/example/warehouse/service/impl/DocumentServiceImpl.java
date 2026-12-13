package com.example.warehouse.service.impl;

import static com.example.warehouse.service.impl.ValidationRules.optionalText;
import static com.example.warehouse.service.impl.ValidationRules.pageParams;
import static com.example.warehouse.service.impl.ValidationRules.positiveQuantity;
import static com.example.warehouse.service.impl.ValidationRules.requiredId;

import com.example.warehouse.dao.ProductDao;
import com.example.warehouse.dao.StockDocumentDao;
import com.example.warehouse.dto.DocumentFilter;
import com.example.warehouse.dto.DocumentItemRequest;
import com.example.warehouse.dto.DocumentRequest;
import com.example.warehouse.dto.DocumentSummary;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.dto.Page;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.BusinessRuleException;
import com.example.warehouse.exception.EntityNotFoundException;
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
import java.util.logging.Logger;

public final class DocumentServiceImpl implements DocumentService {

	private static final Logger LOG = Logger.getLogger(DocumentServiceImpl.class.getName());

	private final StockDocumentDao documentDao;
	private final ProductDao productDao;
	private final AccessControl accessControl;

	public DocumentServiceImpl(StockDocumentDao documentDao, ProductDao productDao,
	                           AccessControl accessControl) {
		this.documentDao = documentDao;
		this.productDao = productDao;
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
	public DocumentView addItem(UserView actor, long documentId, DocumentItemRequest request) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);
		if (request == null) {
			throw new ValidationException("Request body is required");
		}
		long productId = requiredId(request.productId(), "Product");
		int quantity = positiveQuantity(request.quantity(), "Quantity");
		DocumentView document = requireEditable(documentId);
		Product product = productDao.findById(productId)
				.orElseThrow(() -> new EntityNotFoundException("Product", productId));

		// The price is a snapshot of the catalog price at the moment the line is added.
		BigDecimal unitPrice = document.type() == DocumentType.SALE
				? product.salePrice() : product.purchasePrice();
		documentDao.addItem(documentId, productId, quantity, unitPrice);
		LOG.info("Item added to document " + documentId + ": product=" + productId
				+ ", quantity=" + quantity + " by " + actor.username());
		return load(documentId);
	}

	@Override
	public DocumentView changeItemQuantity(UserView actor, long documentId, long productId,
	                                       int quantity) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);
		int validQuantity = positiveQuantity(quantity, "Quantity");
		requireEditable(documentId);
		if (!documentDao.updateItemQuantity(documentId, productId, validQuantity)) {
			throw new EntityNotFoundException("Document item for product", productId);
		}
		LOG.info("Item quantity changed in document " + documentId + ": product=" + productId
				+ ", quantity=" + validQuantity + " by " + actor.username());
		return load(documentId);
	}

	@Override
	public DocumentView removeItem(UserView actor, long documentId, long productId) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);
		requireEditable(documentId);
		if (!documentDao.removeItem(documentId, productId)) {
			throw new EntityNotFoundException("Document item for product", productId);
		}
		LOG.info("Item removed from document " + documentId + ": product=" + productId
				+ " by " + actor.username());
		return load(documentId);
	}

	@Override
	public DocumentView cancel(UserView actor, long documentId) {
		accessControl.requireRole(actor, Role.ADMIN, Role.STOREKEEPER);
		DocumentView document = load(documentId);
		if (!document.status().canTransitionTo(DocumentStatus.CANCELLED)) {
			throw new InvalidStatusTransitionException(document.status(), DocumentStatus.CANCELLED);
		}
		// The UPDATE succeeds only if the status is still the one we just checked.
		if (!documentDao.updateStatus(documentId, DocumentStatus.DRAFT,
				DocumentStatus.CANCELLED, null)) {
			throw new BusinessRuleException(
					"The document was changed by someone else. Reload and try again");
		}
		LOG.info("Document cancelled: id=" + documentId + " by " + actor.username());
		return load(documentId);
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

	private DocumentView load(long documentId) {
		return documentDao.findById(documentId)
				.orElseThrow(() -> new EntityNotFoundException("Document", documentId));
	}

	private DocumentView requireEditable(long documentId) {
		DocumentView document = load(documentId);
		if (!document.status().isEditable()) {
			throw new BusinessRuleException("Document is " + document.status()
					+ " and can no longer be edited");
		}
		return document;
	}
}