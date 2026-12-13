package com.example.warehouse.service;

import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.dto.UserView;

public interface UserService {

	UserView register(RegisterRequest request);

	/** @throws com.example.warehouse.exception.AuthenticationException on any login failure */
	UserView authenticate(String username, String password);
}