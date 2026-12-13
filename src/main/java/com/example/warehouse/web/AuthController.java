package com.example.warehouse.web;

import com.example.warehouse.dto.LoginRequest;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.AccessDeniedException;
import com.example.warehouse.security.SessionRegistry;
import com.example.warehouse.service.UserService;

/** Login, logout and "who am I". No business rules here: the service decides. */
public final class AuthController {

	private final UserService userService;
	private final SessionRegistry sessions;

	public AuthController(UserService userService, SessionRegistry sessions) {
		this.userService = userService;
		this.sessions = sessions;
	}

	public void register(Router router) {
		router.add("POST", "/api/auth/login", this::login);
		router.add("POST", "/api/auth/logout", this::logout);
		router.add("GET", "/api/auth/me", this::me);
	}

	private ApiResponse login(RequestContext context) {
		LoginRequest request = context.body(LoginRequest.class);
		UserView user = userService.authenticate(request.username(), request.password());
		// A fresh token on every login: an old or planted token never becomes valid.
		sessions.remove(context.sessionToken());
		String token = sessions.create(user);
		return ApiResponse.ok(user)
				.withHeader("Set-Cookie", SessionCookie.issue(token, sessions.ttl()));
	}

	private ApiResponse logout(RequestContext context) {
		sessions.remove(context.sessionToken());
		return ApiResponse.noContent().withHeader("Set-Cookie", SessionCookie.clear());
	}

	private ApiResponse me(RequestContext context) {
		if (context.user() == null) {
			throw new AccessDeniedException("Login required");
		}
		return ApiResponse.ok(context.user());
	}
}