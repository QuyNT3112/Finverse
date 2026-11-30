package com.finverse.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

/**
 * Migrates existing SQLite transactions table if it has an outdated
 * CHECK (type in ('INCOME','EXPENSE')) constraint or lacks PRIMARY KEY on tx_id.
 */
@Component
@Order(1)
public class SqliteSchemaMigrator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SqliteSchemaMigrator.class);
    private final JdbcTemplate jdbc;
    private final DataSource dataSource;

    public SqliteSchemaMigrator(JdbcTemplate jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            String url;
            try (Connection conn = dataSource.getConnection()) {
                url = conn.getMetaData().getURL();
            }
            if (url == null || !url.startsWith("jdbc:sqlite:")) {
                return;
            }
            List<String> ddl = jdbc.queryForList(
                    "SELECT sql FROM sqlite_master WHERE type='table' AND name='transactions'",
                    String.class
            );
            if (ddl.isEmpty() || ddl.get(0) == null) {
                return;
            }
            String tableSql = ddl.get(0);
            boolean missingTransferCheck = tableSql.contains("'INCOME'") && !tableSql.contains("'TRANSFER'");
            boolean missingPrimaryKey = !tableSql.toLowerCase().contains("primary key");

            if (missingTransferCheck || missingPrimaryKey) {
                log.info("Migrating SQLite transactions table (missingTransferCheck={}, missingPrimaryKey={})...",
                        missingTransferCheck, missingPrimaryKey);
                jdbc.execute("PRAGMA foreign_keys=OFF");
                jdbc.execute("""
                    CREATE TABLE transactions_new (
                        tx_id INTEGER PRIMARY KEY AUTOINCREMENT,
                        ai_confidence FLOAT,
                        amount NUMERIC(19,2) NOT NULL,
                        is_duplicate_warning BOOLEAN NOT NULL DEFAULT 0,
                        note VARCHAR(500),
                        status VARCHAR(10) NOT NULL,
                        tx_date DATE NOT NULL,
                        type VARCHAR(10) NOT NULL,
                        batch_id BIGINT,
                        category_id BIGINT,
                        user_id BIGINT NOT NULL,
                        wallet_id BIGINT,
                        target_wallet_id BIGINT
                    )
                    """);
                jdbc.execute("""
                    INSERT INTO transactions_new (
                        tx_id, ai_confidence, amount, is_duplicate_warning, note,
                        status, tx_date, type, batch_id, category_id, user_id, wallet_id, target_wallet_id
                    )
                    SELECT
                        COALESCE(tx_id, rowid), ai_confidence, amount, is_duplicate_warning, note,
                        status, tx_date, type, batch_id, category_id, user_id, wallet_id, target_wallet_id
                    FROM transactions
                    """);
                jdbc.execute("DROP TABLE transactions");
                jdbc.execute("ALTER TABLE transactions_new RENAME TO transactions");
                jdbc.execute("CREATE INDEX IF NOT EXISTS idx_tx_user_status_date ON transactions (user_id, status, tx_date)");
                jdbc.execute("CREATE INDEX IF NOT EXISTS idx_tx_user_category ON transactions (user_id, category_id)");
                jdbc.execute("PRAGMA foreign_keys=ON");
                log.info("SQLite transactions table migration completed.");
            }
        } catch (Exception ex) {
            log.warn("SQLite schema check skipped: {}", ex.getMessage());
        }
    }
}
