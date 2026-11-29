package com.finverse;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finverse.dto.file.ColumnMapping;
import com.finverse.dto.file.ParsedTransactionRow;
import com.finverse.entity.Category;
import com.finverse.entity.ImportBatch.FileType;
import com.finverse.entity.Transaction;
import com.finverse.entity.TransactionType;
import com.finverse.entity.User;
import com.finverse.exception.BadRequestException;
import com.finverse.service.AIOrchestrator;
import com.finverse.service.FileParserService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.client.RestClient;

import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Phase2ImportTests {

    private final FileParserService parser = new FileParserService();

    @Test
    void detectsSupportedAndUnsupportedFileTypes() {
        assertEquals(FileType.CSV, parser.detectFileType("statement.csv"));
        assertEquals(FileType.XLSX, parser.detectFileType("statement.xlsx"));
        assertEquals(FileType.IMAGE, parser.detectFileType("receipt.PNG"));
        assertEquals(FileType.PDF, parser.detectFileType("invoice.pdf"));
        assertThrows(BadRequestException.class, () -> parser.detectFileType("virus.exe"));
    }

    @Test
    void parsesCsvWithCustomColumnMapping(@TempDir Path tempDir) throws Exception {
        Path csv = tempDir.resolve("custom.csv");
        String content = "\uFEFFNote,Date,Amt,Type\n" +
                "Cà phê Highlands,15/11/2026,65.000,CHI\n" +
                "Lương tháng 11,2026-11-01,15000000,THU\n";
        Files.writeString(csv, content, StandardCharsets.UTF_8);

        ColumnMapping mapping = new ColumnMapping("Date", "Amt", "Note", "Type");
        List<ParsedTransactionRow> rows = parser.parseTabular(csv, FileType.CSV, mapping);

        assertEquals(2, rows.size());
        assertEquals(LocalDate.of(2026, 11, 15), rows.get(0).txDate());
        assertEquals(new BigDecimal("65000"), rows.get(0).amount());
        assertEquals(TransactionType.EXPENSE, rows.get(0).type());
        assertEquals("Cà phê Highlands", rows.get(0).note());

        assertEquals(LocalDate.of(2026, 11, 1), rows.get(1).txDate());
        assertEquals(new BigDecimal("15000000"), rows.get(1).amount());
        assertEquals(TransactionType.INCOME, rows.get(1).type());
    }

    @Test
    void parsesExcelXlsx(@TempDir Path tempDir) throws Exception {
        Path xlsx = tempDir.resolve("test.xlsx");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Transactions");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Ngày giao dịch");
            header.createCell(1).setCellValue("Số tiền");
            header.createCell(2).setCellValue("Nội dung");

            Row r1 = sheet.createRow(1);
            r1.createCell(0).setCellValue("2026-11-10");
            r1.createCell(1).setCellValue(120000);
            r1.createCell(2).setCellValue("Mua sắm WinMart");

            try (FileOutputStream fos = new FileOutputStream(xlsx.toFile())) {
                wb.write(fos);
            }
        }

        List<ParsedTransactionRow> rows = parser.parseTabular(xlsx, FileType.XLSX, null);
        assertEquals(1, rows.size());
        assertEquals(LocalDate.of(2026, 11, 10), rows.get(0).txDate());
        assertEquals(new BigDecimal("120000"), rows.get(0).amount());
        assertEquals("Mua sắm WinMart", rows.get(0).note());
    }

    @Test
    void parsesOcrTextWithReceiptTotal() {
        String ocr = "HIGHLANDS COFFEE\nNgay: 20/11/2026\nCa phe sua da 55.000\nTong cong: 55.000 VND";
        List<ParsedTransactionRow> rows = parser.parseOcrText(ocr);
        assertFalse(rows.isEmpty());
        assertEquals(new BigDecimal("55000"), rows.get(0).amount());
    }

    @Test
    void aiOrchestratorDegradesGracefullyWithoutApiKey() {
        AIOrchestrator orchestrator = new AIOrchestrator(
                RestClient.builder(),
                new ObjectMapper(),
                "placeholder",
                "https://generativelanguage.googleapis.com/v1beta",
                "gemini-1.5-flash"
        );

        User user = new User("test@finverse.vn", "hash", "Tester");
        Category food = new Category(user, "Ăn uống", TransactionType.EXPENSE, "🍜");
        food.setCategoryId(10L);
        Category salary = new Category(user, "Lương", TransactionType.INCOME, "💰");
        salary.setCategoryId(20L);

        Transaction d1 = Transaction.draft(user, null, LocalDate.now(), new BigDecimal("65000"), TransactionType.EXPENSE, "Cà phê Highlands");
        Transaction d2 = Transaction.draft(user, null, LocalDate.now(), new BigDecimal("15000000"), TransactionType.INCOME, "Lương tháng 11");

        orchestrator.categorizeDraftTransactions(List.of(d1, d2), List.of(food, salary));

        assertEquals(10L, d1.getCategory().getCategoryId());
        assertEquals(20L, d2.getCategory().getCategoryId());
        assertNotNull(d1.getAiConfidence());
        assertTrue(d1.getAiConfidence() < 0.75);
    }
}
