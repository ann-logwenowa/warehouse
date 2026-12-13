package com.example.warehouse.exception;

/** Thrown when a requested record does not exist. */
public class EntityNotFoundException extends WarehouseException {

	public EntityNotFoundException(String entityName, long id) {
		super(entityName + " with id " + id + " was not found");
	}
}