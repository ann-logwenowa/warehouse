package com.example.warehouse.web;

import com.example.warehouse.exception.ConfigurationException;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/** Wraps the JDK HttpServer and its fixed thread pool. */
public final class WebServer {

	private static final Logger LOG = Logger.getLogger(WebServer.class.getName());

	private final HttpServer server;
	private final ExecutorService executor;
	private final int port;

	public WebServer(int port, int threads, Router apiRouter) {
		this.port = port;
		this.server = createServer(port);
		this.executor = Executors.newFixedThreadPool(threads);
		server.createContext("/api/", apiRouter);
		server.createContext("/", new StaticFileHandler());
		server.setExecutor(executor);
	}

	public void start() {
		server.start();
		LOG.info("HTTP server listening on http://localhost:" + port);
	}

	/** Stops accepting requests, lets running ones finish, then stops the thread pool. */
	public void stop() {
		server.stop(1);
		executor.shutdown();
		try {
			if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
				executor.shutdownNow();
			}
		} catch (InterruptedException e) {
			executor.shutdownNow();
			Thread.currentThread().interrupt();
		}
		LOG.info("HTTP server stopped");
	}

	/** Listens on the loopback interface only: the app is not reachable from other computers. */
	private static HttpServer createServer(int port) {
		try {
			return HttpServer.create(
					new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
		} catch (IOException e) {
			throw new ConfigurationException("Cannot start HTTP server on port " + port
					+ " (is it already in use?)", e);
		}
	}
}