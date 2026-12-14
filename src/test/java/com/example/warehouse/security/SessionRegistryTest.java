package com.example.warehouse.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.UserView;
import com.example.warehouse.model.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;

class SessionRegistryTest {

	private static final UserView USER = new UserView(1, "admin", "Admin", Role.ADMIN, true);

	/** Hand-written test clock that only moves when the test says so. */
	private static final class MutableClock extends Clock {

		private Instant now = Instant.parse("2026-12-13T10:00:00Z");

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return now;
		}

		void advance(Duration duration) {
			now = now.plus(duration);
		}
	}

	private MutableClock clock;
	private SessionRegistry registry;

	@BeforeEach
	void setUp() {
		clock = new MutableClock();
		registry = new SessionRegistry(Duration.ofHours(8), clock);
	}

	@Test
	void createdSessionIsFound() {
		String token = registry.create(USER);

		assertEquals(USER, registry.find(token).orElseThrow());
	}

	@Test
	void unknownTokenIsNotFound() {
		assertTrue(registry.find("nonsense").isEmpty());
	}

	@Test
	void nullTokenIsNotFound() {
		assertTrue(registry.find(null).isEmpty());
	}

	@Test
	void sessionExpiresAfterTtl() {
		String token = registry.create(USER);

		clock.advance(Duration.ofHours(8).plusSeconds(1));

		assertTrue(registry.find(token).isEmpty());
	}

	@Test
	void sessionIsStillValidJustBeforeExpiry() {
		String token = registry.create(USER);

		clock.advance(Duration.ofHours(7).plusMinutes(59));

		assertTrue(registry.find(token).isPresent());
	}

	@Test
	void removedSessionIsGone() {
		String token = registry.create(USER);

		registry.remove(token);

		assertTrue(registry.find(token).isEmpty());
	}

	@Test
	void tokensAreUniqueAndLongEnough() {
		Set<String> tokens = new HashSet<>();
		for (int i = 0; i < 100; i++) {
			tokens.add(registry.create(USER));
		}

		assertEquals(100, tokens.size());
		assertEquals(43, tokens.iterator().next().length());
	}

	@Test
	void cleanupRemovesOnlyExpiredSessions() {
		String old = registry.create(USER);
		clock.advance(Duration.ofHours(5));
		String recent = registry.create(USER);
		clock.advance(Duration.ofHours(4));

		assertEquals(1, registry.removeExpired());
		assertEquals(0, registry.removeExpired());
		assertTrue(registry.find(recent).isPresent());
		assertTrue(registry.find(old).isEmpty());
	}

	@Test
	void cleanupOnEmptyRegistryRemovesNothing() {
		assertEquals(0, registry.removeExpired());
	}
}