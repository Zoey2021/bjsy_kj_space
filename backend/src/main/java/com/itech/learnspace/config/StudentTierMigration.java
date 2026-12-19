package com.itech.learnspace.config;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * 记下学期初档，以及后来每次随学习升降的记录。
 */
@Component
public class StudentTierMigration {

    private final JdbcTemplate jdbcTemplate;

    public StudentTierMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void ensureTables() {
        jdbcTemplate.execute(
                "CREATE TABLE IF NOT EXISTS student_tier_state ("
                        + "student_id BIGINT NOT NULL PRIMARY KEY,"
                        + "start_tier VARCHAR(4) NOT NULL,"
                        + "live_tier VARCHAR(4) NOT NULL,"
                        + "updated_at DATETIME NOT NULL"
                        + ") ENGINE=InnoDB");
        jdbcTemplate.execute(
                "CREATE TABLE IF NOT EXISTS student_tier_event ("
                        + "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,"
                        + "student_id BIGINT NOT NULL,"
                        + "lesson_id BIGINT NULL,"
                        + "activity_index INT NULL,"
                        + "event_type VARCHAR(20) NOT NULL,"
                        + "from_tier VARCHAR(4) NULL,"
                        + "to_tier VARCHAR(4) NOT NULL,"
                        + "reason VARCHAR(200) NOT NULL,"
                        + "created_at DATETIME NOT NULL,"
                        + "KEY idx_tier_event_student (student_id, id)"
                        + ") ENGINE=InnoDB");
    }
}
