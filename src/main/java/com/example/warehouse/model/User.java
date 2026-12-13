package com.example.warehouse.model;

import java.time.LocalDateTime;

/** A user account (row of the users table). Never log or return this record to clients. */
public record User(long id,
                   String username,
                   String fullName,
                   Role role,
                   String passwordHash,
                   String passwordSalt,
                   boolean active,
                   LocalDateTime createdAt) {

	/** Overridden so the hash and salt can never leak into logs by accident. */
	@Override
	public String toString() {
		return "User[id=" + id + ", username=" + username + ", role=" + role + "]";
	}
}