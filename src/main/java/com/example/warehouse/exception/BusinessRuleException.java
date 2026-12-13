package com.example.warehouse.exception;

/** Base class for violations of domain rules (as opposed to malformed input). */
public class BusinessRuleException extends WarehouseException {

	public BusinessRuleException(String message) {
		super(message);
	}
}