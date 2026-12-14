package com.example.warehouse.security;

import com.example.warehouse.dto.UserView;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side sessions: random token -> logged-in user. A normal object created in Main
 * and passed through constructors, not a static. Safe to use from many request threads.
 */
public final class SessionRegistry {

	private record Session(UserView user, Instant expiresAt) {
	}

	private static final int TOKEN_BYTES = 32;

	private final Map<String, Session> sessions = new ConcurrentHashMap<>();
	private final SecureRandom random = new SecureRandom();
	private final Duration ttl;
	private final Clock clock;

	public SessionRegistry(Duration ttl, Clock clock) {
		this.ttl = ttl;
		this.clock = clock;
	}

	/** Starts a new session and returns its unguessable token. */
	public String create(UserView user) {
		byte[] bytes = new byte[TOKEN_BYTES];
		random.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		sessions.put(token, new Session(user, clock.instant().plus(ttl)));
		return token;
	}

	public Optional<UserView> find(String token) {
		if (token == null) {
			return Optional.empty();
		}
		Session session = sessions.get(token);
		if (session == null) {
			return Optional.empty();
		}
		if (!clock.instant().isBefore(session.expiresAt())) {
			sessions.remove(token, session);
			return Optional.empty();
		}
		return Optional.of(session.user());
	}

	public void remove(String token) {
		if (token != null) {
			sessions.remove(token);
		}
	}

	/** Deletes every expired session and returns how many were deleted. */
	public int removeExpired() {
		Instant now = clock.instant();
		int removed = 0;
		for (Map.Entry<String, Session> entry : sessions.entrySet()) {
			if (!now.isBefore(entry.getValue().expiresAt())
					&& sessions.remove(entry.getKey(), entry.getValue())) {
				removed++;
			}
		}
		return removed;
	}

	public Duration ttl() {
		return ttl;
	}
}