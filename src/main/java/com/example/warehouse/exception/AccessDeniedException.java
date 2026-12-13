package com.example.warehouse.exception;

/** Thrown when the current user is missing or has no permission for the action. */
public class AccessDeniedException extends WarehouseException {

	public AccessDeniedException(String message) {
		super(message);
	}
}