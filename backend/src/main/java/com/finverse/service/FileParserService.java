package com.finverse.service;

import com.finverse.dto.file.ColumnMapping;
import com.finverse.dto.file.ParsedTransactionRow;
import com.finverse.entity.ImportBatch.FileType;
import com.finverse.entity.TransactionType;
import com.finverse.exception.BadRequestException;
import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvException;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.apache.poi.ss.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses CSV, Excel (.xlsx), and Image/PDF receipts (via Tesseract OCR)
 * into normalized {@link ParsedTransactionRow} items.
 */
@Service
public class FileParserService {

    private static final Logger log = LoggerFactory.getLogger(FileParserService.class);

    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("d-M-yyyy"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd")
    );

    private static final Pattern DATE_IN_TEXT = Pattern.compile("(\\d{4}-\\d{2}-\\d{2}|\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4})");
    private static final Pattern AMOUNT_IN_TEXT = Pattern.compile("([+-]?\\s*\\d{1,3}(?:[.,]\\d{3})+(?:[.,]\\d{1,2})?|[+-]?\\s*\\d{4,}(?:[.,]\\d{1,2})?)\\s*(?:₫|đ|vnd|d)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern TOTAL_LINE = Pattern.compile(
            "(?:tổng\\s*cộng|tong\\s*cong|thành\\s*tiền|thanh\\s*tien|total|thanh\\s*toán|thanh\\s*toan|số\\s*tiền|so\\s*tien)[^\\d]*(\\d[\\d.,]*)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Set<String> DATE_HEADERS = Set.of("ngày giao dịch", "ngay giao dich", "ngày", "ngay", "date", "tx_date", "txdate", "transaction_date");
    private static final Set<String> AMOUNT_HEADERS = Set.of("số tiền", "so tien", "amount", "giá trị", "gia tri", "value", "total", "tiền", "tien");
    private static final Set<String> NOTE_HEADERS = Set.of("nội dung", "noi dung", "mô tả", "mo ta", "diễn giải", "dien giai", "note", "description", "memo", "content");
    private static final Set<String> TYPE_HEADERS = Set.of("loại", "loai", "type", "thu/chi", "loại giao dịch", "loai giao dich");

    @Value("${app.ocr.tessdata-path:}")
    private String tessdataPath;

    /**
     * Determine supported FileType from filename extension.
     */
    public FileType detectFileType(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            throw new BadRequestException("Tên tệp không hợp lệ hoặc thiếu phần mở rộng");
        }
        String ext = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return switch (ext) {
            case "csv" -> FileType.CSV;
            case "xlsx", "xls" -> FileType.XLSX;
            case "jpg", "jpeg", "png", "bmp", "tiff", "tif", "webp" -> FileType.IMAGE;
            case "pdf" -> FileType.PDF;
            default -> throw new BadRequestException(
                    "Định dạng tệp '." + ext + "' không được hỗ trợ. Chỉ chấp nhận CSV, XLSX, JPG/PNG hoặc PDF.");
        };
    }

    /**
     * Save uploaded file to local storage under {uploadDir}/{userId}/{timestamp}_{filename}.
     */
    public Path storeFile(MultipartFile file, String uploadDir, Long userId) throws IOException {
        Path userDir = Paths.get(uploadDir, String.valueOf(userId)).toAbsolutePath().normalize();
        Files.createDirectories(userDir);
        String safeName = Optional.ofNullable(file.getOriginalFilename())
                .orElse("upload")
                .replaceAll("[^a-zA-Z0-9._-]", "_");
        Path target = userDir.resolve(System.currentTimeMillis() + "_" + safeName);
        file.transferTo(target);
        return target;
    }

