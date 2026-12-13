package com.example.warehouse.exception;

/** Thrown when user input does not satisfy validation rules. */
public class ValidationException extends WarehouseException {

	public ValidationException(String message) {
		super(message);
	}
}