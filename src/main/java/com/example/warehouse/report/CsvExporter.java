package com.example.warehouse.report;

import com.example.warehouse.dto.ReportColumn;
import com.example.warehouse.dto.ReportTable;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Turns a report into the bytes of a CSV file that Excel opens correctly:
 * UTF-8 with a byte order mark, fields separated by semicolons, lines ended with CRLF.
 * Stateless: one instance can be shared by all threads.
 */
public final class CsvExporter {

	private static final char SEPARATOR = ';';
	private static final String LINE_END = "\r\n";
	/** U+FEFF written as UTF-8 gives the bytes EF BB BF, which tell Excel the file is UTF-8. */
	private static final String BYTE_ORDER_MARK = "\uFEFF";
	/** Excel treats a cell starting with one of these characters as a formula. */
	private static final String FORMULA_STARTS = "=+-@\t\r";

	public byte[] export(ReportTable table) {
		StringBuilder out = new StringBuilder(BYTE_ORDER_MARK);
		appendLine(out, table.columns().stream().<Object>map(ReportColumn::title).toList());
		for (List<Object> row : table.rows()) {
			appendLine(out, row);
		}
		appendLine(out, table.totals());
		return out.toString().getBytes(StandardCharsets.UTF_8);
	}

	private void appendLine(StringBuilder out, List<Object> cells) {
		for (int i = 0; i < cells.size(); i++) {
			if (i > 0) {
				out.append(SEPARATOR);
			}
			out.append(format(cells.get(i)));
		}
		out.append(LINE_END);
	}

	private String format(Object value) {
		return switch (value) {
			// A decimal comma: this is what Excel expects when the list separator is a semicolon.
			case BigDecimal amount -> amount.toPlainString().replace('.', ',');
			case Long number -> number.toString();
			case Integer number -> number.toString();
			case String text -> escapeText(text);
			default -> throw new IllegalArgumentException(
					"Unsupported report cell type: " + value.getClass().getName());
		};
	}

	private String escapeText(String text) {
		String safe = !text.isEmpty() && FORMULA_STARTS.indexOf(text.charAt(0)) >= 0
				? "'" + text : text;
		boolean needsQuotes = safe.indexOf(SEPARATOR) >= 0 || safe.indexOf('"') >= 0
				|| safe.indexOf('\n') >= 0 || safe.indexOf('\r') >= 0;
		return needsQuotes ? '"' + safe.replace("\"", "\"\"") + '"' : safe;
	}
}