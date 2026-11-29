package com.finverse.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finverse.dto.file.ParsedTransactionRow;
import com.finverse.entity.Category;
import com.finverse.entity.Transaction;
import com.finverse.entity.TransactionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Backend-only orchestrator for Google Gemini API calls.
 * Clients are never allowed to call Gemini directly.
 * Implements graceful degradation when API key is missing, rate-limited, or unreachable.
 */
@Service
public class AIOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(AIOrchestrator.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String baseUrl;
    private final String model;

    public AIOrchestrator(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            @Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl,
            @Value("${app.gemini.model:gemini-1.5-flash}") String model
    ) {
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.model = model;
    }

    public record CategorizationSuggestion(int index, Long suggestedCategoryId, Double confidence) {}

    /**
     * Task 1: Categorize DRAFT transactions using Gemini Structured JSON Output.
     * Falls back to keyword matching with conservative confidence if Gemini is unavailable.
     */
    public void categorizeDraftTransactions(List<Transaction> drafts, List<Category> userCategories) {
        if (drafts.isEmpty() || userCategories.isEmpty()) {
            return;
        }

        Map<Long, Category> categoryById = userCategories.stream()
                .collect(Collectors.toMap(Category::getCategoryId, c -> c));

        if (isGeminiConfigured()) {
            try {
                List<CategorizationSuggestion> suggestions = callGeminiForCategorization(drafts, userCategories);
                applySuggestions(drafts, suggestions, categoryById);
                return;
            } catch (Exception ex) {
                log.warn("Gemini categorization failed, falling back to keyword heuristic: {}", ex.getMessage());
            }
        } else {
            log.info("GEMINI_API_KEY not configured; using keyword heuristic fallback for categorization.");
        }

        applyKeywordFallback(drafts, userCategories);
    }

    /**
     * Optional OCR helper: use Gemini to extract structured transactions from noisy OCR text
     * when regex-based parsing yields no rows. Returns empty list on failure.
     */
    public List<ParsedTransactionRow> extractTransactionsFromOcrText(String ocrText) {
        if (!isGeminiConfigured() || ocrText == null || ocrText.isBlank()) {
            return List.of();
        }
        try {
            String prompt = """
                Bạn là hệ thống trích xuất dữ liệu hóa đơn tài chính.
                Hãy trích xuất danh sách giao dịch từ văn bản OCR dưới đây và trả về JSON array đúng định dạng:
                [{"txDate":"YYYY-MM-DD","amount":50000,"type":"EXPENSE","note":"Mô tả ngắn"}]
                Quy tắc:
                - amount phải là số dương > 0.
                - type chỉ được là "INCOME" hoặc "EXPENSE".
                - Nếu không tìm thấy ngày, dùng ngày hôm nay: %s.
                - Nếu văn bản không chứa giao dịch hợp lệ, trả về [].

                Văn bản OCR:
                %s
                """.formatted(LocalDate.now(), ocrText);

            String jsonText = callGeminiJson(prompt);
            JsonNode root = objectMapper.readTree(jsonText);
            if (!root.isArray()) return List.of();

            List<ParsedTransactionRow> rows = new ArrayList<>();
            for (JsonNode node : root) {
                BigDecimal amount = node.has("amount") ? node.get("amount").decimalValue() : null;
                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) continue;

                LocalDate txDate = LocalDate.now();
                if (node.has("txDate") && !node.get("txDate").asText().isBlank()) {
                    try {
                        txDate = LocalDate.parse(node.get("txDate").asText().trim());
                    } catch (Exception ignored) {}
                }
                TransactionType type = "INCOME".equalsIgnoreCase(node.path("type").asText())
                        ? TransactionType.INCOME : TransactionType.EXPENSE;
                String note = node.path("note").asText("Hóa đơn OCR").trim();
                if (note.length() > 500) note = note.substring(0, 500);
                rows.add(new ParsedTransactionRow(txDate, amount, type, note));
            }
            return rows;
        } catch (Exception ex) {
            log.warn("Gemini OCR extraction fallback failed: {}", ex.getMessage());
            return List.of();
        }
    }

    // ── Gemini REST Invocation ────────────────────────────────────────

    private List<CategorizationSuggestion> callGeminiForCategorization(
            List<Transaction> drafts, List<Category> categories) throws Exception {

        String categoriesJson = objectMapper.writeValueAsString(
                categories.stream().map(c -> Map.of(
                        "categoryId", c.getCategoryId(),
                        "name", c.getName(),
                        "type", c.getType().name()
                )).toList()
        );

        List<Map<String, Object>> txList = new ArrayList<>();
        for (int i = 0; i < drafts.size(); i++) {
            Transaction tx = drafts.get(i);
            txList.add(Map.of(
                    "index", i,
                    "type", tx.getType().name(),
                    "amount", tx.getAmount(),
                    "note", tx.getNote() != null ? tx.getNote() : ""
            ));
        }
        String txJson = objectMapper.writeValueAsString(txList);

        String prompt = """
            Bạn là hệ thống phân loại giao dịch tài chính cá nhân FINVERSE.
            Dựa vào danh sách danh mục của người dùng và danh sách giao dịch dưới đây, hãy gợi ý categoryId phù hợp nhất cho từng giao dịch.
            Quy tắc bắt buộc:
            1. Chỉ chọn suggestedCategoryId nằm trong danh sách categories và có cùng type (INCOME/EXPENSE) với giao dịch. Nếu không có danh mục phù hợp, đặt suggestedCategoryId là null.
            2. confidence là số thực từ 0.0 đến 1.0 thể hiện mức độ chắc chắn.
            3. Trả về đúng JSON array theo cấu trúc: [{"index": 0, "suggestedCategoryId": 1, "confidence": 0.92}]

            Categories:
            %s

            Transactions:
            %s
            """.formatted(categoriesJson, txJson);

        String responseText = callGeminiJson(prompt);
        return objectMapper.readValue(responseText, new TypeReference<>() {});
    }

    private String callGeminiJson(String prompt) throws Exception {
        String url = String.format("%s/models/%s:generateContent?key=%s", baseUrl, model, apiKey);

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", prompt))
                )),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "temperature", 0.1
                )
        );

        String rawResponse = restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        JsonNode root = objectMapper.readTree(rawResponse);
        JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
        if (textNode.isMissingNode() || textNode.asText().isBlank()) {
            throw new IllegalStateException("Empty response from Gemini API");
        }
        return textNode.asText().trim();
    }

    private void applySuggestions(
            List<Transaction> drafts,
            List<CategorizationSuggestion> suggestions,
            Map<Long, Category> categoryById) {
        if (suggestions == null) return;
        for (CategorizationSuggestion s : suggestions) {
            if (s.index() < 0 || s.index() >= drafts.size()) continue;
            Transaction tx = drafts.get(s.index());
            if (s.suggestedCategoryId() != null) {
                Category cat = categoryById.get(s.suggestedCategoryId());
                if (cat != null && cat.getType() == tx.getType()) {
                    tx.setCategory(cat);
                }
            }
            if (s.confidence() != null) {
                double clamped = Math.max(0.0, Math.min(1.0, s.confidence()));
                tx.setAiConfidence(clamped);
            }
        }
    }

    /**
     * Lightweight deterministic keyword fallback when Gemini is unavailable.
     * Assigns conservative confidence (0.65) so low-confidence items are flagged for review.
     */
    private void applyKeywordFallback(List<Transaction> drafts, List<Category> categories) {
        for (Transaction tx : drafts) {
            String note = tx.getNote() == null ? "" : tx.getNote().toLowerCase(Locale.ROOT);
            Category matched = findBestKeywordCategory(note, tx.getType(), categories);
            if (matched != null) {
                tx.setCategory(matched);
                tx.setAiConfidence(0.65);
            } else {
                tx.setAiConfidence(0.30);
            }
        }
    }

    private Category findBestKeywordCategory(String note, TransactionType type, List<Category> categories) {
        List<Category> sameType = categories.stream().filter(c -> c.getType() == type).toList();
        if (sameType.isEmpty()) return null;

        Map<String, List<String>> keywordsByCategoryHint = Map.of(
                "ăn uống", List.of("cà phê", "coffee", "highlands", "phở", "cơm", "trà sữa", "nhà hàng", "grabfood", "shopeefood", "ăn", "uống", "bún", "bánh"),
                "di chuyển", List.of("grab", "be ", "xanh sm", "xăng", "petrolimex", "gửi xe", "vé xe", "taxi", "bus"),
                "mua sắm", List.of("shopee", "lazada", "tiki", "siêu thị", "winmart", "coopmart", "bách hóa", "quần áo", "mua"),
                "hóa đơn", List.of("điện", "nước", "internet", "wifi", "fpt", "viettel", "vnpt", "tiền nhà", "thuê nhà"),
                "giải trí", List.of("netflix", "spotify", "cgv", "lotte", "xem phim", "game", "du lịch"),
                "sức khỏe", List.of("thuốc", "pharmacity", "long châu", "bệnh viện", "khám", "nha khoa"),
                "lương", List.of("lương", "salary", "payroll"),
                "thưởng", List.of("thưởng", "bonus", "hoa hồng")
        );

        for (Category cat : sameType) {
            String catName = cat.getName().toLowerCase(Locale.ROOT);
            for (Map.Entry<String, List<String>> entry : keywordsByCategoryHint.entrySet()) {
                if (catName.contains(entry.getKey())) {
                    for (String kw : entry.getValue()) {
                        if (note.contains(kw)) {
                            return cat;
                        }
                    }
                }
            }
        }
        return null;
    }

    private boolean isGeminiConfigured() {
        return apiKey != null && !apiKey.isBlank()
                && !apiKey.equals("your-gemini-api-key-here")
                && !apiKey.equals("placeholder");
    }
}
