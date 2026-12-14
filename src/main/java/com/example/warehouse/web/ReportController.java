package com.example.warehouse.web;

import com.example.warehouse.dto.ReportTable;
import com.example.warehouse.report.CsvExporter;
import com.example.warehouse.service.ReportService;

import java.time.Clock;
import java.time.LocalDate;
import java.util.function.Function;

/** Report endpoints: each report is available as JSON and as a CSV download. */
public final class ReportController {

	private static final String CSV_TYPE = "text/csv; charset=utf-8";

	private final ReportService reportService;
	private final CsvExporter csvExporter;
	private final Clock clock;

	public ReportController(ReportService reportService, CsvExporter csvExporter, Clock clock) {
		this.reportService = reportService;
		this.csvExporter = csvExporter;
		this.clock = clock;
	}

	public void register(Router router) {
		report(router, "stock-by-category",
				context -> reportService.stockByCategory(context.user()));
		report(router, "top-products",
				context -> reportService.topProducts(context.user(),
						context.queryDate("from"), context.queryDate("to"),
						context.queryLong("minUnits")));
		report(router, "user-activity",
				context -> reportService.activityByUser(context.user(),
						context.queryDate("from"), context.queryDate("to")));
	}

	/** Registers GET /api/reports/{name} (JSON) and GET /api/reports/{name}/export (CSV). */
	private void report(Router router, String name, Function<RequestContext, ReportTable> source) {
		String path = "/api/reports/" + name;
		router.add("GET", path, context -> ApiResponse.ok(source.apply(context)));
		router.add("GET", path + "/export", context -> {
			byte[] csv = csvExporter.export(source.apply(context));
			return ApiResponse.download(name + "-" + LocalDate.now(clock) + ".csv", CSV_TYPE, csv);
		});
	}
}