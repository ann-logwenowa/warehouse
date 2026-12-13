package com.example.warehouse.config;

import com.example.warehouse.exception.ConfigurationException;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Properties;

/** Immutable application settings loaded from an external properties file. */
public record AppConfig(String dbUrl, String dbUser, String dbPassword,
                        int serverPort, int serverThreads,
                        SeedAccount seedAdmin, SeedAccount seedStorekeeper) {

	/** Credentials of a demo account created on first start. */
	public record SeedAccount(String username, String password) {

		@Override
		public String toString() {
			return "SeedAccount[username=" + username + "]";
		}
	}

	/** Overridden so passwords can never leak into logs by accident. */
	@Override
	public String toString() {
		return "AppConfig[dbUrl=" + dbUrl + ", serverPort=" + serverPort
				+ ", serverThreads=" + serverThreads + "]";
	}

	public static AppConfig load(Path path) {
		Properties properties = new Properties();
		try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			properties.load(reader);
		} catch (NoSuchFileException e) {
			throw new ConfigurationException("Config file not found: " + path
					+ ". Copy config.properties.example to config.properties.", e);
		} catch (IOException e) {
			throw new ConfigurationException("Cannot read config file: " + path, e);
		}
		return new AppConfig(
				required(properties, "db.url"),
				required(properties, "db.user"),
				required(properties, "db.password"),
				intValue(properties, "server.port", 1, 65535),
				intValue(properties, "server.threads", 1, 64),
				new SeedAccount(required(properties, "seed.admin.username"),
						required(properties, "seed.admin.password")),
				new SeedAccount(required(properties, "seed.keeper.username"),
						required(properties, "seed.keeper.password")));
	}

	private static String required(Properties properties, String key) {
		String value = properties.getProperty(key);
		if (value == null || value.isBlank()) {
			throw new ConfigurationException("Missing required setting: " + key);
		}
		return value.trim();
	}

	private static int intValue(Properties properties, String key, int min, int max) {
		String raw = required(properties, key);
		try {
			int value = Integer.parseInt(raw);
			if (value < min || value > max) {
				throw new ConfigurationException(
						"Setting " + key + " must be between " + min + " and " + max);
			}
			return value;
		} catch (NumberFormatException e) {
			throw new ConfigurationException("Setting " + key + " must be a number", e);
		}
	}
}