    /**
     * Read raw rows from CSV or Excel as plain pipe-delimited text for AI normalization
     * when the file does not follow standard tabular column layouts.
     */
    public String extractRawTabularText(Path filePath, FileType fileType, int maxRows) {
        List<String[]> rawRows = switch (fileType) {
            case CSV -> readCsvRows(filePath);
            case XLSX -> readExcelRows(filePath);
            default -> List.of();
        };
        if (rawRows.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(rawRows.size(), maxRows);
        for (int i = 0; i < limit; i++) {
            String[] row = rawRows.get(i);
            String joined = Arrays.stream(row)
                    .map(c -> c == null ? "" : c.trim())
                    .collect(java.util.stream.Collectors.joining(" | "));
            if (!joined.replace("|", "").isBlank()) {
                sb.append("Row ").append(i + 1).append(": ").append(joined).append("\n");
            }
        }
        return sb.toString();
    }

    /**
     * Parse CSV or Excel file into transaction rows using optional column mapping.
     */
    public List<ParsedTransactionRow> parseTabular(Path filePath, FileType fileType, ColumnMapping mapping) {
        List<String[]> rawRows = switch (fileType) {
            case CSV -> readCsvRows(filePath);
            case XLSX -> readExcelRows(filePath);
            default -> throw new BadRequestException("Tệp không phải dạng bảng CSV/Excel");
        };

        if (rawRows.isEmpty()) {
            throw new BadRequestException("Tệp trống, không có dữ liệu giao dịch");
        }

        String[] headers = rawRows.get(0);
        int dateIdx = resolveColumnIndex(headers, mapping != null ? mapping.dateColumn() : null, DATE_HEADERS, 0);
        int amountIdx = resolveColumnIndex(headers, mapping != null ? mapping.amountColumn() : null, AMOUNT_HEADERS, 1);
        int noteIdx = resolveColumnIndex(headers, mapping != null ? mapping.noteColumn() : null, NOTE_HEADERS, 2);
        int typeIdx = resolveOptionalColumnIndex(headers, mapping != null ? mapping.typeColumn() : null, TYPE_HEADERS, 3);

        boolean firstRowIsHeader = looksLikeHeader(headers);
        int startRow = firstRowIsHeader ? 1 : 0;

        List<ParsedTransactionRow> result = new ArrayList<>();
        for (int i = startRow; i < rawRows.size(); i++) {
            String[] row = rawRows.get(i);
            if (isRowBlank(row)) continue;

            String dateStr = getCell(row, dateIdx);
            String amountStr = getCell(row, amountIdx);
            String noteStr = getCell(row, noteIdx);
            String typeStr = typeIdx >= 0 ? getCell(row, typeIdx) : null;

            if (dateStr.isEmpty() && amountStr.isEmpty()) continue;

            LocalDate txDate = parseDate(dateStr, i + 1);
            AmountWithSign parsedAmount = parseAmount(amountStr, i + 1);
            TransactionType txType = resolveTransactionType(typeStr, parsedAmount.negative());
            String note = noteStr.isEmpty() ? "Giao dịch nhập từ tệp" : truncate(noteStr, 500);

            result.add(new ParsedTransactionRow(txDate, parsedAmount.amount(), txType, note));
        }

        if (result.isEmpty()) {
            throw new BadRequestException("Không trích xuất được giao dịch hợp lệ nào từ tệp");
        }
        return result;
    }

    /**
     * Extract raw text from Image or PDF using Tesseract OCR.
     */
    public String extractOcrText(Path filePath) {
        try {
            ITesseract tesseract = new Tesseract();
            String resolvedDatapath = resolveTessdataPath();
            if (resolvedDatapath != null) {
                tesseract.setDatapath(resolvedDatapath);
                tesseract.setLanguage(Files.exists(Paths.get(resolvedDatapath, "vie.traineddata")) ? "vie+eng" : "eng");
            } else {
                tesseract.setLanguage("eng");
            }

            String text = tesseract.doOCR(filePath.toFile());
            if (text == null || text.trim().length() < 5) {
                throw new BadRequestException(
                        "Ảnh hoặc PDF quá mờ, không thể trích xuất văn bản. Vui lòng thử ảnh rõ nét hơn.");
            }
            return text.trim();
        } catch (BadRequestException ex) {
            throw ex;
        } catch (TesseractException | UnsatisfiedLinkError | NoClassDefFoundError ex) {
            log.warn("Tesseract OCR failed for {}: {}", filePath.getFileName(), ex.getMessage());
            throw new BadRequestException(
                    "Không thể nhận diện văn bản OCR từ tệp này (" + ex.getMessage() + "). Vui lòng kiểm tra cấu hình Tesseract hoặc dùng CSV/Excel.");
        }
    }

    /**
     * Parse raw OCR text into transaction rows using line-by-line and receipt-total heuristics.
     */
    public List<ParsedTransactionRow> parseOcrText(String ocrText) {
        List<ParsedTransactionRow> rows = new ArrayList<>();
        String[] lines = ocrText.split("\\r?\\n");
        LocalDate fallbackDate = LocalDate.now();

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;

            Matcher dateMatcher = DATE_IN_TEXT.matcher(line);
            if (dateMatcher.find()) {
                LocalDate parsedDate = tryParseDate(dateMatcher.group(1));
                if (parsedDate != null) {
                    fallbackDate = parsedDate;
                    String remainder = (line.substring(0, dateMatcher.start()) + " " + line.substring(dateMatcher.end())).trim();
                    Matcher amountMatcher = AMOUNT_IN_TEXT.matcher(remainder);
                    if (amountMatcher.find()) {
                        BigDecimal amt = tryParseAmount(amountMatcher.group(1));
                        if (amt != null && amt.compareTo(BigDecimal.ZERO) > 0) {
                            boolean isNegative = amountMatcher.group(1).trim().startsWith("-");
                            String note = remainder.replace(amountMatcher.group(0), "").trim();
                            if (note.isEmpty()) note = "Giao dịch từ hóa đơn OCR";
                            rows.add(new ParsedTransactionRow(
                                    parsedDate,
                                    amt,
                                    isNegative ? TransactionType.EXPENSE : TransactionType.EXPENSE,
                                    truncate(note, 500)
                            ));
                        }
                    }
                }
            }
        }

        // Fallback: single receipt with a total amount line
        if (rows.isEmpty()) {
            Matcher totalMatcher = TOTAL_LINE.matcher(ocrText);
            if (totalMatcher.find()) {
                BigDecimal totalAmt = tryParseAmount(totalMatcher.group(1));
                if (totalAmt != null && totalAmt.compareTo(BigDecimal.ZERO) > 0) {
                    String firstNonEmpty = Arrays.stream(lines)
                            .map(String::trim)
                            .filter(s -> s.length() >= 3)
                            .findFirst()
                            .orElse("Hóa đơn OCR");
                    rows.add(new ParsedTransactionRow(
                            fallbackDate,
                            totalAmt,
                            TransactionType.EXPENSE,
                            truncate(firstNonEmpty, 500)
                    ));
                }
            }
        }

        return rows;
    }

