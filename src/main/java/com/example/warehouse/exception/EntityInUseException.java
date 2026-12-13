package com.example.warehouse.exception;

/** Thrown when a record cannot be deleted because other records still reference it. */
public class EntityInUseException extends WarehouseException {

	public EntityInUseException(String message) {
		super(message);
	}
}