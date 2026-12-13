package com.example.warehouse.dao;

import com.example.warehouse.model.User;

import java.util.Optional;

public interface UserDao {

	Optional<User> findByUsername(String username);

	/** Inserts a new user and returns it with the generated id. */
	User insert(User user);
}