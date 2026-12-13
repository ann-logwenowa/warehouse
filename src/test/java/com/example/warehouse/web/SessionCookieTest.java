package com.example.warehouse.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.time.Duration;

class SessionCookieTest {

	@Test
	void noHeaderMeansNoToken() {
		assertNull(SessionCookie.extractToken(null));
	}

	@Test
	void findsTokenAmongOtherCookies() {
		assertEquals("abc-123_x", SessionCookie.extractToken("a=1; SESSION=abc-123_x; b=2"));
	}

	@Test
	void ignoresCookiesWithSimilarNames() {
		assertNull(SessionCookie.extractToken("OLDSESSION=abc; other=1"));
	}

	@Test
	void issuedCookieIsHttpOnlyAndSameSiteStrict() {
		String cookie = SessionCookie.issue("token", Duration.ofHours(8));

		assertTrue(cookie.startsWith("SESSION=token;"));
		assertTrue(cookie.contains("Max-Age=28800"));
		assertTrue(cookie.contains("HttpOnly"));
		assertTrue(cookie.contains("SameSite=Strict"));
	}

	@Test
	void clearedCookieExpiresImmediately() {
		assertTrue(SessionCookie.clear().contains("Max-Age=0"));
	}
}