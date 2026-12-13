package com.example.warehouse;

import com.example.warehouse.config.AppConfig;
import com.example.warehouse.dao.jdbc.ConnectionFactory;
import com.example.warehouse.dao.jdbc.DatabaseInitializer;
import com.example.warehouse.dao.jdbc.JdbcCategoryDao;
import com.example.warehouse.dao.jdbc.JdbcProductDao;
import com.example.warehouse.dao.jdbc.JdbcUserDao;
import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.exception.WarehouseException;
import com.example.warehouse.model.Role;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.security.PasswordHasher;
import com.example.warehouse.security.SessionRegistry;
import com.example.warehouse.service.ProductService;
import com.example.warehouse.service.UserService;
import com.example.warehouse.service.impl.ProductServiceImpl;
import com.example.warehouse.service.impl.UserServiceImpl;
import com.example.warehouse.web.AuthController;
import com.example.warehouse.web.JsonCodec;
import com.example.warehouse.web.ProductController;
import com.example.warehouse.web.Router;
import com.example.warehouse.web.WebServer;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Main {

	private static final Logger LOG = Logger.getLogger(Main.class.getName());
	private static final Duration SESSION_TTL = Duration.ofHours(8);

	public static void main(String[] args) {
		try {
			AppConfig config = AppConfig.load(Path.of("config.properties"));
			ConnectionFactory connectionFactory = new ConnectionFactory(config);
			new DatabaseInitializer(connectionFactory).initialize();

			AccessControl accessControl = new AccessControl();
			UserService userService = new UserServiceImpl(
					new JdbcUserDao(connectionFactory), new PasswordHasher(), accessControl);
			seedDemoUsers(userService, config);

			ProductService productService = new ProductServiceImpl(
					new JdbcProductDao(connectionFactory),
					new JdbcCategoryDao(connectionFactory), accessControl);

			SessionRegistry sessions = new SessionRegistry(SESSION_TTL, Clock.systemUTC());
			Router router = new Router(new JsonCodec(), sessions);
			new AuthController(userService, sessions).register(router);
			new ProductController(productService).register(router);

			WebServer server = new WebServer(config.serverPort(), config.serverThreads(), router);
			server.start();
			Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "shutdown-hook"));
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