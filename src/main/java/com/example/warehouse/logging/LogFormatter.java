package com.example.warehouse.logging;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;

/**
 * One log record per line: time, level (ERROR, WARN, INFO), short logger name, message.
 * A stack trace, if there is one, follows on the next lines. The message is cleaned so that
 * text typed by a user (a login name, a URL) can never add fake lines to the log.
 */
public final class LogFormatter extends Formatter {

	private static final DateTimeFormatter TIME =
			DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT);
	private static final String LINE_END = System.lineSeparator();
	private static final int MAX_MESSAGE_LENGTH = 2000;
	private static final int MAX_STACK_FRAMES = 40;

	private final ZoneId zone;

	public LogFormatter() {
		this(ZoneId.systemDefault());
	}

	/** A fixed time zone makes the output predictable in tests. */
	LogFormatter(ZoneId zone) {
		this.zone = zone;
	}

	@Override
	public String format(LogRecord record) {
		StringBuilder out = new StringBuilder();
		out.append(TIME.format(LocalDateTime.ofInstant(record.getInstant(), zone)))
				.append(' ').append(String.format("%-5s", levelName(record.getLevel())))
				.append(" [").append(shortName(record.getLoggerName())).append("] ");
		String message = formatMessage(record);
		out.append(clean(message == null ? "" : message)).append(LINE_END);
		appendThrowable(out, record.getThrown());
		return out.toString();
	}

	private static String levelName(Level level) {
		if (level.intValue() >= Level.SEVERE.intValue()) {
			return "ERROR";
		}
		if (level.intValue() >= Level.WARNING.intValue()) {
			return "WARN";
		}
		return level.getName();
	}

	/** "com.example.warehouse.service.impl.UserServiceImpl" becomes "UserServiceImpl". */
	private static String shortName(String loggerName) {
		if (loggerName == null || loggerName.isEmpty()) {
			return "root";
		}
		return loggerName.substring(loggerName.lastIndexOf('.') + 1);
	}

	/**
	 * The stack trace is written by hand: the JDK helper that prints it straight to a writer
	 * would have to be called, and this project must not contain such calls at all.
	 */
	private static void appendThrowable(StringBuilder out, Throwable thrown) {
		Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		String prefix = "";
		for (Throwable current = thrown; current != null && seen.add(current);
		     current = current.getCause()) {
			out.append(prefix).append(clean(current.toString())).append(LINE_END);
			StackTraceElement[] frames = current.getStackTrace();
			int shown = Math.min(frames.length, MAX_STACK_FRAMES);
			for (int i = 0; i < shown; i++) {
				out.append("\tat ").append(frames[i]).append(LINE_END);
			}
			if (frames.length > shown) {
				out.append("\t... ").append(frames.length - shown).append(" more").append(LINE_END);
			}
			prefix = "Caused by: ";
		}
	}

	/** Shortens the text and replaces line breaks and other control characters. */
	private static String clean(String text) {
		String cut = text.length() > MAX_MESSAGE_LENGTH
				? text.substring(0, MAX_MESSAGE_LENGTH) + "…" : text;
		StringBuilder out = new StringBuilder(cut.length());
		for (int i = 0; i < cut.length(); i++) {
			char c = cut.charAt(i);
			if (c == '\n') {
				out.append("\\n");
			} else if (c == '\r') {
				out.append("\\r");
			} else if (Character.isISOControl(c) && c != '\t') {
				out.append('?');
			} else {
				out.append(c);
			}
		}
		return out.toString();
	}
}