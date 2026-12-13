package com.example.warehouse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.warehouse.dto.DocumentItemRequest;
import com.example.warehouse.dto.DocumentWithItemsRequest;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.InsufficientStockException;
import com.example.warehouse.model.DocumentType;
import com.example.warehouse.model.Product;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.service.impl.DocumentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Many threads post documents for the same product at the same moment.
 * The in-memory doubles are NOT thread-safe by themselves, so these tests pass only
 * because the service serializes the critical operations with its ReentrantLock.
 */
class ConcurrentPostingTest {

	private static final UserView KEEPER =
			new UserView(2, "keeper", "Keeper", Role.STOREKEEPER, true);
	private static final int INITIAL_STOCK = 5;
	private static final int THREADS = 20;

	private InMemoryProductDao productDao;
	private Product product;
	private DocumentService service;

	private record Outcome(int posted, int rejected) {
	}

	@BeforeEach
	void setUp() {
		productDao = new InMemoryProductDao();
		product = productDao.insert(new Product(0, "SKU-001", "Last units", 1, INITIAL_STOCK,
				new BigDecimal("0.80"), new BigDecimal("1.50"), LocalDateTime.now()));
		InMemoryStockDocumentDao documentDao = new InMemoryStockDocumentDao(productDao);
		service = new DocumentServiceImpl(documentDao,
				new InMemoryTransactionManager(productDao, documentDao), new AccessControl());
	}

	private int stock() {
		return productDao.findById(product.id()).orElseThrow().quantity();
	}

	private List<Long> createDrafts(DocumentType type, int quantityPerDocument) {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < THREADS; i++) {
			ids.add(service.createWithItems(KEEPER, new DocumentWithItemsRequest(type, null,
					List.of(new DocumentItemRequest(product.id(), quantityPerDocument)))).id());
		}
		return ids;
	}

	/** Posts every document from its own thread; all threads are released at the same time. */
	private Outcome postAllAtOnce(List<Long> documentIds) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(documentIds.size());
		try {
			CountDownLatch start = new CountDownLatch(1);
			AtomicInteger posted = new AtomicInteger();
			AtomicInteger rejected = new AtomicInteger();
			List<Future<Object>> futures = new ArrayList<>();
			for (long id : documentIds) {
				futures.add(pool.submit(() -> {
					start.await();
					try {
						service.post(KEEPER, id);
						posted.incrementAndGet();
					} catch (InsufficientStockException e) {
						rejected.incrementAndGet();
					}
					return null;
				}));
			}
			start.countDown();
			for (Future<Object> future : futures) {
				future.get(10, TimeUnit.SECONDS);
			}
			return new Outcome(posted.get(), rejected.get());
		} finally {
			pool.shutdownNow();
		}
	}

	@Test
	void concurrentSalesNeverSellMoreThanInStock() throws Exception {
		List<Long> sales = createDrafts(DocumentType.SALE, 1);

		Outcome outcome = postAllAtOnce(sales);

		assertEquals(INITIAL_STOCK, outcome.posted());
		assertEquals(THREADS - INITIAL_STOCK, outcome.rejected());
		assertEquals(0, stock());
	}

	@Test
	void concurrentReceiptsDoNotLoseUpdates() throws Exception {
		List<Long> receipts = createDrafts(DocumentType.RECEIPT, 3);

		Outcome outcome = postAllAtOnce(receipts);

		assertEquals(THREADS, outcome.posted());
		assertEquals(0, outcome.rejected());
		assertEquals(INITIAL_STOCK + THREADS * 3, stock());
	}
}