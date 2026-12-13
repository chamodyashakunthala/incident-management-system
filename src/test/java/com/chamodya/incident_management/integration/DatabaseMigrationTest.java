package com.chamodya.incident_management.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseMigrationTest extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void flywayCreatesAllTables() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'",
                String.class);

        assertThat(tables).contains(
                "users", "incidents", "comments", "incident_activity", "audit_logs",
                "flyway_schema_history");
    }

    @Test
    void v1MigrationIsAppliedExactlyOnce() {
        Integer applied = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success = true",
                Integer.class);

        assertThat(applied).isEqualTo(1);
    }

    @Test
    void indexesFromTheMigrationExist() {
        List<String> indexes = jdbc.queryForList(
                "select indexname from pg_indexes where schemaname = 'public'",
                String.class);

        assertThat(indexes).contains(
                "idx_incidents_status", "idx_incidents_priority", "idx_incidents_assignee",
                "idx_incidents_reporter", "idx_incidents_created_at", "idx_comments_incident",
                "idx_activity_incident", "idx_audit_created_at");
    }
}