package com.example.warehouse.model;

/** Kind of stock operation. Names must match the CHECK constraint in schema.sql. */
public enum DocumentType {
	RECEIPT,
	SALE,
	WRITE_OFF
}