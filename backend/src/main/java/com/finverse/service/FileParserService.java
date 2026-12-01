package com.finverse.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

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
            "(?:t[oôồổỗộ]ng\\s*c[oôồổỗộ]ng|tong\\s*cong|thành\\s*tiền|thanh\\s*tien|total|thanh\\s*toán|thanh\\s*toan|số\\s*tiền|so\\s*tien)[^\\d\\r\\n]*(\\d{1,3}(?:[.,]\\d{3})+|\\d{3,}(?:[.,]\\d{1,2})?)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Set<String> DATE_HEADERS = Set.of("ngày giao dịch", "ngay giao dich", "ngày", "ngay", "date", "tx_date", "txdate", "transaction_date");
    private static final Set<String> AMOUNT_HEADERS = Set.of("số tiền", "so tien", "amount", "giá trị", "gia tri", "value", "total", "tiền", "tien");
    private static final Set<String> NOTE_HEADERS = Set.of("nội dung", "noi dung", "mô tả", "mo ta", "diễn giải", "dien giai", "note", "description", "memo", "content");
    private static final Set<String> TYPE_HEADERS = Set.of("loại", "loai", "type", "thu/chi", "loại giao dịch", "loai giao dich");

    private static final int CLOUD_OCR_MAX_BYTES = 950_000;

    @Value("${app.ocr.tessdata-path:}")
    private String tessdataPath;

    @Value("${app.ocr.cloud-fallback.enabled:true}")
    private boolean cloudOcrEnabled = true;

    @Value("${app.ocr.cloud-fallback.url:https://api.ocr.space/parse/image}")
    private String cloudOcrUrl = "https://api.ocr.space/parse/image";

    @Value("${app.ocr.cloud-fallback.api-key:helloworld}")
    private String cloudOcrApiKey = "helloworld";

    private final RestClient restClient = RestClient.create();
    private final ObjectMapper objectMapper = new ObjectMapper();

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
     * Extract raw text from Image or PDF using local Tesseract OCR first,
     * automatically falling back to keyless Cloud OCR (OCR.space) when local Tesseract is unavailable.
     */
    public String extractOcrText(Path filePath) {
        try {
            return extractViaLocalTesseract(filePath);
        } catch (TesseractException | Error ex) {
            log.warn("Local Tesseract OCR unavailable for {} ({}). Trying Cloud OCR fallback...",
                    filePath.getFileName(), ex.getMessage());
            if (!cloudOcrEnabled) {
                throw new BadRequestException(
                        "Không thể nhận diện văn bản OCR từ tệp này (" + ex.getMessage() + "). Vui lòng kiểm tra cấu hình Tesseract hoặc dùng CSV/Excel.");
            }
            return extractViaCloudOcr(filePath);
        }
    }

    private String extractViaLocalTesseract(Path filePath) throws TesseractException {
        String resolvedDatapath = resolveTessdataPath();
        if (resolvedDatapath == null) {
            throw new TesseractException("Không tìm thấy thư mục tessdata cho Tesseract local");
        }
        ITesseract tesseract = new Tesseract();
        tesseract.setDatapath(resolvedDatapath);
        tesseract.setLanguage(Files.exists(Paths.get(resolvedDatapath, "vie.traineddata")) ? "vie+eng" : "eng");

        String text = tesseract.doOCR(filePath.toFile());
        if (text == null || text.trim().length() < 5) {
            throw new BadRequestException(
                    "Ảnh hoặc PDF quá mờ, không thể trích xuất văn bản. Vui lòng thử ảnh rõ nét hơn.");
        }
        return text.trim();
    }

    private String extractViaCloudOcr(Path filePath) {
        try {
            String originalName = filePath.getFileName().toString();
            boolean isPdf = originalName.toLowerCase(Locale.ROOT).endsWith(".pdf");
            byte[] payloadBytes;
            String uploadFilename;

            if (isPdf) {
                payloadBytes = Files.readAllBytes(filePath);
                if (payloadBytes.length > 1_000_000) {
                    throw new BadRequestException(
                            "PDF vượt quá 1MB cho chế độ Cloud OCR miễn phí. Vui lòng chuyển sang ảnh JPG/PNG hoặc nén PDF.");
                }
                uploadFilename = originalName;
            } else {
                payloadBytes = prepareImageForCloudOcr(filePath, CLOUD_OCR_MAX_BYTES);
                uploadFilename = originalName.replaceAll("\\.[^.]+$", "") + ".jpg";
            }

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("apikey", cloudOcrApiKey);
            body.add("language", "vnm");
            body.add("OCREngine", "2");
            body.add("scale", "true");
            body.add("file", new ByteArrayResource(payloadBytes) {
                @Override
                public String getFilename() {
                    return uploadFilename;
                }
            });

            String rawJson = restClient.post()
                    .uri(cloudOcrUrl)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(rawJson);
            if (root.path("IsErroredOnProcessing").asBoolean(false)) {
                String errMsg = root.path("ErrorMessage").toString();
                throw new BadRequestException("Cloud OCR không thể đọc hóa đơn: " + errMsg);
            }
            JsonNode results = root.path("ParsedResults");
            if (!results.isArray() || results.isEmpty()) {
                throw new BadRequestException("Không trích xuất được văn bản từ ảnh hóa đơn.");
            }
            String rawParsedText = results.get(0).path("ParsedText").asText("").trim();
            String parsedText = Arrays.stream(rawParsedText.split("\\r?\\n"))
                    .filter(line -> {
                        String lower = line.trim().toLowerCase(Locale.ROOT);
                        return !lower.startsWith("[note:") && !lower.contains("helloworld") && !lower.contains("ocr.space/ocrapi");
                    })
                    .collect(java.util.stream.Collectors.joining("\n"))
                    .trim();
            if (parsedText.length() < 5) {
                throw new BadRequestException(
                        "Ảnh hoặc PDF quá mờ, không thể trích xuất văn bản. Vui lòng thử ảnh rõ nét hơn.");
            }
            return parsedText;
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Cloud OCR failed for {}: {}", filePath.getFileName(), ex.getMessage());
            throw new BadRequestException(
                    "Không thể nhận diện văn bản từ hóa đơn qua Cloud OCR (" + ex.getMessage() + "). Vui lòng thử lại hoặc dùng CSV/Excel.");
        }
    }

    /**
     * Resize and JPEG-compress images larger than maxBytes so free Cloud OCR accepts high-res phone photos.
     */
    private byte[] prepareImageForCloudOcr(Path filePath, int maxBytes) throws IOException {
        byte[] raw = Files.readAllBytes(filePath);
        if (raw.length <= maxBytes) {
            return raw;
        }
        BufferedImage original = ImageIO.read(filePath.toFile());
        if (original == null) {
            return raw;
        }

        // Convert to RGB (required for JPEG encoding if source has alpha channel like PNG)
        BufferedImage current = toRgbImage(original, 1.0);
        double[] scales = {1.0, 0.75, 0.55, 0.4};
        float[] qualities = {0.82f, 0.65f, 0.5f};

        for (double scale : scales) {
            BufferedImage scaled = scale == 1.0 ? current : toRgbImage(original, scale);
            for (float q : qualities) {
                byte[] jpeg = encodeJpeg(scaled, q);
                if (jpeg.length <= maxBytes) {
                    return jpeg;
                }
            }
        }
        return encodeJpeg(toRgbImage(original, 0.35), 0.45f);
    }

    private BufferedImage toRgbImage(BufferedImage src, double scale) {
        int targetW = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int targetH = Math.max(1, (int) Math.round(src.getHeight() * scale));
        // Cap max dimension at 2000px for crisp yet compact OCR input
        int maxDim = Math.max(targetW, targetH);
        if (scale == 1.0 && maxDim > 2000) {
            double ratio = 2000.0 / maxDim;
            targetW = Math.max(1, (int) Math.round(src.getWidth() * ratio));
            targetH = Math.max(1, (int) Math.round(src.getHeight() * ratio));
        }
        BufferedImage rgb = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, targetW, targetH);
        g.drawImage(src, 0, 0, targetW, targetH, null);
        g.dispose();
        return rgb;
    }

    private byte[] encodeJpeg(BufferedImage image, float quality) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        ImageWriter writer = writers.next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(quality);
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(baos)) {
            writer.setOutput(ios);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return baos.toByteArray();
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
            BigDecimal totalAmt = extractBestTotalAmount(ocrText);
            if (totalAmt != null && totalAmt.compareTo(BigDecimal.ZERO) > 0) {
                String merchantOrHint = Arrays.stream(lines)
                        .map(String::trim)
                        .filter(s -> s.length() >= 3
                                && !s.startsWith("[")
                                && !s.matches("^[-=*_\\s]+$")
                                && !s.matches("(?iu)^(?:h[oó]a\\s*đ[oơ]n|phi[eế]u\\s*(?:thanh\\s*to[aá]n|t[ií]nh\\s*ti[eề]n)|bi[eê]n\\s*lai|receipt|invoice).*$"))
                        .findFirst()
                        .orElse("");
                rows.add(new ParsedTransactionRow(
                        fallbackDate,
                        totalAmt,
                        TransactionType.EXPENSE,
                        truncate(merchantOrHint, 500)
                ));
            }
        }

        return rows;
    }

    private BigDecimal extractBestTotalAmount(String ocrText) {
        Matcher m = TOTAL_LINE.matcher(ocrText);
        BigDecimal best = null;
        while (m.find()) {
            BigDecimal candidate = tryParseAmount(m.group(1));
            if (candidate != null && candidate.compareTo(BigDecimal.ZERO) > 0) {
                if (best == null || candidate.compareTo(best) > 0) {
                    best = candidate;
                }
            }
        }
        return best;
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

    private BigDecimal extractBestTotalAmount(String ocrText) {
        Matcher m = TOTAL_LINE.matcher(ocrText);
        BigDecimal best = null;
        while (m.find()) {
            BigDecimal candidate = tryParseAmount(m.group(1));
            if (candidate != null && candidate.compareTo(BigDecimal.ZERO) > 0) {
                if (best == null || candidate.compareTo(best) > 0) {
                    best = candidate;
                }
            }
        }
        return best;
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
