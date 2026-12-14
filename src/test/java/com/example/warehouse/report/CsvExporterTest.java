package com.example.warehouse.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.warehouse.dto.ColumnType;
import com.example.warehouse.dto.ReportColumn;
import com.example.warehouse.dto.ReportTable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class CsvExporterTest {

	private static final String BOM = "\uFEFF";

	private final CsvExporter exporter = new CsvExporter();

	private ReportTable table(List<List<Object>> rows, List<Object> totals) {
		return new ReportTable("Title", "Subtitle",
				List.of(new ReportColumn("Name", ColumnType.TEXT),
						new ReportColumn("Qty", ColumnType.COUNT),
						new ReportColumn("Price", ColumnType.MONEY)),
				rows, totals);
	}

	private ReportTable oneNameTable(String name) {
		return table(List.of(List.of(name, 1L, new BigDecimal("1.00"))),
				List.of("Total", 1L, new BigDecimal("1.00")));
	}

	private String csv(ReportTable table) {
		return new String(exporter.export(table), StandardCharsets.UTF_8);
	}

	@Test
	void startsWithUtf8ByteOrderMark() {
		byte[] bytes = exporter.export(oneNameTable("Cola"));

		assertEquals((byte) 0xEF, bytes[0]);
		assertEquals((byte) 0xBB, bytes[1]);
		assertEquals((byte) 0xBF, bytes[2]);
	}

	@Test
	void writesHeaderRowsAndTotalsWithSemicolonsAndDecimalCommas() {
		String result = csv(table(
				List.of(List.of("Cola", 3L, new BigDecimal("1.50"))),
				List.of("Total", 3L, new BigDecimal("1.50"))));

		assertEquals(BOM + "Name;Qty;Price\r\nCola;3;1,50\r\nTotal;3;1,50\r\n", result);
	}

	@Test
	void emptyTotalCellsStayEmpty() {
		String result = csv(table(List.of(), List.of("Total", "", new BigDecimal("0.00"))));

		assertEquals(BOM + "Name;Qty;Price\r\nTotal;;0,00\r\n", result);
	}

	@Test
	void quotesFieldsContainingSeparatorsQuotesAndLineBreaks() {
		assertTrue(csv(oneNameTable("Tea; \"green\"")).contains("\"Tea; \"\"green\"\"\";1;1,00"));
		assertTrue(csv(oneNameTable("two\nlines")).contains("\"two\nlines\";1;1,00"));
	}

	@Test
	void neutralizesTextThatExcelWouldRunAsFormula() {
		assertTrue(csv(oneNameTable("=SUM(A1:A9)")).contains("\r\n'=SUM(A1:A9);1;"));
		assertTrue(csv(oneNameTable("+1")).contains("\r\n'+1;1;"));
		assertTrue(csv(oneNameTable("-1")).contains("\r\n'-1;1;"));
		assertTrue(csv(oneNameTable("@cmd")).contains("\r\n'@cmd;1;"));
	}

	@Test
	void negativeNumbersAreNotTreatedAsText() {
		String result = csv(table(
				List.of(List.of("Refund", -2L, new BigDecimal("-5.00"))),
				List.of("Total", -2L, new BigDecimal("-5.00"))));

		assertTrue(result.contains("Refund;-2;-5,00\r\n"));
	}

	@Test
	void keepsCyrillicText() {
		assertTrue(csv(oneNameTable("Печенье овсяное")).contains("Печенье овсяное;1;1,00"));
	}

	@Test
	void rejectsFloatingPointCells() {
		ReportTable table = table(List.of(List.of("Cola", 1L, 1.5)), List.of("Total", 1L, 1.5));

		assertThrows(IllegalArgumentException.class, () -> exporter.export(table));
	}

	@Test
	void savedFileIsUtf8WithBomAndReadsBack(@TempDir Path directory) throws IOException {
		Path file = directory.resolve("report.csv");

		Files.write(file, exporter.export(oneNameTable("Печенье")));

		byte[] raw = Files.readAllBytes(file);
		assertEquals((byte) 0xEF, raw[0]);
		String text = Files.readString(file, StandardCharsets.UTF_8);
		assertTrue(text.startsWith(BOM + "Name;Qty;Price\r\n"));
		assertTrue(text.contains("Печенье;1;1,00"));
	}
}