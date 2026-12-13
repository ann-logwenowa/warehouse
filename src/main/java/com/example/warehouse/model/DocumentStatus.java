package com.example.warehouse.model;

/**
 * Document lifecycle. Only a draft may move on: to POSTED or CANCELLED.
 * Both of those are final. Names must match the CHECK constraint in schema.sql.
 */
public enum DocumentStatus {
	DRAFT,
	POSTED,
	CANCELLED;

	public boolean canTransitionTo(DocumentStatus next) {
		return this == DRAFT && (next == POSTED || next == CANCELLED);
	}

	/** Items may be added, changed and removed only while the document is a draft. */
	public boolean isEditable() {
		return this == DRAFT;
	}
}