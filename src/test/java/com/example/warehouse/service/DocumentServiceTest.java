package com.example.warehouse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.DocumentFilter;
import com.example.warehouse.dto.DocumentItemRequest;
import com.example.warehouse.dto.DocumentRequest;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.AccessDeniedException;
import com.example.warehouse.exception.BusinessRuleException;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.exception.InvalidStatusTransitionException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.DocumentStatus;
import com.example.warehouse.model.DocumentType;
import com.example.warehouse.model.Product;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.service.impl.DocumentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

class DocumentServiceTest {

	private static final UserView KEEPER =
			new UserView(2, "keeper", "Keeper", Role.STOREKEEPER, true);

	private InMemoryStockDocumentDao documentDao;
	private Product cola;
	private Product chips;
	private DocumentService service;

	@BeforeEach
	void setUp() {
		InMemoryProductDao productDao = new InMemoryProductDao();
		cola = productDao.insert(new Product(0, "SKU-001", "Cola 0.5L", 1, 0,
				new BigDecimal("0.80"), new BigDecimal("1.50"), LocalDateTime.now()));
		chips = productDao.insert(new Product(0, "SKU-002", "Potato Chips", 1, 0,
				new BigDecimal("0.90"), new BigDecimal("1.99"), LocalDateTime.now()));
		documentDao = new InMemoryStockDocumentDao(productDao);
		service = new DocumentServiceImpl(documentDao,
				new InMemoryTransactionManager(productDao, documentDao), new AccessControl());
	}

	private DocumentView draft(DocumentType type) {
		return service.createDraft(KEEPER, new DocumentRequest(type, null));
	}

	@Test
	void createDraftStartsAsEmptyDraft() {
		DocumentView view = service.createDraft(KEEPER,
				new DocumentRequest(DocumentType.RECEIPT, "  Delivery  "));

		assertEquals(DocumentStatus.DRAFT, view.status());
		assertEquals("Delivery", view.note());
		assertTrue(view.items().isEmpty());
		assertEquals(new BigDecimal("0.00"), view.total());
	}

	@Test
	void createDraftRejectsMissingType() {
		DocumentRequest request = new DocumentRequest(null, null);

		assertThrows(ValidationException.class, () -> service.createDraft(KEEPER, request));
	}

	@Test
	void createDraftRequiresLogin() {
		DocumentRequest request = new DocumentRequest(DocumentType.SALE, null);

		assertThrows(AccessDeniedException.class, () -> service.createDraft(null, request));
	}

	@Test
	void receiptLineUsesPurchasePrice() {
		DocumentView doc = draft(DocumentType.RECEIPT);

		DocumentView updated = service.addItem(KEEPER, doc.id(),
				new DocumentItemRequest(cola.id(), 10));

		assertEquals(new BigDecimal("0.80"), updated.items().get(0).unitPrice());
		assertEquals(new BigDecimal("8.00"), updated.total());
	}

	@Test
	void saleLineUsesSalePrice() {
		DocumentView doc = draft(DocumentType.SALE);

		DocumentView updated = service.addItem(KEEPER, doc.id(),
				new DocumentItemRequest(cola.id(), 4));

		assertEquals(new BigDecimal("1.50"), updated.items().get(0).unitPrice());
		assertEquals(new BigDecimal("6.00"), updated.total());
	}

	@Test
	void totalSumsAllLines() {
		DocumentView doc = draft(DocumentType.RECEIPT);
		service.addItem(KEEPER, doc.id(), new DocumentItemRequest(cola.id(), 10));

		DocumentView updated = service.addItem(KEEPER, doc.id(),
				new DocumentItemRequest(chips.id(), 5));

		assertEquals(2, updated.items().size());
		assertEquals(new BigDecimal("12.50"), updated.total());
	}

	@ParameterizedTest
	@ValueSource(ints = {0, -5, 1_000_001})
	void addItemRejectsInvalidQuantity(int quantity) {
		DocumentView doc = draft(DocumentType.RECEIPT);

		assertThrows(ValidationException.class, () -> service.addItem(KEEPER, doc.id(),
				new DocumentItemRequest(cola.id(), quantity)));
	}

	@Test
	void addItemRejectsMissingQuantity() {
		DocumentView doc = draft(DocumentType.RECEIPT);

		assertThrows(ValidationException.class, () -> service.addItem(KEEPER, doc.id(),
				new DocumentItemRequest(cola.id(), null)));
	}

