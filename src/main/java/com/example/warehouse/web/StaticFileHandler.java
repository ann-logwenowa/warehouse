package com.example.warehouse.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/** Serves the front end from the classpath folder /static. Only whitelisted file types. */
public final class StaticFileHandler implements HttpHandler {

	private static final String ROOT = "/static";
	private static final String CONTENT_SECURITY_POLICY = "default-src 'self'; "
			+ "img-src 'self' data:; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";
	private static final Map<String, String> CONTENT_TYPES = Map.of(
			".html", "text/html; charset=utf-8",
			".css", "text/css; charset=utf-8",
			".js", "text/javascript; charset=utf-8",
			".json", "application/json; charset=utf-8",
			".svg", "image/svg+xml",
			".png", "image/png",
			".ico", "image/x-icon");

	@Override
	public void handle(HttpExchange exchange) throws IOException {
		try (exchange) {
			String method = exchange.getRequestMethod();
			if (!"GET".equals(method) && !"HEAD".equals(method)) {
				respond(exchange, 405, "text/plain; charset=utf-8", "Method not allowed", false);
				return;
			}
			String path = exchange.getRequestURI().getPath();
			if ("/".equals(path)) {
				path = "/index.html";
			}
			String type = isSafe(path) ? contentType(path) : null;
			byte[] data = type == null ? null : read(path);
			if (data == null) {
				respond(exchange, 404, "text/plain; charset=utf-8", "Not found", false);
				return;
			}
			exchange.getResponseHeaders().set("Cache-Control", "no-cache");
			respond(exchange, 200, type, data, "HEAD".equals(method));
		}
	}

	/** Rejects anything that could escape the static folder. */
	private static boolean isSafe(String path) {
		return path.startsWith("/") && !path.contains("..")
				&& !path.contains("\\") && !path.contains("\0");
	}

	private static String contentType(String path) {
		int dot = path.lastIndexOf('.');
		if (dot < 0 || path.lastIndexOf('/') > dot) {
			return null;
		}
		return CONTENT_TYPES.get(path.substring(dot).toLowerCase(Locale.ROOT));
	}

	private byte[] read(String path) throws IOException {
		try (InputStream in = StaticFileHandler.class.getResourceAsStream(ROOT + path)) {
			return in == null ? null : in.readAllBytes();
		}
	}

	private void respond(HttpExchange exchange, int status, String type, String text,
	                     boolean headOnly) throws IOException {
		respond(exchange, status, type, text.getBytes(StandardCharsets.UTF_8), headOnly);
	}

	private void respond(HttpExchange exchange, int status, String type, byte[] body,
	                     boolean headOnly) throws IOException {
		exchange.getResponseHeaders().set("Content-Type", type);
		exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
		exchange.getResponseHeaders().set("Content-Security-Policy", CONTENT_SECURITY_POLICY);
		if (headOnly) {
			exchange.sendResponseHeaders(status, -1);
			return;
		}
		exchange.sendResponseHeaders(status, body.length);
		try (OutputStream out = exchange.getResponseBody()) {
			out.write(body);
		}
	}
}