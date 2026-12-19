package com.itech.learnspace.config;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * 给学生记下最近一次登录时间，教师座位图用来显示绿点。
 * 旧库没有这一列时，启动时补上，避免手工改表。
 */
@Component
public class ClassLoginAtMigration {

    private final JdbcTemplate jdbcTemplate;

    public ClassLoginAtMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void ensureColumn() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' "
                        + "AND COLUMN_NAME = 'class_login_at'",
                Integer.class);
        if (count != null && count == 0) {
            jdbcTemplate.execute(
                    "ALTER TABLE sys_user ADD COLUMN class_login_at DATETIME NULL "
                            + "COMMENT '学生最近一次登录时间'");
        }
    }
}
