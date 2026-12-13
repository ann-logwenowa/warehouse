package com.example.warehouse.dao;

import com.example.warehouse.dto.DocumentFilter;
import com.example.warehouse.dto.DocumentSummary;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.dto.Page;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

public interface StockDocumentDao {

	/** Creates an empty DRAFT document and returns its generated id. */
	long insert(DocumentType type, long createdBy, LocalDateTime createdAt, String note);

	/** Loads a document with all its lines. */
	Optional<DocumentView> findById(long id);

	/** Filters, counts and paginates entirely in SQL. */
	Page<DocumentSummary> search(DocumentFilter filter);

	/** @throws com.example.warehouse.exception.DuplicateEntityException if the product is already a line */
	void addItem(long documentId, long productId, int quantity, BigDecimal unitPrice);

	/** @return true if the line existed and was updated */
	boolean updateItemQuantity(long documentId, long productId, int quantity);

	/** @return true if the line existed and was removed */
	boolean removeItem(long documentId, long productId);

	/**
	 * Changes the status only if the document is still in the expected one.
	 *
	 * @return false if the document does not exist or its status was already different
	 */
	boolean updateStatus(long id, DocumentStatus expected, DocumentStatus next,
	                     LocalDateTime postedAt);
}