package com.example.warehouse.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.config.AppConfig;
import com.example.warehouse.dto.LoginRequest;
import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.model.Role;
import com.example.warehouse.model.User;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

/** If an object ends up in a log line by accident, its text must not reveal any secret. */
class SensitiveDataTest {

	@Test
	void loginRequestHidesPassword() {
		String text = new LoginRequest("admin", "Secret123").toString();

		assertFalse(text.contains("Secret123"));
		assertTrue(text.contains("admin"));
	}

	@Test
	void registerRequestHidesPassword() {
		String text = new RegisterRequest("anna", "Anna", "Secret123", Role.STOREKEEPER).toString();

		assertFalse(text.contains("Secret123"));
	}

	@Test
	void userHidesHashAndSalt() {
		String text = new User(1, "admin", "Admin", Role.ADMIN, "HASHVALUE", "SALTVALUE",
				true, LocalDateTime.now()).toString();

		assertFalse(text.contains("HASHVALUE"));
		assertFalse(text.contains("SALTVALUE"));
	}

	@Test
	void appConfigHidesAllPasswords() {
		AppConfig config = new AppConfig("jdbc:h2:file:./data/warehouse", "app", "DBSECRET",
				8080, 8, new AppConfig.SeedAccount("admin", "ADMINSECRET"),
				new AppConfig.SeedAccount("keeper", "KEEPERSECRET"));

		String text = config.toString() + config.seedAdmin() + config.seedStorekeeper();

		assertFalse(text.contains("DBSECRET"));
		assertFalse(text.contains("ADMINSECRET"));
		assertFalse(text.contains("KEEPERSECRET"));
		assertTrue(text.contains("jdbc:h2:file"));
	}
}