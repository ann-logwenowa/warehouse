package com.example.warehouse.web;

import com.example.warehouse.exception.ValidationException;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSyntaxException;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** The only place that knows about Gson. Thread-safe: Gson instances are immutable. */
public final class JsonCodec {

	private final Gson gson = new GsonBuilder()
			.disableHtmlEscaping()
			.registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter().nullSafe())
			.create();

	public String toJson(Object value) {
		return gson.toJson(value);
	}

	/** @throws ValidationException if the text is not valid JSON for the requested type */
	public <T> T fromJson(String text, Class<T> type) {
		try {
			return gson.fromJson(text, type);
		} catch (JsonParseException e) {
			throw new ValidationException("Request body is not valid JSON");
		}
	}

	/** Gson cannot reflect into java.time on Java 17+, so dates are written as ISO-8601 text. */
	private static final class LocalDateTimeAdapter extends TypeAdapter<LocalDateTime> {

		@Override
		public void write(JsonWriter out, LocalDateTime value) throws IOException {
			out.value(DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(value));
		}

		@Override
		public LocalDateTime read(JsonReader in) throws IOException {
			try {
				return LocalDateTime.parse(in.nextString());
			} catch (DateTimeParseException e) {
				throw new JsonSyntaxException(e);
			}
		}
	}
}