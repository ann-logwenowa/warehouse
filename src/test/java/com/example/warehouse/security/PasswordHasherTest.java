package com.example.warehouse.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.security.PasswordHasher.HashedPassword;
import org.junit.jupiter.api.Test;

class PasswordHasherTest {

	private final PasswordHasher hasher = new PasswordHasher();

	@Test
	void samePasswordGetsDifferentSaltAndHash() {
		HashedPassword first = hasher.hash("Secret123");
		HashedPassword second = hasher.hash("Secret123");

		assertNotEquals(first.salt(), second.salt());
		assertNotEquals(first.hash(), second.hash());
	}

	@Test
	void verifyAcceptsCorrectPassword() {
		HashedPassword stored = hasher.hash("Secret123");

		assertTrue(hasher.verify("Secret123", stored.hash(), stored.salt()));
	}

	@Test
	void verifyRejectsWrongPassword() {
		HashedPassword stored = hasher.hash("Secret123");

		assertFalse(hasher.verify("secret123", stored.hash(), stored.salt()));
	}

	@Test
	void storedValuesHaveExpectedLengthAndHidePassword() {
		HashedPassword stored = hasher.hash("Secret123");

		assertEquals(44, stored.hash().length());
		assertEquals(24, stored.salt().length());
		assertFalse(stored.hash().contains("Secret123"));
	}
}