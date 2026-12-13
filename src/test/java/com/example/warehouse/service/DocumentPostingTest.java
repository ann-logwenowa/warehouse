package com.example.warehouse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.DocumentItemRequest;
import com.example.warehouse.dto.DocumentRequest;
import com.example.warehouse.dto.DocumentView;
import com.example.warehouse.dto.DocumentWithItemsRequest;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.AccessDeniedException;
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
import com.example.warehouse.service.impl.DocumentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

class DocumentPostingTest {

	private static final UserView KEEPER =
			new UserView(2, "keeper", "Keeper", Role.STOREKEEPER, true);

	private InMemoryProductDao productDao;
	private InMemoryStockDocumentDao documentDao;
	private InMemoryTransactionManager transactions;
	private Product cola;
	private Product chips;
	private DocumentService service;

	@BeforeEach
	void setUp() {
		productDao = new InMemoryProductDao();
		cola = productDao.insert(new Product(0, "SKU-001", "Cola 0.5L", 1, 10,
				new BigDecimal("0.80"), new BigDecimal("1.50"), LocalDateTime.now()));
		chips = productDao.insert(new Product(0, "SKU-002", "Potato Chips", 1, 3,
				new BigDecimal("0.90"), new BigDecimal("1.99"), LocalDateTime.now()));
		documentDao = new InMemoryStockDocumentDao(productDao);
		transactions = new InMemoryTransactionManager(productDao, documentDao);
		service = new DocumentServiceImpl(documentDao, transactions, new AccessControl());
	}

	private int stock(Product product) {
		return productDao.findById(product.id()).orElseThrow().quantity();
	}

	private DocumentView draft(DocumentType type, Product product, int quantity) {
		DocumentView doc = service.createDraft(KEEPER, new DocumentRequest(type, null));
		return service.addItem(KEEPER, doc.id(), new DocumentItemRequest(product.id(), quantity));
	}

	@Test
	void postingReceiptIncreasesStockAndMarksDocumentPosted() {
		DocumentView doc = draft(DocumentType.RECEIPT, cola, 5);

		DocumentView posted = service.post(KEEPER, doc.id());

		assertEquals(15, stock(cola));
		assertEquals(DocumentStatus.POSTED, posted.status());
		assertNotNull(posted.postedAt());
	}

	@Test
	void postingSaleDecreasesStock() {
		DocumentView doc = draft(DocumentType.SALE, cola, 4);

		service.post(KEEPER, doc.id());

		assertEquals(6, stock(cola));
	}

	@Test
	void postingWriteOffDecreasesStock() {
		DocumentView doc = draft(DocumentType.WRITE_OFF, chips, 3);

		service.post(KEEPER, doc.id());

		assertEquals(0, stock(chips));
	}

	@Test
	void saleWithExactStockIsAllowed() {
		DocumentView doc = draft(DocumentType.SALE, cola, 10);

		service.post(KEEPER, doc.id());

		assertEquals(0, stock(cola));
	}

	@Test
	void saleExceedingStockIsRejectedWithDetails() {
		DocumentView doc = draft(DocumentType.SALE, chips, 4);

		InsufficientStockException error = assertThrows(InsufficientStockException.class,
				() -> service.post(KEEPER, doc.id()));

		assertTrue(error.getMessage().contains("SKU-002"));
		assertEquals(3, stock(chips));
		assertEquals(DocumentStatus.DRAFT, service.get(KEEPER, doc.id()).status());
	}

	@Test
	void failedPostingRollsBackLinesProcessedBefore() {
		DocumentView doc = draft(DocumentType.SALE, cola, 5);
		service.addItem(KEEPER, doc.id(), new DocumentItemRequest(chips.id(), 5));

		assertThrows(InsufficientStockException.class, () -> service.post(KEEPER, doc.id()));

		assertEquals(10, stock(cola));
		assertEquals(3, stock(chips));
		assertEquals(DocumentStatus.DRAFT, service.get(KEEPER, doc.id()).status());
		assertEquals(1, transactions.rollbacks());
	}

	@Test
	void successfulPostingCommitsOnce() {
		DocumentView doc = draft(DocumentType.RECEIPT, cola, 1);
		int commitsBefore = transactions.commits();

		service.post(KEEPER, doc.id());

		assertEquals(commitsBefore + 1, transactions.commits());
		assertEquals(0, transactions.rollbacks());
	}

