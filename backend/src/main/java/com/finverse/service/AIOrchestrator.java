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
    private final boolean fallbackEnabled;
    private final String fallbackUrl;
    private final String fallbackModel;

    @org.springframework.beans.factory.annotation.Autowired
    public AIOrchestrator(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            @Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl,
            @Value("${app.gemini.model:gemini-1.5-flash}") String model,
            @Value("${app.ai-fallback.enabled:true}") boolean fallbackEnabled,
            @Value("${app.ai-fallback.url:https://text.pollinations.ai/openai}") String fallbackUrl,
            @Value("${app.ai-fallback.model:openai}") String fallbackModel
    ) {
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.model = model;
        this.fallbackEnabled = fallbackEnabled;
        this.fallbackUrl = fallbackUrl;
        this.fallbackModel = fallbackModel;
    }

    public AIOrchestrator(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            String apiKey,
            String baseUrl,
            String model
    ) {
        this(restClientBuilder, objectMapper, apiKey, baseUrl, model, false, "", "");
    }

    public record CategorizationSuggestion(int index, Long suggestedCategoryId, Double confidence) {}
    public record ChatResult(String answer, boolean usedGemini) {}

    /**
     * Task 2: Answer user financial Q&A grounded strictly in pre-computed deterministic context.
     * Falls back to a deterministic Vietnamese summary if Gemini is unavailable or rate-limited.
     */
    public ChatResult answerFinancialQuestion(String periodMonth, String question, String groundedContextJson, String deterministicFallback) {
        if (isGeminiConfigured()) {
            try {
                String prompt = """
                    Bạn là trợ lý tài chính cá nhân thông minh của hệ thống FINVERSE.
                    Nhiệm vụ: Trả lời câu hỏi của người dùng bằng tiếng Việt rõ ràng, súc tích, thực tế và lịch sự.
                    Quy tắc BẮT BUỘC:
                    1. CHỈ sử dụng các số liệu đã được tính toán sẵn trong phần "DỮ LIỆU ĐÃ XÁC NHẬN" dưới đây (kỳ %s).
                    2. TUYỆT ĐỐI KHÔNG tự bịa số liệu, không tự suy đoán giao dịch không có trong dữ liệu.
                    3. Nếu người dùng hỏi về mục không có trong dữ liệu, hãy nói rõ dữ liệu hiện có không ghi nhận mục đó.
                    4. Đưa ra gợi ý hành động cụ thể dựa trên ngân sách và mục tiêu tiết kiệm (nếu có).

                    DỮ LIỆU ĐÃ XÁC NHẬN (Kỳ %s):
                    %s

                    CÂU HỎI CỦA NGƯỜI DÙNG:
                    %s
                    """.formatted(periodMonth, periodMonth, groundedContextJson, question);

                String answer = callGeminiText(prompt);
                return new ChatResult(answer, true);
            } catch (Exception ex) {
                log.warn("Gemini Q&A failed, trying keyless fallback LLM: {}", ex.getMessage());
            }
        }

        if (fallbackEnabled) {
            try {
                String prompt = """
                    Bạn là trợ lý tài chính cá nhân thông minh của hệ thống FINVERSE.
                    Nhiệm vụ: Trả lời câu hỏi của người dùng bằng tiếng Việt rõ ràng, súc tích, thực tế và lịch sự.
                    Quy tắc BẮT BUỘC:
                    1. CHỈ sử dụng các số liệu đã được tính toán sẵn trong phần "DỮ LIỆU ĐÃ XÁC NHẬN" dưới đây (kỳ %s).
                    2. TUYỆT ĐỐI KHÔNG tự bịa số liệu, không tự suy đoán giao dịch không có trong dữ liệu.
                    3. Nếu người dùng hỏi về mục không có trong dữ liệu, hãy nói rõ dữ liệu hiện có không ghi nhận mục đó.
                    4. Đưa ra gợi ý hành động cụ thể dựa trên ngân sách và mục tiêu tiết kiệm (nếu có).

                    DỮ LIỆU ĐÃ XÁC NHẬN (Kỳ %s):
                    %s

                    CÂU HỎI CỦA NGƯỜI DÙNG:
                    %s
                    """.formatted(periodMonth, periodMonth, groundedContextJson, question);

                String answer = callPollinations(prompt, 0.3);
                return new ChatResult(answer, true);
            } catch (Exception ex) {
                log.warn("Pollinations Q&A fallback failed, using deterministic summary: {}", ex.getMessage());
            }
        }

        return new ChatResult(deterministicFallback, false);
    }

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
                log.warn("Gemini categorization failed, trying keyless fallback LLM: {}", ex.getMessage());
            }
        }

        if (fallbackEnabled) {
            try {
                List<CategorizationSuggestion> suggestions = callPollinationsForCategorization(drafts, userCategories);
                applySuggestions(drafts, suggestions, categoryById);
                return;
            } catch (Exception ex) {
                log.warn("Pollinations categorization failed, falling back to keyword heuristic: {}", ex.getMessage());
            }
        }

        applyKeywordFallback(drafts, userCategories);
    }

    /**
     * Optional OCR helper: use Gemini (or keyless Pollinations fallback) to extract structured
     * transactions from noisy OCR text when regex-based parsing yields no rows.
     */
    public List<ParsedTransactionRow> extractTransactionsFromOcrText(String ocrText) {
        if (ocrText == null || ocrText.isBlank()) {
            return List.of();
        }
        String prompt = """
            Bạn là hệ thống trích xuất dữ liệu hóa đơn tài chính.
            Hãy trích xuất danh sách giao dịch từ văn bản OCR dưới đây và trả về JSON array thuần túy (không markdown) đúng định dạng:
            [{"txDate":"YYYY-MM-DD","amount":50000,"type":"EXPENSE","note":"Mô tả ngắn"}]
            Quy tắc:
            - amount phải là số dương > 0.
            - type chỉ được là "INCOME" hoặc "EXPENSE".
            - Nếu không tìm thấy ngày, dùng ngày hôm nay: %s.
            - Nếu văn bản không chứa giao dịch hợp lệ, trả về [].

            Văn bản OCR:
            %s
            """.formatted(LocalDate.now(), ocrText);

        return extractRowsWithLlm(prompt, "Hóa đơn OCR");
    }

    /**
     * Normalize a non-standard bank statement (arbitrary headers, metadata rows,
     * separate debit/credit columns, mixed date formats) into standard ParsedTransactionRow items.
     */
    public List<ParsedTransactionRow> normalizeTabularStatement(String rawStatementText) {
        if (rawStatementText == null || rawStatementText.isBlank()) {
            return List.of();
        }
        String prompt = """
            Bạn là hệ thống chuẩn hóa sao kê ngân hàng / bảng chi tiêu FINVERSE.
            Tệp người dùng tải lên KHÔNG theo định dạng chuẩn (có thể có nhiều dòng tiêu đề thừa, cột Nợ/Có tách riêng, tên cột lạ, định dạng ngày/số tiền khác nhau).
            Hãy đọc dữ liệu thô dưới đây, bỏ qua các dòng tiêu đề/tổng kết không phải giao dịch, và chuẩn hóa thành JSON array thuần túy (không markdown, không giải thích):
            [{"txDate":"YYYY-MM-DD","amount":50000,"type":"EXPENSE","note":"Nội dung giao dịch"}]
            Quy tắc BẮT BUỘC:
            - txDate: chuẩn YYYY-MM-DD (nếu thiếu năm/ngày dùng %s).
            - amount: số dương > 0 (không dấu âm, không ký tự tiền tệ).
            - type: "INCOME" (tiền vào / ghi có / thu / credit) hoặc "EXPENSE" (tiền ra / ghi nợ / chi / debit).
            - note: nội dung/diễn giải ngắn gọn của giao dịch.
            - Nếu không có giao dịch hợp lệ nào, trả về [].

            Dữ liệu sao kê thô:
            %s
            """.formatted(LocalDate.now(), rawStatementText);

        return extractRowsWithLlm(prompt, "Giao dịch chuẩn hóa AI");
    }

    /**
     * Chat-to-Transaction: parses natural Vietnamese text like
     * "Sáng ăn phở 50k, trưa đổ xăng 80k" into DRAFT ParsedTransactionRow items.
     */
    public List<ParsedTransactionRow> parseNaturalLanguageTransactions(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String prompt = """
            Bạn là hệ thống bóc tách giao dịch từ câu nói tự nhiên tiếng Việt của FINVERSE.
            Hãy tách các giao dịch thu/chi trong câu sau và trả về JSON array thuần túy (không markdown):
            [{"txDate":"YYYY-MM-DD","amount":50000,"type":"EXPENSE","note":"Ăn phở"}]
            Quy tắc:
            - Chuyển đổi đơn vị k/nghìn (50k -> 50000), tr/triệu (2tr -> 2000000).
            - Nếu không nhắc ngày cụ thể, dùng ngày hôm nay: %s. Nếu nói "hôm qua", dùng %s.
            - type chỉ được là "INCOME" hoặc "EXPENSE".
            - Nếu không có giao dịch nào, trả về [].

            Câu người dùng:
            %s
            """.formatted(LocalDate.now(), LocalDate.now().minusDays(1), text);

        return extractRowsWithLlm(prompt, "Nhập nhanh từ chat");
    }

    private List<ParsedTransactionRow> extractRowsWithLlm(String prompt, String defaultNote) {
        String jsonText = null;
        if (isGeminiConfigured()) {
            try {
                jsonText = callGeminiJson(prompt);
            } catch (Exception ex) {
                log.warn("Gemini extraction failed, trying keyless fallback: {}", ex.getMessage());
            }
        }
        if (jsonText == null && fallbackEnabled) {
            try {
                jsonText = stripMarkdownFences(callPollinations(prompt, 0.1));
            } catch (Exception ex) {
                log.warn("Pollinations extraction fallback failed: {}", ex.getMessage());
            }
        }
        if (jsonText == null || jsonText.isBlank()) {
            return List.of();
        }
        try {
            JsonNode root = objectMapper.readTree(jsonText);
            if (!root.isArray()) return List.of();

            List<ParsedTransactionRow> rows = new ArrayList<>();
            for (JsonNode node : root) {
                if (!node.has("amount")) continue;
                BigDecimal amount;
                try {
                    amount = new BigDecimal(node.get("amount").asText().replaceAll("[^0-9.]", ""));
                } catch (Exception e) {
                    continue;
                }
                if (amount.compareTo(BigDecimal.ZERO) <= 0) continue;

                LocalDate txDate = LocalDate.now();
                if (node.has("txDate") && !node.get("txDate").asText().isBlank()) {
                    try {
                        txDate = LocalDate.parse(node.get("txDate").asText().trim());
                    } catch (Exception ignored) {}
                }
                TransactionType type = "INCOME".equalsIgnoreCase(node.path("type").asText())
                        ? TransactionType.INCOME : TransactionType.EXPENSE;
                String note = node.path("note").asText(defaultNote).trim();
                if (note.isBlank()) note = defaultNote;
                if (note.length() > 500) note = note.substring(0, 500);
                rows.add(new ParsedTransactionRow(txDate, amount, type, note));
            }
            return rows;
        } catch (Exception ex) {
            log.warn("Failed to parse LLM extracted JSON rows: {}", ex.getMessage());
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
        return callGemini(prompt, "application/json", 0.1);
    }

    private String callGeminiText(String prompt) throws Exception {
        return callGemini(prompt, "text/plain", 0.3);
    }

    private List<CategorizationSuggestion> callPollinationsForCategorization(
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
        String prompt = """
            Bạn là hệ thống phân loại giao dịch tài chính cá nhân FINVERSE.
            Chỉ trả về JSON array thuần túy (không markdown, không giải thích), đúng cấu trúc:
            [{"index": 0, "suggestedCategoryId": 1, "confidence": 0.92}]
            Quy tắc: suggestedCategoryId phải nằm trong danh sách categories và cùng type (INCOME/EXPENSE).

            Categories: %s
            Transactions: %s
            """.formatted(categoriesJson, objectMapper.writeValueAsString(txList));

        String raw = stripMarkdownFences(callPollinations(prompt, 0.1));
        return objectMapper.readValue(raw, new TypeReference<>() {});
    }

    private String callPollinations(String prompt, double temperature) throws Exception {
        Map<String, Object> body = Map.of(
                "model", fallbackModel,
                "temperature", temperature,
                "messages", List.of(Map.of(
                        "role", "user",
                        "content", prompt
                ))
        );

        String rawResponse = restClient.post()
                .uri(fallbackUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        JsonNode root = objectMapper.readTree(rawResponse);
        JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
        if (contentNode.isMissingNode() || contentNode.asText().isBlank()) {
            throw new IllegalStateException("Empty response from Pollinations AI");
        }
        return contentNode.asText().trim();
    }

    private String stripMarkdownFences(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline != -1) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private String callGemini(String prompt, String responseMimeType, double temperature) throws Exception {
        String url = String.format("%s/models/%s:generateContent?key=%s", baseUrl, model, apiKey);

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", prompt))
                )),
                "generationConfig", Map.of(
                        "responseMimeType", responseMimeType,
                        "temperature", temperature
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
