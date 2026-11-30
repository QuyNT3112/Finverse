package com.finverse.service;

import com.finverse.dto.file.ColumnMapping;
import com.finverse.dto.file.ConfirmBatchRequest;
import com.finverse.dto.file.ConfirmBatchRequest.DraftAction;
import com.finverse.dto.file.ConfirmBatchRequest.DraftItemDecision;
import com.finverse.dto.file.ImportBatchResponse;
import com.finverse.dto.file.ParsedTransactionRow;
import com.finverse.dto.transaction.TransactionResponse;
import com.finverse.entity.Category;
import com.finverse.entity.ImportBatch;
import com.finverse.entity.ImportBatch.BatchStatus;
import com.finverse.entity.ImportBatch.FileType;
import com.finverse.entity.Transaction;
import com.finverse.entity.Transaction.TransactionStatus;
import com.finverse.entity.User;
import com.finverse.exception.BadRequestException;
import com.finverse.exception.ResourceNotFoundException;
import com.finverse.repository.CategoryRepository;
import com.finverse.repository.ImportBatchRepository;
import com.finverse.repository.TransactionRepository;
import com.finverse.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FileImportService {

    private static final double LOW_CONFIDENCE_THRESHOLD = 0.75;

    private final ImportBatchRepository batchRepo;
    private final TransactionRepository txRepo;
    private final CategoryRepository categoryRepo;
    private final UserRepository userRepo;
    private final FileParserService fileParserService;
    private final AIOrchestrator aiOrchestrator;
    private final TransactionService transactionService;
    private final BudgetService budgetService;
    private final String uploadDir;

    public FileImportService(
            ImportBatchRepository batchRepo,
            TransactionRepository txRepo,
            CategoryRepository categoryRepo,
            UserRepository userRepo,
            FileParserService fileParserService,
            AIOrchestrator aiOrchestrator,
            TransactionService transactionService,
            BudgetService budgetService,
            @Value("${app.upload.dir:./uploads}") String uploadDir
    ) {
        this.batchRepo = batchRepo;
        this.txRepo = txRepo;
        this.categoryRepo = categoryRepo;
        this.userRepo = userRepo;
        this.fileParserService = fileParserService;
        this.aiOrchestrator = aiOrchestrator;
        this.transactionService = transactionService;
        this.budgetService = budgetService;
        this.uploadDir = uploadDir;
    }

    /**
     * Upload a statement/receipt file, extract DRAFT transactions, detect duplicates,
     * and run AI categorization. Keeps FAILED batch audit record on parse errors.
     */
    @Transactional(noRollbackFor = BadRequestException.class)
    public ImportBatchResponse uploadAndParse(Long userId, MultipartFile file, ColumnMapping mapping) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Vui lòng chọn tệp để tải lên");
        }

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng không tồn tại"));

        String originalName = Optional.ofNullable(file.getOriginalFilename()).orElse("upload");
        FileType fileType = fileParserService.detectFileType(originalName);

        ImportBatch batch = batchRepo.save(new ImportBatch(user, originalName, fileType));

        try {
            Path storedPath = fileParserService.storeFile(file, uploadDir, userId);

            List<ParsedTransactionRow> parsedRows;
            if (fileType == FileType.CSV || fileType == FileType.XLSX) {
                try {
                    parsedRows = fileParserService.parseTabular(storedPath, fileType, mapping);
                } catch (BadRequestException ex) {
                    String rawText = fileParserService.extractRawTabularText(storedPath, fileType, 80);
                    if (rawText.isBlank()) {
                        throw ex;
                    }
                    parsedRows = aiOrchestrator.normalizeTabularStatement(rawText);
                    if (parsedRows.isEmpty()) {
                        throw ex;
                    }
                }
            } else {
                String ocrText = fileParserService.extractOcrText(storedPath);
                parsedRows = fileParserService.parseOcrText(ocrText);
                if (parsedRows.isEmpty()) {
                    parsedRows = aiOrchestrator.extractTransactionsFromOcrText(ocrText);
                }
                if (parsedRows.isEmpty()) {
                    throw new BadRequestException(
                            "Không tìm thấy giao dịch hợp lệ trong nội dung OCR. Vui lòng kiểm tra lại ảnh/PDF hóa đơn.");
                }
            }

            List<Transaction> drafts = new ArrayList<>(parsedRows.size());
            for (ParsedTransactionRow row : parsedRows) {
                Transaction draft = Transaction.draft(
                        user, batch, row.txDate(), row.amount(), row.type(), row.note());
                if (isPotentialDuplicate(userId, row)) {
                    draft.setIsDuplicateWarning(true);
                }
                drafts.add(draft);
            }

            List<Category> userCategories = categoryRepo.findByUser_UserIdOrderByTypeAscNameAsc(userId);
            aiOrchestrator.categorizeDraftTransactions(drafts, userCategories);

            List<Transaction> savedDrafts = txRepo.saveAll(drafts);
            batch.setStatus(BatchStatus.PENDING_REVIEW);
            batchRepo.save(batch);

            return toBatchResponse(batch, savedDrafts);
        } catch (BadRequestException ex) {
            batch.setStatus(BatchStatus.FAILED);
            batch.setErrorMessage(truncate(ex.getMessage(), 1000));
            batchRepo.save(batch);
            throw ex;
        } catch (IOException ex) {
            batch.setStatus(BatchStatus.FAILED);
            batch.setErrorMessage("Lỗi lưu tệp: " + truncate(ex.getMessage(), 900));
            batchRepo.save(batch);
            throw new BadRequestException("Không thể lưu tệp tải lên: " + ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<ImportBatchResponse> listBatches(Long userId) {
        return batchRepo.findByUser_UserIdOrderByUploadedAtDesc(userId).stream()
                .map(b -> {
                    List<Transaction> drafts = txRepo.findByBatch_BatchIdAndUser_UserIdAndStatus(
                            b.getBatchId(), userId, TransactionStatus.DRAFT);
                    return toBatchResponse(b, drafts);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ImportBatchResponse getBatchDrafts(Long userId, Long batchId) {
        ImportBatch batch = batchRepo.findByUser_UserIdAndBatchId(userId, batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Lô nhập liệu không tồn tại hoặc không thuộc về bạn"));
        List<Transaction> drafts = txRepo.findByBatch_BatchIdAndUser_UserIdAndStatus(
                batchId, userId, TransactionStatus.DRAFT);
        return toBatchResponse(batch, drafts);
    }

    /**
     * Confirm (KEEP) or DISCARD draft transactions in a batch.
     * Only KEEP transactions transition to CONFIRMED and enter dashboards/budgets.
     */
    @Transactional
    public List<TransactionResponse> confirmBatch(Long userId, Long batchId, ConfirmBatchRequest request) {
        ImportBatch batch = batchRepo.findByUser_UserIdAndBatchId(userId, batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Lô nhập liệu không tồn tại hoặc không thuộc về bạn"));

        List<Transaction> batchDrafts = txRepo.findByBatch_BatchIdAndUser_UserIdAndStatus(
                batchId, userId, TransactionStatus.DRAFT);
        Map<Long, Transaction> draftMap = batchDrafts.stream()
                .collect(Collectors.toMap(Transaction::getTxId, t -> t));

        Map<Long, Category> userCategories = categoryRepo.findByUser_UserIdOrderByTypeAscNameAsc(userId).stream()
                .collect(Collectors.toMap(Category::getCategoryId, c -> c));

        List<Transaction> confirmed = new ArrayList<>();
        List<Transaction> toDelete = new ArrayList<>();

        for (DraftItemDecision item : request.items()) {
            Transaction tx = draftMap.get(item.txId());
            if (tx == null) {
                throw new ResourceNotFoundException(
                        "Giao dịch nháp #" + item.txId() + " không tồn tại trong lô này hoặc đã được xử lý");
            }

            if (item.action() == DraftAction.DISCARD) {
                toDelete.add(tx);
                continue;
            }

            if (item.txDate() != null) tx.setTxDate(item.txDate());
            if (item.amount() != null) tx.setAmount(item.amount());
            if (item.type() != null) tx.setType(item.type());
            if (item.note() != null) tx.setNote(item.note().trim());

            if (item.categoryId() != null) {
                Category cat = userCategories.get(item.categoryId());
                if (cat == null) {
                    throw new ResourceNotFoundException("Danh mục không tồn tại hoặc không thuộc về bạn");
                }
                if (cat.getType() != tx.getType()) {
                    throw new BadRequestException(
                            "Loại danh mục (" + cat.getType() + ") không khớp với loại giao dịch (" + tx.getType() + ")");
                }
                tx.setCategory(cat);
            }

            tx.setStatus(TransactionStatus.CONFIRMED);
            confirmed.add(tx);
        }

        if (!toDelete.isEmpty()) {
            txRepo.deleteAll(toDelete);
        }
        List<Transaction> savedConfirmed = confirmed.isEmpty() ? List.of() : txRepo.saveAll(confirmed);
        for (Transaction tx : savedConfirmed) {
            if (tx.getType() == com.finverse.entity.TransactionType.EXPENSE && tx.getCategory() != null) {
                budgetService.checkAndRecordAlerts(userId, tx.getCategory().getCategoryId(), tx.getTxDate());
            }
        }

        List<Transaction> remainingDrafts = txRepo.findByBatch_BatchIdAndUser_UserIdAndStatus(
                batchId, userId, TransactionStatus.DRAFT);
        if (remainingDrafts.isEmpty()) {
            batch.setStatus(BatchStatus.COMPLETED);
            batchRepo.save(batch);
        }

        return savedConfirmed.stream().map(transactionService::toResponse).toList();
    }

    @Transactional
    public void discardBatch(Long userId, Long batchId) {
        ImportBatch batch = batchRepo.findByUser_UserIdAndBatchId(userId, batchId)
                .orElseThrow(() -> new ResourceNotFoundException("Lô nhập liệu không tồn tại hoặc không thuộc về bạn"));
        List<Transaction> drafts = txRepo.findByBatch_BatchIdAndUser_UserIdAndStatus(
                batchId, userId, TransactionStatus.DRAFT);
        if (!drafts.isEmpty()) {
            txRepo.deleteAll(drafts);
        }
        batch.setStatus(BatchStatus.COMPLETED);
        batchRepo.save(batch);
    }

    // ── Duplicate Detection Helper ────────────────────────────────────

    private boolean isPotentialDuplicate(Long userId, ParsedTransactionRow row) {
        List<Transaction> sameDateAndAmount = txRepo.findConfirmedByUserAndDateAndAmount(
                userId, row.txDate(), row.amount());
        if (sameDateAndAmount.isEmpty()) {
            return false;
        }
        String candidateNote = normalizeNote(row.note());
        for (Transaction existing : sameDateAndAmount) {
            String existingNote = normalizeNote(existing.getNote());
            if (candidateNote.equals(existingNote)
                    || (!candidateNote.isEmpty() && existingNote.contains(candidateNote))
                    || (!existingNote.isEmpty() && candidateNote.contains(existingNote))) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeNote(String note) {
        if (note == null) return "";
        return note.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private ImportBatchResponse toBatchResponse(ImportBatch batch, List<Transaction> drafts) {
        List<TransactionResponse> txResponses = drafts.stream()
                .map(transactionService::toResponse)
                .toList();
        int duplicates = (int) drafts.stream()
                .filter(t -> Boolean.TRUE.equals(t.getIsDuplicateWarning()))
                .count();
        int lowConfidence = (int) drafts.stream()
                .filter(t -> t.getAiConfidence() == null || t.getAiConfidence() < LOW_CONFIDENCE_THRESHOLD)
                .count();
        return new ImportBatchResponse(
                batch.getBatchId(),
                batch.getFileName(),
                batch.getFileType(),
                batch.getStatus(),
                batch.getUploadedAt(),
                batch.getErrorMessage(),
                drafts.size(),
                duplicates,
                lowConfidence,
                txResponses
        );
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
