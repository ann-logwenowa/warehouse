package com.example.warehouse.web;

import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.ValidationException;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** Everything an endpoint needs to know about one request. Immutable after creation. */
public final class RequestContext {

	private final Map<String, String> pathParams;
	private final Map<String, String> query;
	private final byte[] body;
	private final JsonCodec json;
	private final String sessionToken;
	private final UserView user;

	RequestContext(Map<String, String> pathParams, Map<String, String> query, byte[] body,
	               JsonCodec json, String sessionToken, UserView user) {
		this.pathParams = pathParams;
		this.query = query;
		this.body = body;
		this.json = json;
		this.sessionToken = sessionToken;
		this.user = user;
	}

	/** The logged-in user, or null. Services decide what an anonymous user may do. */
	public UserView user() {
		return user;
	}

	public String sessionToken() {
		return sessionToken;
	}

	public long pathLong(String name) {
		try {
			return Long.parseLong(pathParams.get(name));
		} catch (NumberFormatException e) {
			throw invalid(name, "a number");
		}
	}

	public <T> T body(Class<T> type) {
		if (body.length == 0) {
			throw new ValidationException("Request body is required");
		}
		T value = json.fromJson(new String(body, StandardCharsets.UTF_8), type);
		if (value == null) {
			throw new ValidationException("Request body is required");
		}
		return value;
	}

	public String queryString(String name) {
		return value(name);
	}

	public Long queryLong(String name) {
		String raw = value(name);
		if (raw == null) {
			return null;
		}
		try {
			return Long.valueOf(raw);
		} catch (NumberFormatException e) {
			throw invalid(name, "a number");
		}
	}

	public int queryInt(String name, int defaultValue) {
		String raw = value(name);
		if (raw == null) {
			return defaultValue;
		}
		try {
			return Integer.parseInt(raw);
		} catch (NumberFormatException e) {
			throw invalid(name, "a number");
		}
	}

	public BigDecimal queryDecimal(String name) {
		String raw = value(name);
		if (raw == null) {
			return null;
		}
		try {
			return new BigDecimal(raw);
		} catch (NumberFormatException e) {
			throw invalid(name, "a decimal number");
		}
	}

	/** Parses an ISO date (YYYY-MM-DD); a missing parameter means null. */
	public LocalDate queryDate(String name) {
		String raw = value(name);
		if (raw == null) {
			return null;
		}
		try {
			return LocalDate.parse(raw);
		} catch (DateTimeParseException e) {
			throw invalid(name, "a date in the format YYYY-MM-DD");
		}
	}

	/** A missing parameter means false. */
	public boolean queryBoolean(String name) {
		String raw = value(name);
		if (raw == null || "false".equalsIgnoreCase(raw)) {
			return false;
		}
		if ("true".equalsIgnoreCase(raw)) {
			return true;
		}
		throw invalid(name, "true or false");
	}

	/** Case-insensitive enum lookup; a missing parameter means null. */
	public <E extends Enum<E>> E queryEnum(String name, Class<E> type) {
		String raw = value(name);
		if (raw == null) {
			return null;
		}
		try {
			return Enum.valueOf(type, raw.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			throw new ValidationException("Parameter '" + name + "' has an unsupported value");
		}
	}

	/** Splits a raw query string into decoded name/value pairs; the first duplicate wins. */
	static Map<String, String> parseQuery(String rawQuery) {
		Map<String, String> result = new HashMap<>();
		if (rawQuery == null || rawQuery.isEmpty()) {
			return result;
		}
		try {
			for (String pair : rawQuery.split("&")) {
				if (pair.isEmpty()) {
					continue;
				}
				int separator = pair.indexOf('=');
				String key = decode(separator < 0 ? pair : pair.substring(0, separator));
				String value = separator < 0 ? "" : decode(pair.substring(separator + 1));
				result.putIfAbsent(key, value);
			}
		} catch (IllegalArgumentException e) {
			throw new ValidationException("Malformed query string");
		}
		return result;
	}

	private static String decode(String text) {
		return URLDecoder.decode(text, StandardCharsets.UTF_8);
	}

	private String value(String name) {
		String raw = query.get(name);
		return raw == null || raw.isBlank() ? null : raw.trim();
	}

	private static ValidationException invalid(String name, String expected) {
		return new ValidationException("Parameter '" + name + "' must be " + expected);
	}
}