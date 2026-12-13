package com.example.warehouse.web;

import java.time.Duration;

/** Builds and parses the session cookie. Stateless helpers. */
final class SessionCookie {

	private static final String NAME = "SESSION";

	private SessionCookie() {
	}

	/** Finds the session token in a Cookie request header; null if absent. */
	static String extractToken(String cookieHeader) {
		if (cookieHeader == null) {
			return null;
		}
		for (String part : cookieHeader.split(";")) {
			String trimmed = part.trim();
			if (trimmed.startsWith(NAME + "=")) {
				return trimmed.substring(NAME.length() + 1);
			}
		}
		return null;
	}

	/** HttpOnly: scripts cannot read it. SameSite=Strict: it is not sent on cross-site requests. */
	static String issue(String token, Duration ttl) {
		return NAME + "=" + token + "; Path=/; Max-Age=" + ttl.toSeconds()
				+ "; HttpOnly; SameSite=Strict";
	}

	static String clear() {
		return NAME + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict";
	}
}