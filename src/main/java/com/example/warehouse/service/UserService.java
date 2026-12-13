package com.example.warehouse.service;

import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.dto.UserView;

public interface UserService {

	/** Only an ADMIN may create users. */
	UserView register(UserView actor, RegisterRequest request);

	/**
	 * Creates a user unless the username is already taken. Meant for application startup
	 * only (demo accounts); it is never exposed through the web layer.
	 *
	 * @return true if the user was created, false if it already existed
	 */
	boolean seedIfAbsent(RegisterRequest request);

	/** @throws com.example.warehouse.exception.AuthenticationException on any login failure */
	UserView authenticate(String username, String password);
}