	@Test
	void emptyDocumentCannotBePosted() {
		DocumentView doc = service.createDraft(KEEPER,
				new DocumentRequest(DocumentType.RECEIPT, null));

		assertThrows(BusinessRuleException.class, () -> service.post(KEEPER, doc.id()));
	}

	@Test
	void documentCannotBePostedTwice() {
		DocumentView doc = draft(DocumentType.RECEIPT, cola, 5);
		service.post(KEEPER, doc.id());

		assertThrows(InvalidStatusTransitionException.class,
				() -> service.post(KEEPER, doc.id()));
		assertEquals(15, stock(cola));
	}

	@Test
	void cancelledDocumentCannotBePosted() {
		DocumentView doc = draft(DocumentType.RECEIPT, cola, 5);
		service.cancel(KEEPER, doc.id());

		assertThrows(InvalidStatusTransitionException.class,
				() -> service.post(KEEPER, doc.id()));
		assertEquals(10, stock(cola));
	}

	@Test
	void postingUnknownDocumentFails() {
		assertThrows(EntityNotFoundException.class, () -> service.post(KEEPER, 42));
	}

	@Test
	void postingRequiresLogin() {
		DocumentView doc = draft(DocumentType.RECEIPT, cola, 5);

		assertThrows(AccessDeniedException.class, () -> service.post(null, doc.id()));
	}

	@Test
	void receiptCannotPushStockOverTheMaximum() {
		Product full = productDao.insert(new Product(0, "SKU-009", "Full shelf", 1,
				Integer.MAX_VALUE, new BigDecimal("1.00"), new BigDecimal("2.00"),
				LocalDateTime.now()));
		DocumentView doc = draft(DocumentType.RECEIPT, full, 1);

		assertThrows(BusinessRuleException.class, () -> service.post(KEEPER, doc.id()));
		assertEquals(Integer.MAX_VALUE, stock(full));
	}

	@Test
	void createWithItemsSavesDocumentAndAllLines() {
		DocumentWithItemsRequest request = new DocumentWithItemsRequest(DocumentType.RECEIPT,
				"Delivery", List.of(new DocumentItemRequest(cola.id(), 10),
				new DocumentItemRequest(chips.id(), 5)));

		DocumentView created = service.createWithItems(KEEPER, request);

		assertEquals(DocumentStatus.DRAFT, created.status());
		assertEquals(2, created.items().size());
		assertEquals(new BigDecimal("12.50"), created.total());
		assertEquals(1, transactions.commits());
	}

	@Test
	void createWithItemsRejectsEmptyList() {
		DocumentWithItemsRequest request =
				new DocumentWithItemsRequest(DocumentType.RECEIPT, null, List.of());

		assertThrows(ValidationException.class, () -> service.createWithItems(KEEPER, request));
	}

	@Test
	void createWithItemsRejectsSameProductTwice() {
		DocumentWithItemsRequest request = new DocumentWithItemsRequest(DocumentType.SALE, null,
				List.of(new DocumentItemRequest(cola.id(), 1),
						new DocumentItemRequest(cola.id(), 2)));

		assertThrows(ValidationException.class, () -> service.createWithItems(KEEPER, request));
	}

	@Test
	void createWithItemsWithUnknownProductCreatesNothing() {
		DocumentWithItemsRequest request = new DocumentWithItemsRequest(DocumentType.SALE, null,
				List.of(new DocumentItemRequest(cola.id(), 1),
						new DocumentItemRequest(999L, 1)));

		assertThrows(EntityNotFoundException.class,
				() -> service.createWithItems(KEEPER, request));
		assertTrue(documentDao.findById(1).isEmpty());
		assertEquals(1, transactions.rollbacks());
	}

	@Test
	void createWithItemsUsesPriceByDocumentType() {
		DocumentWithItemsRequest request = new DocumentWithItemsRequest(DocumentType.SALE, null,
				List.of(new DocumentItemRequest(cola.id(), 2)));

		DocumentView created = service.createWithItems(KEEPER, request);

		assertEquals(new BigDecimal("1.50"), created.items().get(0).unitPrice());
	}
}