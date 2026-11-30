package com.finverse.repository;

import com.finverse.entity.AiLogAlert;
import com.finverse.entity.AiLogAlert.LogType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface AiLogAlertRepository extends JpaRepository<AiLogAlert, Long> {
    Page<AiLogAlert> findByUser_UserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
    List<AiLogAlert> findByUser_UserIdAndLogTypeOrderByCreatedAtDesc(Long userId, LogType logType);

    @Query("""
        SELECT COUNT(a) > 0 FROM AiLogAlert a
        WHERE a.user.userId = :userId
          AND a.logType = :logType
          AND a.promptOrTrigger = :trigger
        """)
    boolean existsAlertByTrigger(
        @Param("userId") Long userId,
        @Param("logType") LogType logType,
        @Param("trigger") String trigger
    );
}
