package com.example.warehouse.exception;

/** Thrown when a database operation fails. Wraps the low-level SQLException. */
public class DataAccessException extends WarehouseException {

	public DataAccessException(String message, Throwable cause) {
		super(message, cause);
	}
}