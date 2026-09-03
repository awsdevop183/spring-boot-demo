package com.example.studentmanager.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;

/**
 * The app is expected to start even if MySQL isn't up yet (e.g. it's still
 * booting alongside the app on EC2). This waits for the database on a
 * background thread - never blocking startup - and creates the table once
 * it's reachable. ddl-auto is "none" specifically so nothing here runs on
 * the main startup path.
 */
@Component
public class DatabaseSchemaInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSchemaInitializer.class);
    private static final long RETRY_INTERVAL_MS = 5000;

    private static final String CREATE_STUDENT_TABLE =
            "CREATE TABLE IF NOT EXISTS student (" +
                    "id BIGINT NOT NULL AUTO_INCREMENT, " +
                    "name VARCHAR(255), " +
                    "email VARCHAR(255), " +
                    "course VARCHAR(255), " +
                    "enrollment_date DATE, " +
                    "PRIMARY KEY (id))";

    private final DataSource dataSource;

    public DatabaseSchemaInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        Thread waiter = new Thread(this::waitForDatabaseAndInitSchema, "db-schema-initializer");
        waiter.setDaemon(true);
        waiter.start();
    }

    private void waitForDatabaseAndInitSchema() {
        while (true) {
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement()) {
                statement.execute(CREATE_STUDENT_TABLE);
                log.info("Database connected - schema is ready.");
                return;
            } catch (Exception e) {
                log.warn("Database not reachable yet ({}). Retrying in {}s...",
                        e.getMessage(), RETRY_INTERVAL_MS / 1000);
                sleepQuietly();
            }
        }
    }

    private void sleepQuietly() {
        try {
            Thread.sleep(RETRY_INTERVAL_MS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
