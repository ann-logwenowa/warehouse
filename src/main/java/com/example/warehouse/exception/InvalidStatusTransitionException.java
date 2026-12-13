package com.example.warehouse.exception;

import com.example.warehouse.model.DocumentStatus;

/** Thrown when a document status change is not allowed by the lifecycle rules. */
public class InvalidStatusTransitionException extends BusinessRuleException {

	public InvalidStatusTransitionException(DocumentStatus from, DocumentStatus to) {
		super("Cannot change document status from " + from + " to " + to);
	}
}