package com.example.warehouse.service;

import com.example.warehouse.dto.DocumentFilter;
import com.example.warehouse.dto.DocumentItemRequest;
import com.example.warehouse.dto.DocumentRequest;
import com.example.warehouse.dto.DocumentSummary;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.dto.Page;
import com.example.warehouse.dto.UserView;

public interface DocumentService {

	DocumentView createDraft(UserView actor, DocumentRequest request);

	DocumentView addItem(UserView actor, long documentId, DocumentItemRequest request);

	DocumentView changeItemQuantity(UserView actor, long documentId, long productId, int quantity);

	DocumentView removeItem(UserView actor, long documentId, long productId);

	DocumentView cancel(UserView actor, long documentId);

	DocumentView get(UserView actor, long documentId);

	Page<DocumentSummary> search(UserView actor, DocumentFilter filter);
}