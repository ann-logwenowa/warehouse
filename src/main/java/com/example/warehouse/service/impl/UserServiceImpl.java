package com.example.warehouse.service.impl;

import static com.example.warehouse.service.impl.ValidationRules.requiredText;

import com.example.warehouse.dao.UserDao;
import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.AuthenticationException;
import com.example.warehouse.exception.DuplicateEntityException;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.model.Role;
import com.example.warehouse.model.User;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.security.PasswordHasher;
import com.example.warehouse.security.PasswordHasher.HashedPassword;
import com.example.warehouse.service.UserService;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public final class UserServiceImpl implements UserService {

	private static final Logger LOG = Logger.getLogger(UserServiceImpl.class.getName());
	private static final Pattern USERNAME_PATTERN = Pattern.compile("[a-z0-9._-]{3,30}");
	private static final int MIN_PASSWORD_LENGTH = 8;
	private static final int MAX_PASSWORD_LENGTH = 128;

	private final UserDao userDao;
	private final PasswordHasher passwordHasher;
	private final AccessControl accessControl;

	public UserServiceImpl(UserDao userDao, PasswordHasher passwordHasher,
	                       AccessControl accessControl) {
		this.userDao = userDao;
		this.passwordHasher = passwordHasher;
		this.accessControl = accessControl;
	}

	@Override
	public UserView register(UserView actor, RegisterRequest request) {
		accessControl.requireRole(actor, Role.ADMIN);
		return createUser(request);
	}

	@Override
	public boolean seedIfAbsent(RegisterRequest request) {
		try {
			createUser(request);
			return true;
		} catch (DuplicateEntityException e) {
			// The UNIQUE constraint decides, so there is no check-then-insert race.
			LOG.info("Seed user already exists, skipped");
			return false;
		}
	}

	@Override
	public UserView authenticate(String username, String password) {
		String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
		String candidate = password == null ? "" : password;

		User user = userDao.findByUsername(normalized).orElse(null);
		boolean valid = user != null && user.active()
				&& passwordHasher.verify(candidate, user.passwordHash(), user.passwordSalt());
		if (!valid) {
			LOG.warning("Failed login attempt for username '" + normalized + "'");
			throw new AuthenticationException();
		}
		LOG.info("User logged in: " + user);
		return toView(user);
	}

	private UserView createUser(RegisterRequest request) {
		if (request == null) {
			throw new ValidationException("Request body is required");
		}
		String username = requiredText(request.username(), "Username", 3, 30)
				.toLowerCase(Locale.ROOT);
		if (!USERNAME_PATTERN.matcher(username).matches()) {
			throw new ValidationException(
					"Username may contain only Latin letters, digits, dots, hyphens and underscores");
		}
		String fullName = requiredText(request.fullName(), "Full name", 2, 100);
		checkPasswordStrength(request.password());
		if (request.role() == null) {
			throw new ValidationException("Role is required");
		}

		HashedPassword hashed = passwordHasher.hash(request.password());
		User saved = userDao.insert(new User(0, username, fullName, request.role(),
				hashed.hash(), hashed.salt(), true, LocalDateTime.now()));
		LOG.info("User registered: " + saved);
		return toView(saved);
	}

	private void checkPasswordStrength(String password) {
		// The password is never trimmed: spaces may be part of it.
		if (password == null || password.isBlank()) {
			throw new ValidationException("Password is required");
		}
		if (password.length() < MIN_PASSWORD_LENGTH || password.length() > MAX_PASSWORD_LENGTH) {
			throw new ValidationException("Password must be between " + MIN_PASSWORD_LENGTH
					+ " and " + MAX_PASSWORD_LENGTH + " characters");
		}
		boolean hasLetter = password.chars().anyMatch(Character::isLetter);
		boolean hasDigit = password.chars().anyMatch(Character::isDigit);
		if (!hasLetter || !hasDigit) {
			throw new ValidationException("Password must contain at least one letter and one digit");
		}
	}

	private UserView toView(User user) {
		return new UserView(user.id(), user.username(), user.fullName(), user.role(), user.active());
	}
}