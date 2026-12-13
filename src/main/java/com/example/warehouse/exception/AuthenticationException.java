package com.example.warehouse.exception;

/** Thrown when login fails. The message is deliberately the same for every cause. */
public class AuthenticationException extends WarehouseException {

	public AuthenticationException() {
		super("Invalid username or password");
	}
}