package com.example.warehouse.web;

import com.example.warehouse.dto.UserView;
import com.example.warehouse.exception.ValidationException;
import com.example.warehouse.exception.WarehouseException;
import com.example.warehouse.security.SessionRegistry;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Dispatches /api requests to endpoints by method and path pattern, e.g. "/api/products/{id}".
 * Routes are added once at startup, before the server starts, and only read afterwards.
 */
public final class Router implements HttpHandler {

	private static final Logger LOG = Logger.getLogger(Router.class.getName());
	private static final int MAX_BODY_BYTES = 64 * 1024;

	/** One API operation. May throw any WarehouseException; the router turns it into a response. */
	@FunctionalInterface
	public interface Endpoint {
		ApiResponse handle(RequestContext context);
	}

	private record Route(String method, List<String> segments, Endpoint endpoint) {
	}

	private final List<Route> routes = new ArrayList<>();
	private final JsonCodec json;
	private final SessionRegistry sessions;

	public Router(JsonCodec json, SessionRegistry sessions) {
		this.json = json;
		this.sessions = sessions;
	}

	public void add(String method, String pattern, Endpoint endpoint) {
		routes.add(new Route(method, split(pattern), endpoint));
	}

	@Override
	public void handle(HttpExchange exchange) throws IOException {
		try (exchange) {
			long started = System.nanoTime();
			String method = exchange.getRequestMethod();
			String token = SessionCookie.extractToken(exchange.getRequestHeaders().getFirst("Cookie"));
			UserView user = sessions.find(token).orElse(null);

			ApiResponse response;
			try {
				response = dispatch(exchange, method, token, user);
			} catch (WarehouseException e) {
				response = ErrorMapper.toResponse(e, user != null);
			} catch (RuntimeException e) {
				LOG.log(Level.SEVERE, "Unexpected error", e);
				response = ApiResponse.error(500, "Internal server error");
			}
			// The raw (still encoded) path is logged, without the query string: it may hold
			// search texts. The log formatter also neutralizes line breaks in any message.
			long millis = (System.nanoTime() - started) / 1_000_000;
			LOG.info(method + " " + exchange.getRequestURI().getRawPath() + " -> "
					+ response.status() + " (" + millis + " ms, "
					+ (user == null ? "anonymous" : user.username()) + ")");
			send(exchange, response);
		}
	}

	private ApiResponse dispatch(HttpExchange exchange, String method, String token, UserView user)
			throws IOException {
		List<String> segments = split(exchange.getRequestURI().getPath());
		boolean pathKnown = false;
		for (Route route : routes) {
			Optional<Map<String, String>> params = match(route, segments);
			if (params.isEmpty()) {
				continue;
			}
			pathKnown = true;
			if (route.method().equals(method)) {
				RequestContext context = new RequestContext(params.get(),
						RequestContext.parseQuery(exchange.getRequestURI().getRawQuery()),
						readBody(exchange), json, token, user);
				return route.endpoint().handle(context);
			}
		}
		return pathKnown ? ApiResponse.error(405, "Method not allowed")
				: ApiResponse.error(404, "Not found");
	}

	private byte[] readBody(HttpExchange exchange) throws IOException {
		byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
		if (body.length > MAX_BODY_BYTES) {
			throw new ValidationException("Request body is too large");
		}
		return body;
	}

	private void send(HttpExchange exchange, ApiResponse response) throws IOException {
		Headers headers = exchange.getResponseHeaders();
		headers.set("Cache-Control", "no-store");
		headers.set("X-Content-Type-Options", "nosniff");
		response.headers().forEach(headers::add);
		if (response.body() == null) {
			exchange.sendResponseHeaders(response.status(), -1);
			return;
		}
		String contentType = "application/json; charset=utf-8";
		byte[] bytes;
		if (response.body() instanceof ApiResponse.FileBody file) {
			contentType = file.contentType();
			bytes = file.content();
		} else {
			bytes = json.toJson(response.body()).getBytes(StandardCharsets.UTF_8);
		}
		headers.set("Content-Type", contentType);
		exchange.sendResponseHeaders(response.status(), bytes.length);
		try (OutputStream out = exchange.getResponseBody()) {
			out.write(bytes);
		}
	}

	private static List<String> split(String path) {
		List<String> parts = new ArrayList<>();
		for (String part : path.split("/")) {
			if (!part.isEmpty()) {
				parts.add(part);
			}
		}
		return parts;
	}

	/** Returns the captured {name} values if the route matches the path, empty otherwise. */
	private static Optional<Map<String, String>> match(Route route, List<String> actual) {
		if (route.segments().size() != actual.size()) {
			return Optional.empty();
		}
		Map<String, String> params = new HashMap<>();
		for (int i = 0; i < actual.size(); i++) {
			String pattern = route.segments().get(i);
			String value = actual.get(i);
			if (pattern.startsWith("{") && pattern.endsWith("}")) {
				params.put(pattern.substring(1, pattern.length() - 1), value);
			} else if (!pattern.equals(value)) {
				return Optional.empty();
			}
		}
		return Optional.of(params);
	}
}