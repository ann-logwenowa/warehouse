package com.example.warehouse.web;

import com.example.warehouse.exception.AccessDeniedException;
import com.example.warehouse.exception.AuthenticationException;
import com.example.warehouse.exception.BusinessRuleException;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.EntityInUseException;
import com.example.warehouse.exception.EntityNotFoundException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.exception.WarehouseException;

import java.util.logging.Level;
import java.util.logging.Logger;

/** Turns domain exceptions into HTTP responses. The one place that knows the status codes. */
final class ErrorMapper {

	private static final Logger LOG = Logger.getLogger(ErrorMapper.class.getName());

	private ErrorMapper() {
	}

	static ApiResponse toResponse(WarehouseException e, boolean loggedIn) {
		if (e instanceof ValidationException) {
			return ApiResponse.error(400, e.getMessage());
		}
		if (e instanceof AuthenticationException) {
			return ApiResponse.error(401, e.getMessage());
		}
		if (e instanceof AccessDeniedException) {
			return ApiResponse.error(loggedIn ? 403 : 401, e.getMessage());
		}
		if (e instanceof EntityNotFoundException) {
			return ApiResponse.error(404, e.getMessage());
		}
		if (e instanceof DuplicateEntityException
				|| e instanceof EntityInUseException
				|| e instanceof BusinessRuleException) {
			return ApiResponse.error(409, e.getMessage());
		}
		// Technical failures: details go to the log, never to the client.
		LOG.log(Level.SEVERE, "Internal error: " + e.getMessage(), e);
		return ApiResponse.error(500, "Internal server error");
	}
}