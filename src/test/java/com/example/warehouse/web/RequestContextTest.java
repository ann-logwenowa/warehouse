package com.example.warehouse.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.ProductRequest;
import com.example.warehouse.dto.ProductSortField;
import com.example.warehouse.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.time.LocalDate;

class RequestContextTest {

	private RequestContext context(String rawQuery) {
		return new RequestContext(Map.of(), RequestContext.parseQuery(rawQuery), new byte[0],
				new JsonCodec(), null, null);
	}

	private RequestContext contextWithBody(String body) {
		return new RequestContext(Map.of(), Map.of(), body.getBytes(StandardCharsets.UTF_8),
				new JsonCodec(), null, null);
	}

	@Test
	void parseQueryDecodesPlusAndPercentSequences() {
		Map<String, String> query = RequestContext.parseQuery("q=cola+0.5&name=%D0%BF%D0%B5&flag");

		assertEquals("cola 0.5", query.get("q"));
		assertEquals("пе", query.get("name"));
		assertEquals("", query.get("flag"));
	}

	@Test
	void parseQueryRejectsBrokenPercentSequence() {
		assertThrows(ValidationException.class, () -> RequestContext.parseQuery("q=%zz"));
	}

	@Test
	void queryIntUsesDefaultWhenMissingOrBlank() {
		assertEquals(20, context("size=").queryInt("size", 20));
		assertEquals(20, context(null).queryInt("size", 20));
	}

	@Test
	void queryIntParsesValueAndRejectsText() {
		assertEquals(5, context("page=5").queryInt("page", 1));
		assertThrows(ValidationException.class, () -> context("page=abc").queryInt("page", 1));
	}

	@Test
	void queryLongAndDecimalAreNullWhenMissing() {
		assertNull(context("").queryLong("categoryId"));
		assertNull(context("").queryDecimal("minPrice"));
	}

	@Test
	void queryDecimalParsesAndRejects() {
		assertEquals(new BigDecimal("1.50"), context("minPrice=1.50").queryDecimal("minPrice"));
		assertThrows(ValidationException.class,
				() -> context("minPrice=cheap").queryDecimal("minPrice"));
	}

	@Test
	void queryBooleanAcceptsOnlyTrueAndFalse() {
		assertTrue(context("inStock=TRUE").queryBoolean("inStock"));
		assertFalse(context("inStock=false").queryBoolean("inStock"));
		assertFalse(context("").queryBoolean("inStock"));
		assertThrows(ValidationException.class, () -> context("inStock=yes").queryBoolean("inStock"));
	}

	@Test
	void queryEnumIsCaseInsensitiveAndRejectsUnknownValues() {
		assertEquals(ProductSortField.SALE_PRICE,
				context("sort=sale_price").queryEnum("sort", ProductSortField.class));
		assertNull(context("").queryEnum("sort", ProductSortField.class));
		assertThrows(ValidationException.class,
				() -> context("sort=color").queryEnum("sort", ProductSortField.class));
	}

	@Test
	void pathLongRejectsText() {
		RequestContext context = new RequestContext(Map.of("id", "abc"), Map.of(), new byte[0],
				new JsonCodec(), null, null);

		assertThrows(ValidationException.class, () -> context.pathLong("id"));
	}

	@Test
	void pathLongParsesNumber() {
		RequestContext context = new RequestContext(Map.of("id", "42"), Map.of(), new byte[0],
				new JsonCodec(), null, null);

		assertEquals(42L, context.pathLong("id"));
	}

	@Test
	void bodyRejectsEmptyRequest() {
		assertThrows(ValidationException.class,
				() -> contextWithBody("").body(ProductRequest.class));
	}

	@Test
	void bodyRejectsJsonNull() {
		assertThrows(ValidationException.class,
				() -> contextWithBody("null").body(ProductRequest.class));
	}

	@Test
	void bodyParsesJson() {
		ProductRequest request = contextWithBody("{\"sku\":\"SKU-1\"}").body(ProductRequest.class);

		assertEquals("SKU-1", request.sku());
	}

	@Test
	void queryDateParsesIsoDate() {
		assertEquals(LocalDate.of(2026, 12, 14), context("from=2026-12-14").queryDate("from"));
	}

	@Test
	void queryDateIsNullWhenMissing() {
		assertNull(context("").queryDate("from"));
	}

	@Test
	void queryDateRejectsOtherFormats() {
		assertThrows(ValidationException.class, () -> context("from=14.12.2026").queryDate("from"));
		assertThrows(ValidationException.class, () -> context("from=2026-13-40").queryDate("from"));
	}
}