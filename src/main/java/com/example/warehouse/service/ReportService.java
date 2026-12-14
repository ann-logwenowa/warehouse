package com.example.warehouse.service;

import com.example.warehouse.dto.ReportTable;
import com.example.warehouse.dto.UserView;

import java.time.LocalDate;

public interface ReportService {

	ReportTable stockByCategory(UserView actor);

	/** Null dates mean "the last 30 days"; a null minUnits means 1. */
	ReportTable topProducts(UserView actor, LocalDate from, LocalDate to, Long minUnits);

	/** Administrators only. Null dates mean "the last 30 days". */
	ReportTable activityByUser(UserView actor, LocalDate from, LocalDate to);
}