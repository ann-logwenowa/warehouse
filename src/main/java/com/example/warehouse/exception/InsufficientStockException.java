package com.example.warehouse.exception;

/** Thrown when a sale or write-off asks for more units than the warehouse holds. */
public class InsufficientStockException extends BusinessRuleException {

	public InsufficientStockException(String sku, int available, int requested) {
		super("Not enough stock for " + sku + ": available " + available
				+ ", requested " + requested);
	}
}