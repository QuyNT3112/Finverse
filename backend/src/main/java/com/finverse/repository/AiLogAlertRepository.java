package com.finverse.repository;

import com.finverse.entity.AiLogAlert;
import com.finverse.entity.AiLogAlert.LogType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AiLogAlertRepository extends JpaRepository<AiLogAlert, Long> {
    Page<AiLogAlert> findByUser_UserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
    List<AiLogAlert> findByUser_UserIdAndLogTypeOrderByCreatedAtDesc(Long userId, LogType logType);
}
