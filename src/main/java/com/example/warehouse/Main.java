package com.example.warehouse;

import com.example.warehouse.config.AppConfig;
import com.example.warehouse.dao.jdbc.ConnectionFactory;
import com.example.warehouse.dao.jdbc.DatabaseInitializer;
import com.example.warehouse.dao.jdbc.JdbcUserDao;
import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.exception.WarehouseException;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.security.PasswordHasher;
import com.example.warehouse.service.UserService;
import com.example.warehouse.service.impl.UserServiceImpl;

import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Main {

	private static final Logger LOG = Logger.getLogger(Main.class.getName());

	public static void main(String[] args) {
		try {
			AppConfig config = AppConfig.load(Path.of("config.properties"));
			ConnectionFactory connectionFactory = new ConnectionFactory(config);
			new DatabaseInitializer(connectionFactory).initialize();

			AccessControl accessControl = new AccessControl();
			UserService userService = new UserServiceImpl(
					new JdbcUserDao(connectionFactory), new PasswordHasher(), accessControl);
			seedDemoUsers(userService, config);

			LOG.info("Application is ready");
		} catch (WarehouseException e) {
			LOG.log(Level.SEVERE, "Application failed to start: " + e.getMessage(), e);
		}
	}

	private static void seedDemoUsers(UserService userService, AppConfig config) {
		userService.seedIfAbsent(new RegisterRequest(config.seedAdmin().username(),
				"Demo Administrator", config.seedAdmin().password(), Role.ADMIN));
		userService.seedIfAbsent(new RegisterRequest(config.seedStorekeeper().username(),
				"Demo Storekeeper", config.seedStorekeeper().password(), Role.STOREKEEPER));
	}
}