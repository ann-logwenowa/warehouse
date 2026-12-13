package com.example.warehouse.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DocumentStatusTest {

	@ParameterizedTest
	@CsvSource({
			"DRAFT, POSTED, true",
			"DRAFT, CANCELLED, true",
			"DRAFT, DRAFT, false",
			"POSTED, DRAFT, false",
			"POSTED, CANCELLED, false",
			"CANCELLED, POSTED, false",
			"CANCELLED, DRAFT, false"
	})
	void transitionsFollowLifecycleRules(DocumentStatus from, DocumentStatus to, boolean allowed) {
		assertEquals(allowed, from.canTransitionTo(to));
	}

	@Test
	void onlyDraftIsEditable() {
		assertTrue(DocumentStatus.DRAFT.isEditable());
		assertFalse(DocumentStatus.POSTED.isEditable());
		assertFalse(DocumentStatus.CANCELLED.isEditable());
	}
}