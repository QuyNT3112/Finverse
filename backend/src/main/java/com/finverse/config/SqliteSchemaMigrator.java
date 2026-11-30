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
 * CHECK (type in ('INCOME','EXPENSE')) constraint that blocks TRANSFER.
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
            if (tableSql.contains("'INCOME'") && !tableSql.contains("'TRANSFER'")) {
                log.info("Migrating SQLite transactions table to allow TRANSFER type...");
                jdbc.execute("PRAGMA foreign_keys=OFF");
                jdbc.execute("CREATE TABLE transactions_new AS SELECT * FROM transactions");
                jdbc.execute("DROP TABLE transactions");
                jdbc.execute("ALTER TABLE transactions_new RENAME TO transactions");
                jdbc.execute("PRAGMA foreign_keys=ON");
                log.info("SQLite transactions table migration completed.");
            }
        } catch (Exception ex) {
            log.warn("SQLite schema check skipped: {}", ex.getMessage());
        }
    }
}
