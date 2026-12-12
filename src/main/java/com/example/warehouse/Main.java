package com.example.warehouse;

import com.example.warehouse.config.AppConfig;
import com.example.warehouse.dao.jdbc.ConnectionFactory;
import com.example.warehouse.dao.jdbc.DatabaseInitializer;
import com.example.warehouse.exception.WarehouseException;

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
			LOG.info("Application is ready");
		} catch (WarehouseException e) {
			LOG.log(Level.SEVERE, "Application failed to start: " + e.getMessage(), e);
		}
	}
}