package com.example.warehouse.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.logging.Level;
import java.util.logging.LogRecord;

class LogFormatterTest {

	private final LogFormatter formatter = new LogFormatter(ZoneOffset.UTC);

	private static LogRecord record(Level level, String loggerName, String message) {
		LogRecord record = new LogRecord(level, message);
		record.setLoggerName(loggerName);
		record.setInstant(Instant.parse("2026-12-14T10:05:30.123Z"));
		return record;
	}

	@ParameterizedTest
	@CsvSource({"SEVERE,ERROR", "WARNING,WARN", "INFO,INFO"})
	void levelsAreShownAsErrorWarnInfo(String javaLevel, String shown) {
		String line = formatter.format(record(Level.parse(javaLevel), "X", "text"));

		assertTrue(line.contains(" " + String.format("%-5s", shown) + " [X] text"), line);
	}

	@Test
	void lineHasTimeLevelShortLoggerNameAndMessage() {
		String line = formatter.format(record(Level.INFO,
				"com.example.warehouse.service.impl.UserServiceImpl", "User logged in"));

		assertEquals("2026-12-14 10:05:30.123 INFO  [UserServiceImpl] User logged in"
				+ System.lineSeparator(), line);
	}

	@Test
	void messageParametersAreFilledIn() {
		LogRecord record = record(Level.INFO, "X", "User {0} logged in");
		record.setParameters(new Object[] {"admin"});

		assertTrue(formatter.format(record).contains("User admin logged in"));
	}

	@Test
	void missingLoggerNameIsShownAsRoot() {
		assertTrue(formatter.format(record(Level.INFO, null, "text")).contains("[root] text"));
	}

	@Test
	void nullMessageIsShownAsEmptyText() {
		assertTrue(formatter.format(record(Level.INFO, "X", null)).contains("[X] "));
	}

	@Test
	void lineBreaksInMessageCannotForgeLogLines() {
		String line = formatter.format(record(Level.WARNING, "X",
				"Failed login for 'x'\n2026-01-01 00:00:00.000 INFO  [Fake] Admin logged in"));

		assertEquals(1, line.lines().count());
		assertTrue(line.contains("'x'\\n2026-01-01"));
	}

	@Test
	void veryLongMessageIsCut() {
		String line = formatter.format(record(Level.INFO, "X", "x".repeat(5000)));

		assertTrue(line.length() < 2100);
		assertTrue(line.contains("…"));
	}

	@Test
	void stackTraceListsExceptionAndCauses() {
		LogRecord record = record(Level.SEVERE, "X", "Internal error");
		record.setThrown(new IllegalStateException("outer", new IllegalArgumentException("inner")));

		String result = formatter.format(record);

		assertTrue(result.contains("java.lang.IllegalStateException: outer"));
		assertTrue(result.contains("Caused by: java.lang.IllegalArgumentException: inner"));
		assertTrue(result.contains("\tat com.example.warehouse.logging.LogFormatterTest"));
	}

	@Test
	void lineBreaksInExceptionMessageStayOnOneLine() {
		LogRecord record = record(Level.SEVERE, "X", "Internal error");
		record.setThrown(new RuntimeException("first\nsecond line"));

		String result = formatter.format(record);

		assertTrue(result.lines().noneMatch(line -> line.equals("second line")));
		assertTrue(result.contains("first\\nsecond line"));
	}
}