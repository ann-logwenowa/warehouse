package com.example.warehouse.web;

import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.service.UserService;

/** Creates user accounts. Only an administrator may do this; the service checks it. */
public final class UserController {

	private final UserService userService;

	public UserController(UserService userService) {
		this.userService = userService;
	}

	public void register(Router router) {
		router.add("POST", "/api/users", this::create);
	}

	private ApiResponse create(RequestContext context) {
		return ApiResponse.created(
				userService.register(context.user(), context.body(RegisterRequest.class)));
	}
}