	@Test
	void addItemRejectsUnknownProduct() {
		DocumentView doc = draft(DocumentType.RECEIPT);

		assertThrows(EntityNotFoundException.class, () -> service.addItem(KEEPER, doc.id(),
				new DocumentItemRequest(999L, 1)));
	}

	@Test
	void addItemRejectsSameProductTwice() {
		DocumentView doc = draft(DocumentType.RECEIPT);
		service.addItem(KEEPER, doc.id(), new DocumentItemRequest(cola.id(), 1));

		assertThrows(DuplicateEntityException.class, () -> service.addItem(KEEPER, doc.id(),
				new DocumentItemRequest(cola.id(), 2)));
	}

	@Test
	void changeItemQuantityRecalculatesLine() {
		DocumentView doc = draft(DocumentType.RECEIPT);
		service.addItem(KEEPER, doc.id(), new DocumentItemRequest(cola.id(), 10));

		DocumentView updated = service.changeItemQuantity(KEEPER, doc.id(), cola.id(), 3);

		assertEquals(3, updated.items().get(0).quantity());
		assertEquals(new BigDecimal("2.40"), updated.total());
	}

	@Test
	void removeItemDeletesLine() {
		DocumentView doc = draft(DocumentType.RECEIPT);
		service.addItem(KEEPER, doc.id(), new DocumentItemRequest(cola.id(), 10));

		DocumentView updated = service.removeItem(KEEPER, doc.id(), cola.id());

		assertTrue(updated.items().isEmpty());
	}

	@Test
	void changeItemQuantityRejectsMissingQuantity() {
		DocumentView doc = draft(DocumentType.RECEIPT);
		service.addItem(KEEPER, doc.id(), new DocumentItemRequest(cola.id(), 1));

		assertThrows(ValidationException.class,
				() -> service.changeItemQuantity(KEEPER, doc.id(), cola.id(), null));
	}

	@Test
	void removeItemThrowsWhenLineMissing() {
		DocumentView doc = draft(DocumentType.RECEIPT);

		assertThrows(EntityNotFoundException.class,
				() -> service.removeItem(KEEPER, doc.id(), cola.id()));
	}

	@Test
	void cancelMovesDraftToCancelled() {
		DocumentView doc = draft(DocumentType.SALE);

		assertEquals(DocumentStatus.CANCELLED, service.cancel(KEEPER, doc.id()).status());
	}

	@Test
	void cancelledDocumentCannotBeEdited() {
		DocumentView doc = draft(DocumentType.RECEIPT);
		service.cancel(KEEPER, doc.id());

		assertThrows(BusinessRuleException.class, () -> service.addItem(KEEPER, doc.id(),
				new DocumentItemRequest(cola.id(), 1)));
	}

	@Test
	void cancelTwiceIsRejected() {
		DocumentView doc = draft(DocumentType.RECEIPT);
		service.cancel(KEEPER, doc.id());

		assertThrows(InvalidStatusTransitionException.class,
				() -> service.cancel(KEEPER, doc.id()));
	}

	@Test
	void postedDocumentCannotBeCancelled() {
		DocumentView doc = draft(DocumentType.RECEIPT);
		documentDao.updateStatus(doc.id(), DocumentStatus.DRAFT, DocumentStatus.POSTED,
				LocalDateTime.now());

		assertThrows(InvalidStatusTransitionException.class,
				() -> service.cancel(KEEPER, doc.id()));
	}

	@Test
	void postedDocumentCannotBeEdited() {
		DocumentView doc = draft(DocumentType.RECEIPT);
		documentDao.updateStatus(doc.id(), DocumentStatus.DRAFT, DocumentStatus.POSTED,
				LocalDateTime.now());

		assertThrows(BusinessRuleException.class,
				() -> service.removeItem(KEEPER, doc.id(), cola.id()));
	}

	@Test
	void getThrowsWhenDocumentMissing() {
		assertThrows(EntityNotFoundException.class, () -> service.get(KEEPER, 42));
	}

	@ParameterizedTest
	@CsvSource({"0,10", "1,0", "1,101"})
	void searchRejectsInvalidPaging(int page, int pageSize) {
		DocumentFilter filter = new DocumentFilter(null, null, page, pageSize);

		assertThrows(ValidationException.class, () -> service.search(KEEPER, filter));
	}
}