package com.example.warehouse.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.ProductRequest;
import com.example.warehouse.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

class JsonCodecTest {

	private record Sample(LocalDateTime at, BigDecimal price) {
	}

	private final JsonCodec codec = new JsonCodec();

	@Test
	void writesDateTimeAsIsoTextAndKeepsDecimalScale() {
		String json = codec.toJson(
				new Sample(LocalDateTime.of(2026, 12, 13, 10, 5, 30), new BigDecimal("1.50")));

		assertTrue(json.contains("\"at\":\"2026-12-13T10:05:30\""));
		assertTrue(json.contains("\"price\":1.50"));
	}

	@Test
	void readsRecordWithDecimalsFromNumberAndText() {
		ProductRequest request = codec.fromJson("{\"sku\":\"SKU-1\",\"name\":\"Cola\","
						+ "\"categoryId\":3,\"purchasePrice\":0.8,\"salePrice\":\"1.5\"}",
				ProductRequest.class);

		assertEquals(Long.valueOf(3), request.categoryId());
		assertEquals(new BigDecimal("0.8"), request.purchasePrice());
		assertEquals(new BigDecimal("1.5"), request.salePrice());
	}

	@Test
	void missingFieldBecomesNullSoValidationCanReportIt() {
		ProductRequest request = codec.fromJson("{\"sku\":\"SKU-1\"}", ProductRequest.class);

		assertNull(request.categoryId());
		assertNull(request.salePrice());
	}

	@Test
	void wrongJsonShapeIsReportedAsValidationError() {
		assertThrows(ValidationException.class,
				() -> codec.fromJson("[1, 2, 3]", ProductRequest.class));
	}

	@Test
	void notANumberIsReportedAsValidationError() {
		assertThrows(ValidationException.class, () -> codec.fromJson(
				"{\"salePrice\":\"abc\"}", ProductRequest.class));
	}

	@Test
	void keepsCyrillicAndQuotesReadable() {
		String json = codec.toJson(new ProductRequest("A", "Печенье \"овсяное\" <3", 1L,
				BigDecimal.ONE, BigDecimal.TEN));

		assertTrue(json.contains("Печенье"));
		assertTrue(json.contains("<3"));
	}
}