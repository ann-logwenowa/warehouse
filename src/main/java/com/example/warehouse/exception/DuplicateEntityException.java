package com.example.warehouse.exception;

/** Thrown when a unique value (for example an SKU) is already taken. */
public class DuplicateEntityException extends WarehouseException {

	public DuplicateEntityException(String message) {
		super(message);
	}
}