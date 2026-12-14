package com.example.warehouse;

import com.example.warehouse.config.AppConfig;
import com.example.warehouse.dao.CategoryDao;
import com.example.warehouse.dao.ProductDao;
import com.example.warehouse.dao.jdbc.ConnectionFactory;
import com.example.warehouse.dao.jdbc.DatabaseInitializer;
import com.example.warehouse.dao.jdbc.JdbcCategoryDao;
import com.example.warehouse.dao.jdbc.JdbcProductDao;
import com.example.warehouse.dao.jdbc.JdbcReportDao;
import com.example.warehouse.dao.jdbc.JdbcStockDocumentDao;
import com.example.warehouse.dao.jdbc.JdbcTransactionManager;
import com.example.warehouse.dao.jdbc.JdbcUserDao;
import com.example.warehouse.dto.RegisterRequest;
import com.example.warehouse.exception.WarehouseException;
import com.example.warehouse.logging.LoggingConfig;
import com.example.warehouse.model.Role;
import com.example.warehouse.report.CsvExporter;
import com.example.warehouse.security.AccessControl;
import com.example.warehouse.security.PasswordHasher;
import com.example.warehouse.security.SessionRegistry;
import com.example.warehouse.service.CategoryService;
import com.example.warehouse.service.DocumentService;
import com.example.warehouse.service.ProductService;
import com.example.warehouse.service.ReportService;
import com.example.warehouse.service.UserService;
import com.example.warehouse.service.impl.CategoryServiceImpl;
import com.example.warehouse.service.impl.DocumentServiceImpl;
import com.example.warehouse.service.impl.ProductServiceImpl;
import com.example.warehouse.service.impl.ReportServiceImpl;
import com.example.warehouse.service.impl.UserServiceImpl;
import com.example.warehouse.web.AuthController;
import com.example.warehouse.web.CategoryController;
import com.example.warehouse.web.DocumentController;
import com.example.warehouse.web.JsonCodec;
import com.example.warehouse.web.ProductController;
import com.example.warehouse.web.ReportController;
import com.example.warehouse.web.Router;
import com.example.warehouse.web.UserController;
import com.example.warehouse.web.WebServer;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Main {

	private static final Logger LOG = Logger.getLogger(Main.class.getName());
	private static final Duration SESSION_TTL = Duration.ofHours(8);
	private static final long SESSION_CLEANUP_MINUTES = 10;
	private static final Path LOG_DIRECTORY = Path.of("logs");

	public static void main(String[] args) {
		try {
			// Logging first, so that every later message (and every failure) reaches the file.
			LoggingConfig logging = LoggingConfig.configure(Logger.getLogger(""), LOG_DIRECTORY);
			Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
					LOG.log(Level.SEVERE, "Uncaught exception in thread " + thread.getName(), error));

			AppConfig config = AppConfig.load(Path.of("config.properties"));
			ConnectionFactory connectionFactory = new ConnectionFactory(config);
			new DatabaseInitializer(connectionFactory).initialize();

			// Manual dependency injection: every object is created here, once,
			// and handed to the objects that need it through their constructors.
			AccessControl accessControl = new AccessControl();
			CategoryDao categoryDao = new JdbcCategoryDao(connectionFactory);
			ProductDao productDao = new JdbcProductDao(connectionFactory);

			UserService userService = new UserServiceImpl(
					new JdbcUserDao(connectionFactory), new PasswordHasher(), accessControl);
			CategoryService categoryService = new CategoryServiceImpl(categoryDao, accessControl);
			ProductService productService =
					new ProductServiceImpl(productDao, categoryDao, accessControl);
			// Exactly one DocumentService instance: it owns the lock that serializes stock changes.
			DocumentService documentService = new DocumentServiceImpl(
					new JdbcStockDocumentDao(connectionFactory),
					new JdbcTransactionManager(connectionFactory), accessControl);
			Clock clock = Clock.systemDefaultZone();
			ReportService reportService = new ReportServiceImpl(
					new JdbcReportDao(connectionFactory), accessControl, clock);
			seedDemoUsers(userService, config);

			SessionRegistry sessions = new SessionRegistry(SESSION_TTL, Clock.systemUTC());
			Router router = new Router(new JsonCodec(), sessions);
			new AuthController(userService, sessions).register(router);
			new UserController(userService).register(router);
			new CategoryController(categoryService).register(router);
			new ProductController(productService).register(router);
			new DocumentController(documentService).register(router);
			new ReportController(reportService, new CsvExporter(), clock).register(router);

			WebServer server = new WebServer(config.serverPort(), config.serverThreads(), router);
			server.start();
			ScheduledExecutorService maintenance = startSessionCleanup(sessions);

			// One hook stops everything in order: background task, server, then the log files.
			Runtime.getRuntime().addShutdownHook(new Thread(() -> {
				maintenance.shutdownNow();
				server.stop();
				logging.close();
			}, "shutdown-hook"));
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

	/** Starts the periodic removal of expired sessions in its own background thread. */
	private static ScheduledExecutorService startSessionCleanup(SessionRegistry sessions) {
		ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
			Thread thread = new Thread(task, "session-cleaner");
			thread.setDaemon(true);
			return thread;
		});
		scheduler.scheduleWithFixedDelay(() -> removeExpiredSessions(sessions),
				SESSION_CLEANUP_MINUTES, SESSION_CLEANUP_MINUTES, TimeUnit.MINUTES);
		return scheduler;
	}

	private static void removeExpiredSessions(SessionRegistry sessions) {
		// An exception that escapes would silently cancel all later runs, so it is caught here.
		try {
			int removed = sessions.removeExpired();
			if (removed > 0) {
				LOG.info("Expired sessions removed: " + removed);
			}
		} catch (RuntimeException e) {
			LOG.log(Level.SEVERE, "Session cleanup failed", e);
		}
	}
}