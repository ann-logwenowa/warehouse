package com.example.warehouse.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.warehouse.exception.AccessDeniedException;
import com.example.warehouse.exception.AuthenticationException;
import com.example.warehouse.exception.DataAccessException;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.EntityInUseException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.exception.InsufficientStockException;
import com.example.warehouse.exception.ValidationException;
import org.junit.jupiter.api.Test;

class ErrorMapperTest {

	@Test
	void validationErrorIsBadRequest() {
		assertEquals(400, ErrorMapper.toResponse(new ValidationException("bad"), true).status());
	}

	@Test
	void failedLoginIsUnauthorized() {
		assertEquals(401, ErrorMapper.toResponse(new AuthenticationException(), false).status());
	}

	@Test
	void accessDeniedForAnonymousUserIsUnauthorized() {
		assertEquals(401, ErrorMapper.toResponse(new AccessDeniedException("Login required"), false)
				.status());
	}

	@Test
	void accessDeniedForLoggedInUserIsForbidden() {
		assertEquals(403, ErrorMapper.toResponse(new AccessDeniedException("Not allowed"), true)
				.status());
	}

	@Test
	void missingEntityIsNotFoundWithReadableMessage() {
		ApiResponse response = ErrorMapper.toResponse(new EntityNotFoundException("Product", 5), true);

		assertEquals(404, response.status());
		assertEquals("Product with id 5 was not found",
				((ApiResponse.ErrorBody) response.body()).error());
	}

	@Test
	void conflictsAreReportedAs409() {
		assertEquals(409, ErrorMapper.toResponse(new DuplicateEntityException("dup"), true).status());
		assertEquals(409, ErrorMapper.toResponse(new EntityInUseException("used"), true).status());
		assertEquals(409, ErrorMapper.toResponse(new InsufficientStockException("SKU-1", 1, 2), true)
				.status());
	}

	@Test
	void technicalFailureHidesInternalDetails() {
		ApiResponse response = ErrorMapper.toResponse(
				new DataAccessException("Cannot load products", new RuntimeException("secret sql")),
				true);

		assertEquals(500, response.status());
		assertEquals("Internal server error", ((ApiResponse.ErrorBody) response.body()).error());
	}
}