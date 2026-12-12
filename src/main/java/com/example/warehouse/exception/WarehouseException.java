package com.example.warehouse.exception;

/**
 * Base class for all application-specific exceptions.
 * Unchecked, so intermediate layers do not have to declare it everywhere.
 */
public class WarehouseException extends RuntimeException {

	public WarehouseException(String message) {
		super(message);
	}

	public WarehouseException(String message, Throwable cause) {
		super(message, cause);
	}
}