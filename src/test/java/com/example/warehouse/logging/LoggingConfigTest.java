package com.example.warehouse.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

class LoggingConfigTest {

	private Logger logger;

	@BeforeEach
	void setUp() {
		// A private logger per test: the real root logger is never touched.
		logger = Logger.getLogger("LoggingConfigTest-" + System.nanoTime());
	}

	private LoggingConfig configure(Path directory) {
		return LoggingConfig.configure(logger, directory, 1_000_000, 3, false);
	}

	private static String read(Path file) throws IOException {
		return Files.readString(file, StandardCharsets.UTF_8);
	}

	@Test
	void writesUtf8LinesWithAllThreeLevels(@TempDir Path directory) throws IOException {
		try (LoggingConfig ignored = configure(directory)) {
			logger.info("Product created: Печенье");
			logger.warning("Failed login");
			logger.severe("Database down");
		}

		String content = read(directory.resolve("warehouse-0.log"));

		assertEquals(3, content.lines().count());
		assertTrue(content.contains("INFO  ["));
		assertTrue(content.contains("WARN  ["));
		assertTrue(content.contains("ERROR ["));
		assertTrue(content.contains("Product created: Печенье"));
	}

	@Test
	void messagesBelowInfoAreNotWritten(@TempDir Path directory) throws IOException {
		try (LoggingConfig ignored = configure(directory)) {
			logger.fine("hidden detail");
			logger.info("shown");
		}

		String content = read(directory.resolve("warehouse-0.log"));

		assertFalse(content.contains("hidden detail"));
		assertTrue(content.contains("shown"));
	}

	@Test
	void nextRunAppendsToTheSameFile(@TempDir Path directory) throws IOException {
		try (LoggingConfig first = configure(directory)) {
			logger.info("first run");
		}
		try (LoggingConfig second = configure(directory)) {
			logger.info("second run");
		}

		String content = read(directory.resolve("warehouse-0.log"));

		assertTrue(content.contains("first run"));
		assertTrue(content.contains("second run"));
	}

	@Test
	void createsMissingDirectories(@TempDir Path directory) {
		Path nested = directory.resolve("nested").resolve("logs");

		try (LoggingConfig ignored = configure(nested)) {
			logger.info("hello");
		}

		assertTrue(Files.exists(nested.resolve("warehouse-0.log")));
	}

	@Test
	void percentSignInDirectoryNameIsTakenLiterally(@TempDir Path directory) throws IOException {
		Path odd = Files.createDirectories(directory.resolve("100%-done"));

		try (LoggingConfig ignored = configure(odd)) {
			logger.info("hello");
		}

		assertTrue(Files.exists(odd.resolve("warehouse-0.log")));
	}

	@Test
	void oldFilesAreRotatedAndOldestDeleted(@TempDir Path directory) throws IOException {
		try (LoggingConfig ignored = LoggingConfig.configure(logger, directory, 500, 3, false)) {
			for (int i = 0; i < 40; i++) {
				logger.info("Message number " + i + " with some padding to make the line longer");
			}
		}

		assertTrue(Files.exists(directory.resolve("warehouse-1.log")));
		assertTrue(Files.exists(directory.resolve("warehouse-2.log")));
		assertFalse(Files.exists(directory.resolve("warehouse-3.log")));
		StringBuilder all = new StringBuilder();
		for (int i = 0; i < 3; i++) {
			all.append(read(directory.resolve("warehouse-" + i + ".log")));
		}
		assertTrue(all.toString().contains("Message number 39 with"));
		assertFalse(all.toString().contains("Message number 0 with"));
	}

	@Test
	void closeDetachesTheHandlers(@TempDir Path directory) {
		LoggingConfig config = configure(directory);
		assertEquals(1, logger.getHandlers().length);

		config.close();

		assertEquals(0, logger.getHandlers().length);
	}
}