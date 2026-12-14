package com.example.warehouse.web;

import java.util.LinkedHashMap;
import java.util.Map;

/** What an endpoint returns: status code, optional body and optional extra headers. */
public record ApiResponse(int status, Object body, Map<String, String> headers) {

	/** JSON shape of every error response. */
	public record ErrorBody(String error) {
	}

	/** A file the browser should save. The router sends these bytes as they are, not as JSON. */
	public record FileBody(String contentType, byte[] content) {
	}

	public static ApiResponse ok(Object body) {
		return new ApiResponse(200, body, Map.of());
	}

	public static ApiResponse created(Object body) {
		return new ApiResponse(201, body, Map.of());
	}

	public static ApiResponse noContent() {
		return new ApiResponse(204, null, Map.of());
	}

	public static ApiResponse error(int status, String message) {
		return new ApiResponse(status, new ErrorBody(message), Map.of());
	}

	/** The file name must be plain ASCII without quotes (the caller builds it from constants). */
	public static ApiResponse download(String fileName, String contentType, byte[] content) {
		return new ApiResponse(200, new FileBody(contentType, content), Map.of())
				.withHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
	}

	public ApiResponse withHeader(String name, String value) {
		Map<String, String> copy = new LinkedHashMap<>(headers);
		copy.put(name, value);
		return new ApiResponse(status, body, Map.copyOf(copy));
	}
}