    /**
     * Generate UTF-8 (with BOM) sample CSV template for user download.
     */
    public byte[] generateCsvTemplate() {
        String csv = "\uFEFF" +
                "Ngày giao dịch,Số tiền,Nội dung,Loại\n" +
                "2026-11-01,15000000,Lương tháng 11,INCOME\n" +
                "2026-11-02,65000,Cà phê Highlands,EXPENSE\n" +
                "2026-11-03,320000,Mua sắm siêu thị WinMart,EXPENSE\n";
        return csv.getBytes(StandardCharsets.UTF_8);
    }

    // ── CSV & Excel Readers ───────────────────────────────────────────

    private List<String[]> readCsvRows(Path filePath) {
        try (Reader reader = new InputStreamReader(new FileInputStream(filePath.toFile()), StandardCharsets.UTF_8);
             CSVReader csvReader = new CSVReader(reader)) {
            List<String[]> all = csvReader.readAll();
            if (!all.isEmpty() && all.get(0).length > 0 && all.get(0)[0] != null) {
                all.get(0)[0] = all.get(0)[0].replace("\uFEFF", "");
            }
            return all;
        } catch (IOException | CsvException e) {
            throw new BadRequestException("Không thể đọc tệp CSV: " + e.getMessage());
        }
    }

    private List<String[]> readExcelRows(Path filePath) {
        List<String[]> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (InputStream is = Files.newInputStream(filePath);
             Workbook workbook = WorkbookFactory.create(is)) {
            if (workbook.getNumberOfSheets() == 0) {
                return rows;
            }
            Sheet sheet = workbook.getSheetAt(0);
            int maxCols = 0;
            for (Row row : sheet) {
                if (row.getLastCellNum() > maxCols) {
                    maxCols = row.getLastCellNum();
                }
            }
            for (Row row : sheet) {
                String[] cells = new String[maxCols];
                for (int c = 0; c < maxCols; c++) {
                    Cell cell = row.getCell(c);
                    if (cell == null) {
                        cells[c] = "";
                    } else if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                        cells[c] = cell.getLocalDateTimeCellValue().toLocalDate().toString();
                    } else {
                        cells[c] = formatter.formatCellValue(cell).trim();
                    }
                }
                rows.add(cells);
            }
        } catch (Exception e) {
            throw new BadRequestException("Không thể đọc tệp Excel: " + e.getMessage());
        }
        return rows;
    }

    // ── Column Mapping & Parsing Helpers ──────────────────────────────

    private int resolveColumnIndex(String[] headers, String explicitCol, Set<String> aliases, int defaultIdx) {
        int idx = resolveOptionalColumnIndex(headers, explicitCol, aliases, defaultIdx);
        if (idx < 0 || idx >= headers.length) {
            throw new BadRequestException("Không tìm thấy cột bắt buộc trong tệp (cần tối thiểu 3 cột: Ngày giao dịch, Số tiền, Nội dung)");
        }
        return idx;
    }

    private int resolveOptionalColumnIndex(String[] headers, String explicitCol, Set<String> aliases, int defaultIdx) {
        if (explicitCol != null && !explicitCol.trim().isEmpty()) {
            String target = explicitCol.trim();
            // Support 0-based numeric index
            if (target.matches("\\d+")) {
                int parsed = Integer.parseInt(target);
                return parsed < headers.length ? parsed : -1;
            }
            for (int i = 0; i < headers.length; i++) {
                if (headers[i] != null && headers[i].trim().equalsIgnoreCase(target)) {
                    return i;
                }
            }
            throw new BadRequestException("Không tìm thấy cột '" + target + "' trong tệp tải lên");
        }

        for (int i = 0; i < headers.length; i++) {
            String h = headers[i] == null ? "" : headers[i].trim().toLowerCase(Locale.ROOT);
            if (aliases.contains(h)) {
                return i;
            }
        }
        return defaultIdx < headers.length ? defaultIdx : -1;
    }

    private boolean looksLikeHeader(String[] row) {
        for (String cell : row) {
            if (cell == null) continue;
            String normalized = cell.trim().toLowerCase(Locale.ROOT);
            if (DATE_HEADERS.contains(normalized) || AMOUNT_HEADERS.contains(normalized) || NOTE_HEADERS.contains(normalized)) {
                return true;
            }
        }
        // Also if first cell cannot be parsed as a date, treat row 0 as header
        return row.length > 0 && tryParseDate(row[0]) == null;
    }

    private LocalDate parseDate(String raw, int rowNum) {
        LocalDate parsed = tryParseDate(raw);
        if (parsed == null) {
            throw new BadRequestException("Dòng " + rowNum + ": Ngày giao dịch không hợp lệ ('" + raw + "')");
        }
        return parsed;
    }

    private LocalDate tryParseDate(String raw) {
        if (raw == null) return null;
        String cleaned = raw.trim();
        if (cleaned.isEmpty()) return null;
        for (DateTimeFormatter fmt : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(cleaned, fmt);
            } catch (DateTimeParseException ignored) {
            }
        }
        return null;
    }

    private record AmountWithSign(BigDecimal amount, boolean negative) {}

    private AmountWithSign parseAmount(String raw, int rowNum) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new BadRequestException("Dòng " + rowNum + ": Số tiền không được để trống");
        }
        String trimmed = raw.trim();
        boolean negative = trimmed.startsWith("-");
        BigDecimal value = tryParseAmount(trimmed);
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Dòng " + rowNum + ": Số tiền không hợp lệ ('" + raw + "')");
        }
        return new AmountWithSign(value, negative);
    }

    private BigDecimal tryParseAmount(String raw) {
        if (raw == null) return null;
        String s = raw.replaceAll("[₫đĐa-zA-Z\\s+]", "");
        if (s.startsWith("-")) s = s.substring(1);
        if (s.isEmpty()) return null;

        // Normalize thousand vs decimal separators:
        // e.g. "150.000" -> "150000", "150,000" -> "150000", "150,000.50" -> "150000.50"
        if (s.contains(",") && s.contains(".")) {
            if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
                s = s.replace(".", "").replace(",", ".");
            } else {
                s = s.replace(",", "");
            }
        } else if (s.contains(",")) {
            int after = s.length() - s.lastIndexOf(',') - 1;
            s = after == 3 ? s.replace(",", "") : s.replace(",", ".");
        } else if (s.contains(".")) {
            int after = s.length() - s.lastIndexOf('.') - 1;
            if (after == 3 && s.chars().filter(ch -> ch == '.').count() >= 1) {
                s = s.replace(".", "");
            }
        }

        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private TransactionType resolveTransactionType(String rawType, boolean negativeAmount) {
        if (rawType != null && !rawType.trim().isEmpty()) {
            String t = rawType.trim().toUpperCase(Locale.ROOT);
            if (t.equals("INCOME") || t.equals("THU") || t.equals("+") || t.equals("CREDIT") || t.contains("THU")) {
                return TransactionType.INCOME;
            }
            if (t.equals("EXPENSE") || t.equals("CHI") || t.equals("-") || t.equals("DEBIT") || t.contains("CHI")) {
                return TransactionType.EXPENSE;
            }
        }
        return negativeAmount ? TransactionType.EXPENSE : TransactionType.EXPENSE;
    }

    private String resolveTessdataPath() {
        if (tessdataPath != null && !tessdataPath.isBlank() && Files.isDirectory(Paths.get(tessdataPath))) {
            return tessdataPath;
        }
        String env = System.getenv("TESSDATA_PREFIX");
        if (env != null && !env.isBlank() && Files.isDirectory(Paths.get(env))) {
            return env;
        }
        for (String candidate : List.of("/usr/share/tesseract-ocr/5/tessdata", "/usr/share/tesseract-ocr/4.00/tessdata", "./tessdata")) {
            if (Files.isDirectory(Paths.get(candidate))) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isRowBlank(String[] row) {
        for (String cell : row) {
            if (cell != null && !cell.trim().isEmpty()) return false;
        }
        return true;
    }

    private static String getCell(String[] row, int idx) {
        if (idx < 0 || idx >= row.length || row[idx] == null) return "";
        return row[idx].trim();
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
