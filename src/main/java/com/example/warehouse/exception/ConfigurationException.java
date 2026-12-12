package com.example.warehouse.exception;

/** Thrown when the configuration file is missing or contains invalid values. */
public class ConfigurationException extends WarehouseException {

	public ConfigurationException(String message) {
		super(message);
	}

	public ConfigurationException(String message, Throwable cause) {
		super(message, cause);
	}
}