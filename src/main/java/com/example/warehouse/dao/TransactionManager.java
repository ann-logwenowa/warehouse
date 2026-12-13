package com.example.warehouse.dao;

/** Runs a unit of work atomically: commit if it returns, rollback if it throws. */
public interface TransactionManager {

	<T> T execute(Work<T> work);

	@FunctionalInterface
	interface Work<T> {
		T run(StockTransaction tx);
	}
}