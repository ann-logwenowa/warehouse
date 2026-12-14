package com.example.warehouse.logging;

import com.example.warehouse.exception.ConfigurationException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Sends the log of one logger (in production the root logger, so everything) to a rotating
 * file and, optionally, to the console. Close it at shutdown to flush the file.
 */
public final class LoggingConfig implements AutoCloseable {

	private static final int DEFAULT_MAX_FILE_BYTES = 1_000_000;
	private static final int DEFAULT_FILE_COUNT = 5;
	private static final String FILE_NAME = "warehouse-%g.log";

	private final Logger target;
	private final List<Handler> handlers;

	private LoggingConfig(Logger target, List<Handler> handlers) {
		this.target = target;
		this.handlers = handlers;
	}

	/** Production setup: files of up to 1 MB, 5 of them, plus the console. */
	public static LoggingConfig configure(Logger target, Path directory) {
		return configure(target, directory, DEFAULT_MAX_FILE_BYTES, DEFAULT_FILE_COUNT, true);
	}

	/**
	 * @param maxFileBytes a file is closed and a new one started after it grows past this size
	 * @param fileCount    how many files are kept; when exceeded, the oldest is deleted
	 */
	static LoggingConfig configure(Logger target, Path directory, int maxFileBytes,
	                               int fileCount, boolean console) {
		// The file is opened first: if that fails, the existing logging stays as it was.
		List<Handler> handlers = new ArrayList<>();
		handlers.add(openFile(directory, maxFileBytes, fileCount));
		if (console) {
			handlers.add(new ConsoleHandler());
		}
		for (Handler handler : handlers) {
			handler.setFormatter(new LogFormatter());
			handler.setLevel(Level.ALL);
		}
		for (Handler old : target.getHandlers()) {
			target.removeHandler(old);
		}
		for (Handler handler : handlers) {
			target.addHandler(handler);
		}
		target.setUseParentHandlers(false);
		target.setLevel(Level.INFO);
		return new LoggingConfig(target, handlers);
	}

	private static FileHandler openFile(Path directory, int maxFileBytes, int fileCount) {
		try {
			Files.createDirectories(directory);
			// In a FileHandler pattern '%' is special, so a literal one is written as "%%".
			String pattern = directory.toString().replace("%", "%%") + "/" + FILE_NAME;
			FileHandler handler = new FileHandler(pattern, maxFileBytes, fileCount, true);
			handler.setEncoding(StandardCharsets.UTF_8.name());
			return handler;
		} catch (IOException | SecurityException e) {
			throw new ConfigurationException("Cannot open the log file in " + directory, e);
		}
	}

	/** Flushes and closes the files and detaches the handlers. */
	@Override
	public void close() {
		for (Handler handler : handlers) {
			target.removeHandler(handler);
			handler.close();
		}
	}
}