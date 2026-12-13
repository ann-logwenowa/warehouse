package com.example.warehouse.security;

import com.example.warehouse.exception.WarehouseException;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Hashes passwords with PBKDF2WithHmacSHA256 and a unique random salt per password. */
public final class PasswordHasher {

	private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
	private static final int ITERATIONS = 600_000;
	private static final int SALT_BYTES = 16;
	private static final int KEY_BITS = 256;

	private final SecureRandom random = new SecureRandom();

	/** Hash and salt, both Base64 text ready to be stored in the database. */
	public record HashedPassword(String hash, String salt) {
	}

	public HashedPassword hash(String password) {
		byte[] salt = new byte[SALT_BYTES];
		random.nextBytes(salt);
		byte[] hash = derive(password, salt);
		return new HashedPassword(
				Base64.getEncoder().encodeToString(hash),
				Base64.getEncoder().encodeToString(salt));
	}

	public boolean verify(String password, String expectedHash, String salt) {
		byte[] actual = derive(password, Base64.getDecoder().decode(salt));
		byte[] expected = Base64.getDecoder().decode(expectedHash);
		// Constant-time comparison: the time taken does not reveal how many bytes matched.
		return MessageDigest.isEqual(actual, expected);
	}

	private byte[] derive(String password, byte[] salt) {
		PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS);
		try {
			return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
		} catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
			throw new WarehouseException("Password hashing is not available", e);
		} finally {
			spec.clearPassword();
		}
	}
}