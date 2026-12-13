package com.example.warehouse.dao;

import com.example.warehouse.dto.DocumentFilter;
import com.example.warehouse.dto.DocumentSummary;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.dto.Page;
import com.example.warehouse.model.DocumentType;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Standalone (non-transactional) document operations. Everything that changes lines,
 * status or stock goes through {@link StockTransaction} instead.
 */
public interface StockDocumentDao {

	/** Creates an empty DRAFT document and returns its generated id. */
	long insert(DocumentType type, long createdBy, LocalDateTime createdAt, String note);

	/** Loads a document with all its lines. */
	Optional<DocumentView> findById(long id);

	/** Filters, counts and paginates entirely in SQL. */
	Page<DocumentSummary> search(DocumentFilter filter);
}