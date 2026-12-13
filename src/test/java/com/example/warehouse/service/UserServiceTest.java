package com.example.warehouse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.AuthenticationException;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.Role;
import com.example.warehouse.model.User;
import com.example.warehouse.security.PasswordHasher;
import com.example.warehouse.security.PasswordHasher.HashedPassword;
import com.example.warehouse.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.example.warehouse.security.AccessControl;

import java.time.LocalDateTime;

class UserServiceTest {
	private static final UserView ADMIN = new UserView(1, "admin", "Admin", Role.ADMIN, true);

	private static final String PASSWORD = "Secret123";

	private final PasswordHasher hasher = new PasswordHasher();
	private InMemoryUserDao userDao;
	private UserService service;

	@BeforeEach
	void setUp() {
		userDao = new InMemoryUserDao();
		service = new UserServiceImpl(userDao, hasher, new AccessControl());
	}

	private RegisterRequest request(String username, String password) {
		return new RegisterRequest(username, "Anna Petrova", password, Role.STOREKEEPER);
	}

	@Test
	void registerNormalizesUsernameAndStoresOnlyHash() {
		UserView view = service.register(ADMIN, request("  Anna.P  ", PASSWORD));

		assertEquals("anna.p", view.username());
		User stored = userDao.findByUsername("anna.p").orElseThrow();
		assertNotEquals(PASSWORD, stored.passwordHash());
		assertTrue(hasher.verify(PASSWORD, stored.passwordHash(), stored.passwordSalt()));
	}

	@ParameterizedTest
	@ValueSource(strings = {"ab", "has space", "Имя", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
	void registerRejectsInvalidUsername(String username) {
		assertThrows(ValidationException.class,
				() -> service.register(ADMIN, request(username, PASSWORD)));
	}

	@ParameterizedTest
	@ValueSource(strings = {"short1", "onlyletters", "12345678", "        "})
	void registerRejectsWeakPassword(String password) {
		assertThrows(ValidationException.class,
				() -> service.register(ADMIN, request("anna.p", password)));
	}

	@Test
	void registerRejectsMissingRole() {
		RegisterRequest noRole = new RegisterRequest("anna.p", "Anna Petrova", PASSWORD, null);

		assertThrows(ValidationException.class, () -> service.register(ADMIN, noRole));
	}

	@Test
	void registerRejectsDuplicateUsername() {
		service.register(ADMIN, request("anna.p", PASSWORD));

		assertThrows(DuplicateEntityException.class,
				() -> service.register(ADMIN, request("ANNA.P", PASSWORD)));
	}

	@Test
	void authenticateReturnsViewForCorrectCredentials() {
		service.register(ADMIN, request("anna.p", PASSWORD));

		UserView view = service.authenticate("  Anna.P ", PASSWORD);

		assertEquals("anna.p", view.username());
		assertEquals(Role.STOREKEEPER, view.role());
	}

	@Test
	void authenticateRejectsWrongPassword() {
		service.register(ADMIN, request("anna.p", PASSWORD));

		assertThrows(AuthenticationException.class,
				() -> service.authenticate("anna.p", "Wrong12345"));
	}

	@Test
	void authenticateRejectsMissingPassword() {
		service.register(ADMIN, request("anna.p", PASSWORD));

		assertThrows(AuthenticationException.class, () -> service.authenticate("anna.p", null));
	}

	@Test
	void authenticateRejectsUnknownUser() {
		assertThrows(AuthenticationException.class,
				() -> service.authenticate("nobody", PASSWORD));
	}

	@Test
	void authenticateRejectsInactiveUser() {
		HashedPassword hashed = hasher.hash(PASSWORD);
		userDao.insert(new User(0, "blocked", "Blocked User", Role.STOREKEEPER,
				hashed.hash(), hashed.salt(), false, LocalDateTime.now()));

		assertThrows(AuthenticationException.class,
				() -> service.authenticate("blocked", PASSWORD));
	}
}