package com.example.warehouse.dto;

import com.example.warehouse.model.Role;

/** Input for creating a user account. */
public record RegisterRequest(String username, String fullName, String password, Role role) {

	/** Overridden so the plain password can never leak into logs by accident. */
	@Override
	public String toString() {
		return "RegisterRequest[username=" + username + ", role=" + role + "]";
	}
}