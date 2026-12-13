package com.example.warehouse.dao;

import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;
import com.example.warehouse.model.Product;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** Operations available inside one database transaction. All use the same connection. */
public interface StockTransaction {

	long insertDocument(DocumentType type, long createdBy, LocalDateTime createdAt, String note);

	void insertItem(long documentId, long productId, int quantity, BigDecimal unitPrice);

	/** Locks the document row until the transaction ends and returns it with its lines. */
	Optional<DocumentView> lockDocument(long documentId);

	/** Reads products without locking. Unknown ids are simply absent from the result. */
	Map<Long, Product> findProducts(Collection<Long> productIds);

	/** Locks products in ascending id order (prevents deadlocks). Unknown ids are absent. */
	Map<Long, Product> lockProducts(Collection<Long> productIds);

	void setProductQuantity(long productId, int quantity);

	/** Changes the status only if it is still the expected one. */
	boolean updateDocumentStatus(long id, DocumentStatus expected, DocumentStatus next,
	                             LocalDateTime postedAt);

	/** @return true if the line existed and was updated */
	boolean updateItemQuantity(long documentId, long productId, int quantity);

	/** @return true if the line existed and was removed */
	boolean removeItem(long documentId, long productId);
}