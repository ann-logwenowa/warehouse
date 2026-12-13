package com.example.warehouse.service;

import com.example.warehouse.dao.UserDao;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.model.User;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Hand-written test double: keeps users in memory instead of a database. */
final class InMemoryUserDao implements UserDao {

	private final Map<Long, User> storage = new TreeMap<>();
	private long nextId = 1;

	@Override
	public Optional<User> findByUsername(String username) {
		return storage.values().stream()
				.filter(user -> user.username().equals(username))
				.findFirst();
	}

	@Override
	public User insert(User user) {
		if (findByUsername(user.username()).isPresent()) {
			throw new DuplicateEntityException("User '" + user.username() + "' already exists");
		}
		User saved = new User(nextId++, user.username(), user.fullName(), user.role(),
				user.passwordHash(), user.passwordSalt(), user.active(), user.createdAt());
		storage.put(saved.id(), saved);
		return saved;
	}
}