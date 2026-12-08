package com.itech.learnspace.config;

import com.itech.learnspace.service.UnitQuizService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 放宽第16题（1）采分点后，对已考班级答卷按新规则整卷重判（幂等）。
 */
@Component
@Order(34)
public class UnitQuizQ16RescoreSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(UnitQuizQ16RescoreSeeder.class);
    private static final String FLAG_KEY = "unit_quiz_q16_1_accept_v3";

    private final JdbcTemplate jdbcTemplate;
    private final UnitQuizService unitQuizService;

    public UnitQuizQ16RescoreSeeder(JdbcTemplate jdbcTemplate, UnitQuizService unitQuizService) {
        this.jdbcTemplate = jdbcTemplate;
        this.unitQuizService = unitQuizService;
    }

    @Override
    public void run(ApplicationArguments args) {
        ensureFlagTable();
        if (flagDone()) {
            return;
        }
        Long lessonId = findQuizLessonId();
        if (lessonId == null) {
            log.warn("未找到「第一单元小测」课时，跳过第16题重判");
            return;
        }
        try {
            int[] r = unitQuizService.rescoreAllSubmissions(lessonId);
            markDone();
            log.info("第一单元小测第16题采分放宽后重判完成：lessonId={}, 更新{}份, 提分{}份",
                    lessonId, r[0], r[1]);
        } catch (Exception e) {
            log.error("第一单元小测重判失败", e);
        }
    }

    private void ensureFlagTable() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS app_migration_flag ("
                + "flag_key VARCHAR(64) NOT NULL PRIMARY KEY,"
                + "applied_at DATETIME NOT NULL"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    }

    private boolean flagDone() {
        Integer n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app_migration_flag WHERE flag_key = ?",
                Integer.class, FLAG_KEY);
        return n != null && n > 0;
    }

    private void markDone() {
        jdbcTemplate.update(
                "INSERT INTO app_migration_flag(flag_key, applied_at) VALUES (?, NOW()) "
                        + "ON DUPLICATE KEY UPDATE applied_at = NOW()",
                FLAG_KEY);
    }

    private Long findQuizLessonId() {
        String sql = "SELECT cl.id FROM course_lesson cl "
                + "INNER JOIN course_unit cu ON cl.unit_id = cu.id "
                + "INNER JOIN course_grade cg ON cu.grade_id = cg.id "
                + "WHERE cg.name = ? AND cg.textbook_type = ? AND cl.title = ? LIMIT 1";
        List<Long> ids = jdbcTemplate.query(sql,
                (rs, rowNum) -> rs.getLong(1),
                "六年级上册", "MAIN", "第一单元小测");
        return ids.isEmpty() ? null : ids.get(0);
    }
}
