package com.example.warehouse.web;

import com.example.warehouse.dto.DocumentFilter;
import com.example.warehouse.dto.DocumentItemRequest;
import com.example.warehouse.dto.DocumentRequest;
import com.example.warehouse.dto.DocumentWithItemsRequest;
import com.example.warehouse.dto.ItemQuantityRequest;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;
import com.example.warehouse.service.DocumentService;

/** Stock document endpoints. Status rules, stock checks and permissions live in the service. */
public final class DocumentController {

	private final DocumentService documentService;

	public DocumentController(DocumentService documentService) {
		this.documentService = documentService;
	}

	public void register(Router router) {
		router.add("GET", "/api/documents", this::list);
		router.add("GET", "/api/documents/{id}", this::get);
		router.add("POST", "/api/documents", this::createDraft);
		router.add("POST", "/api/documents/with-items", this::createWithItems);
		router.add("POST", "/api/documents/{id}/items", this::addItem);
		router.add("PUT", "/api/documents/{id}/items/{productId}", this::changeQuantity);
		router.add("DELETE", "/api/documents/{id}/items/{productId}", this::removeItem);
		router.add("POST", "/api/documents/{id}/post", this::post);
		router.add("POST", "/api/documents/{id}/cancel", this::cancel);
	}

	private ApiResponse list(RequestContext context) {
		DocumentFilter filter = new DocumentFilter(
				context.queryEnum("type", DocumentType.class),
				context.queryEnum("status", DocumentStatus.class),
				context.queryInt("page", 1),
				context.queryInt("size", 20));
		return ApiResponse.ok(documentService.search(context.user(), filter));
	}

	private ApiResponse get(RequestContext context) {
		return ApiResponse.ok(documentService.get(context.user(), context.pathLong("id")));
	}

	private ApiResponse createDraft(RequestContext context) {
		return ApiResponse.created(
				documentService.createDraft(context.user(), context.body(DocumentRequest.class)));
	}

	private ApiResponse createWithItems(RequestContext context) {
		return ApiResponse.created(documentService.createWithItems(
				context.user(), context.body(DocumentWithItemsRequest.class)));
	}

	private ApiResponse addItem(RequestContext context) {
		return ApiResponse.created(documentService.addItem(context.user(),
				context.pathLong("id"), context.body(DocumentItemRequest.class)));
	}

	private ApiResponse changeQuantity(RequestContext context) {
		return ApiResponse.ok(documentService.changeItemQuantity(context.user(),
				context.pathLong("id"), context.pathLong("productId"),
				context.body(ItemQuantityRequest.class).quantity()));
	}

	private ApiResponse removeItem(RequestContext context) {
		return ApiResponse.ok(documentService.removeItem(context.user(),
				context.pathLong("id"), context.pathLong("productId")));
	}

	private ApiResponse post(RequestContext context) {
		return ApiResponse.ok(documentService.post(context.user(), context.pathLong("id")));
	}

	private ApiResponse cancel(RequestContext context) {
		return ApiResponse.ok(documentService.cancel(context.user(), context.pathLong("id")));
	}
}