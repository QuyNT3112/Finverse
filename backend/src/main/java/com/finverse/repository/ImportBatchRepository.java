package com.finverse.repository;

import com.finverse.entity.ImportBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ImportBatchRepository extends JpaRepository<ImportBatch, Long> {
    List<ImportBatch> findByUser_UserIdOrderByUploadedAtDesc(Long userId);
    Optional<ImportBatch> findByUser_UserIdAndBatchId(Long userId, Long batchId);
}
