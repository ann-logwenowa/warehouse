package com.example.warehouse.service.impl;

import com.example.warehouse.exception.ValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Stateless input checks shared by the service classes. */
final class ValidationRules {

	private static final BigDecimal MAX_MONEY = new BigDecimal("9999999999.99");

	private ValidationRules() {
	}

	/** Returns the trimmed text; fails if it is missing or its length is out of range. */
	static String requiredText(String value, String field, int minLength, int maxLength) {
		if (value == null || value.isBlank()) {
			throw new ValidationException(field + " is required");
		}
		String trimmed = value.trim();
		if (trimmed.length() < minLength || trimmed.length() > maxLength) {
			throw new ValidationException(field + " must be between " + minLength
					+ " and " + maxLength + " characters");
		}
		return trimmed;
	}

	/** Returns the trimmed text, or null when the value is missing or blank. */
	static String optionalText(String value, String field, int maxLength) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String trimmed = value.trim();
		if (trimmed.length() > maxLength) {
			throw new ValidationException(field + " must be at most " + maxLength + " characters");
		}
		return trimmed;
	}

	static long requiredId(Long value, String field) {
		if (value == null) {
			throw new ValidationException(field + " is required");
		}
		if (value <= 0) {
			throw new ValidationException(field + " must be a positive number");
		}
		return value;
	}

	/** Checks a money amount (present, not negative, at most 2 decimals) and returns it with scale 2. */
	static BigDecimal money(BigDecimal value, String field) {
		if (value == null) {
			throw new ValidationException(field + " is required");
		}
		if (value.signum() < 0) {
			throw new ValidationException(field + " must not be negative");
		}
		if (value.stripTrailingZeros().scale() > 2) {
			throw new ValidationException(field + " must have at most 2 decimal places");
		}
		if (value.compareTo(MAX_MONEY) > 0) {
			throw new ValidationException(field + " is too large");
		}
		return value.setScale(2, RoundingMode.UNNECESSARY);
	}
}