package com.example.warehouse.service;

import com.example.warehouse.dto.*;

public interface DocumentService {

	DocumentView createDraft(UserView actor, DocumentRequest request);

	DocumentView addItem(UserView actor, long documentId, DocumentItemRequest request);

	DocumentView changeItemQuantity(UserView actor, long documentId, long productId, Integer quantity);

	DocumentView removeItem(UserView actor, long documentId, long productId);

	/** Creates a draft and all its lines atomically: either everything is saved or nothing. */
	DocumentView createWithItems(UserView actor, DocumentWithItemsRequest request);

	/**
	 * Posts a draft in one transaction: changes the stock of every product in the document
	 * and marks the document POSTED. If any line fails, nothing is changed.
	 */
	DocumentView post(UserView actor, long documentId);

	DocumentView cancel(UserView actor, long documentId);

	DocumentView get(UserView actor, long documentId);

	Page<DocumentSummary> search(UserView actor, DocumentFilter filter);
}