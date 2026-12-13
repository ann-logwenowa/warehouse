package com.example.warehouse.dto;

/** Input for logging in. */
public record LoginRequest(String username, String password) {

	/** Overridden so the plain password can never leak into logs by accident. */
	@Override
	public String toString() {
		return "LoginRequest[username=" + username + "]";
	}
}