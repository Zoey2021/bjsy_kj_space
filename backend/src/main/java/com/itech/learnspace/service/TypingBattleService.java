package com.itech.learnspace.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.itech.learnspace.entity.SysClass;
import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.exception.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.sql.Timestamp;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TypingBattleService {

    private static final int BOARD_LIMIT = 30;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final JdbcTemplate jdbcTemplate;
    private final TeacherClassService teacherClassService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public TypingBattleService(JdbcTemplate jdbcTemplate, TeacherClassService teacherClassService) {
        this.jdbcTemplate = jdbcTemplate;
        this.teacherClassService = teacherClassService;
    }

    @PostConstruct
    public void ensureTable() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS learn_typing_score ("
                + "id BIGINT NOT NULL AUTO_INCREMENT,"
                + "student_id BIGINT NOT NULL,"
                + "class_id BIGINT NOT NULL,"
                + "score INT NOT NULL,"
                + "wave INT NOT NULL,"
                + "max_combo INT NOT NULL,"
                + "accuracy INT NOT NULL,"
                + "kills INT NOT NULL,"
                + "played_at DATETIME NOT NULL,"
                + "PRIMARY KEY (id),"
                + "KEY idx_typing_class_score (class_id, score),"
                + "KEY idx_typing_student_score (student_id, score)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS learn_typing_battle_setting ("
                + "id INT NOT NULL,"
                + "config_json TEXT NOT NULL,"
                + "updated_at DATETIME NULL,"
                + "PRIMARY KEY (id)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    }

    /** 全校开关：对学生是否开放文字大作战（默认开启） */
    public Map<String, Object> getSettings() {
        return normalizeSettings(readSettingsRaw());
    }

    public Map<String, Object> settingsFor(SysUser user) {
        Map<String, Object> settings = getSettings();
        boolean enabled = !Boolean.FALSE.equals(settings.get("enabled"));
        settings.put("canPlay", enabled || isStaff(user));
        return settings;
    }

    public Map<String, Object> saveSettings(Map<String, Object> body) {
        Map<String, Object> clean = normalizeSettings(body);
        try {
            String json = objectMapper.writeValueAsString(clean);
            jdbcTemplate.update(
                    "INSERT INTO learn_typing_battle_setting (id, config_json, updated_at) VALUES (1, ?, NOW()) "
                            + "ON DUPLICATE KEY UPDATE config_json = VALUES(config_json), updated_at = NOW()",
                    json);
        } catch (Exception e) {
            throw new BusinessException("文字大作战开关保存失败");
        }
        return clean;
    }

    public void requireOpenForStudent(SysUser user) {
        if (isStaff(user)) {
            return;
        }
        if (Boolean.FALSE.equals(getSettings().get("enabled"))) {
            throw new BusinessException(403, "文字大作战暂未开放，请等待老师开启");
        }
    }

    public Map<String, Object> submit(SysUser user, Map<String, Object> body) {
        Map<String, Object> result = new HashMap<String, Object>();
        if (user == null || !"STUDENT".equals(user.getRole())) {
            result.put("saved", false);
            result.put("personalBest", false);
            result.put("message", "教师试玩不计入排行榜");
            return result;
        }
        requireOpenForStudent(user);
        if (user.getClassId() == null) {
            throw new BusinessException("还没有班级，成绩暂时不能上榜");
        }
        int score = clamp(body == null ? null : body.get("score"), 0, 500000);
        int wave = clamp(body == null ? null : body.get("wave"), 1, 500);
        int combo = clamp(body == null ? null : body.get("combo"), 0, 9999);
        int accuracy = clamp(body == null ? null : body.get("accuracy"), 0, 100);
        int kills = clamp(body == null ? null : body.get("kills"), 0, 99999);

        Number previous = jdbcTemplate.queryForObject(
                "SELECT MAX(score) FROM learn_typing_score WHERE student_id = ?",
                Number.class, user.getId());
        jdbcTemplate.update(
                "INSERT INTO learn_typing_score "
                        + "(student_id, class_id, score, wave, max_combo, accuracy, kills, played_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, NOW())",
                user.getId(), user.getClassId(), score, wave, combo, accuracy, kills);

        boolean personalBest = previous == null || score > previous.intValue();
        int rank = rankInClass(user.getClassId(), user.getId());
        result.put("saved", true);
        result.put("personalBest", personalBest);
        result.put("score", score);
        result.put("rank", rank);
        return result;
    }

    public Map<String, Object> boardFor(SysUser user, Long classId) {
        if (user == null) {
            throw new BusinessException(401, "请先登录");
        }
        if ("STUDENT".equals(user.getRole())) {
            requireOpenForStudent(user);
            if (user.getClassId() == null) {
                return emptyBoard("班级排行榜", "还没有加入班级");
            }
            String className = className(user.getClassId());
            String title = className == null ? "班级排行榜" : className + "排行榜";
            return buildBoard(title, listBest(user.getClassId()));
        }
        if (!"TEACHER".equals(user.getRole()) && !"ADMIN".equals(user.getRole())) {
            throw new BusinessException(403, "不能查看排行榜");
        }
        if (classId != null) {
            teacherClassService.assertCanView(user.getId(), classId);
            String className = className(classId);
            String title = className == null ? "班级排行榜" : className + "排行榜";
            return buildBoard(title, listBest(classId));
        }
        List<SysClass> classes = teacherClassService.visibleClasses(user.getId());
        List<Long> ids = new ArrayList<Long>();
        for (SysClass clazz : classes) {
            if (clazz.getId() != null) {
                ids.add(clazz.getId());
            }
        }
        if (ids.isEmpty()) {
            return emptyBoard("排行榜", "还没有可查看的班级");
        }
        return buildBoard("文字大作战排行榜", listBest(ids));
    }

    private boolean isStaff(SysUser user) {
        return user != null && ("TEACHER".equals(user.getRole()) || "ADMIN".equals(user.getRole()));
    }

    private Map<String, Object> readSettingsRaw() {
        try {
            List<String> rows = jdbcTemplate.query(
                    "SELECT config_json FROM learn_typing_battle_setting WHERE id = 1 LIMIT 1",
                    (rs, rowNum) -> rs.getString(1));
            if (!rows.isEmpty() && rows.get(0) != null && !rows.get(0).trim().isEmpty()) {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = objectMapper.readValue(rows.get(0), Map.class);
                return parsed;
            }
        } catch (Exception ignored) {
            // 读失败时按默认开启处理
        }
        return null;
    }

    private Map<String, Object> normalizeSettings(Map<String, Object> body) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        Object en = body == null ? null : body.get("enabled");
        out.put("enabled", en == null || Boolean.parseBoolean(String.valueOf(en)));
        return out;
    }

    private Map<String, Object> buildBoard(String title, List<Map<String, Object>> rows) {
        Map<String, Object> data = new HashMap<String, Object>();
        data.put("title", title);
        data.put("list", rows);
        return data;
    }

    private Map<String, Object> emptyBoard(String title, String hint) {
        Map<String, Object> data = buildBoard(title, new ArrayList<Map<String, Object>>());
        data.put("hint", hint);
        return data;
    }

    private List<Map<String, Object>> listBest(Long classId) {
        List<Long> ids = new ArrayList<Long>();
        ids.add(classId);
        return listBest(ids);
    }

    private List<Map<String, Object>> listBest(List<Long> classIds) {
        if (classIds == null || classIds.isEmpty()) {
            return new ArrayList<Map<String, Object>>();
        }
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT s.student_id, u.real_name, c.name AS class_name, ");
        sql.append("s.score, s.wave, s.max_combo, s.accuracy, s.kills, s.played_at ");
        sql.append("FROM learn_typing_score s ");
        sql.append("JOIN sys_user u ON u.id = s.student_id ");
        sql.append("LEFT JOIN sys_class c ON c.id = s.class_id ");
        sql.append("WHERE s.class_id IN (");
        List<Object> args = new ArrayList<Object>();
        for (int i = 0; i < classIds.size(); i++) {
            if (i > 0) {
                sql.append(',');
            }
            sql.append('?');
            args.add(classIds.get(i));
        }
        sql.append(") ORDER BY s.score DESC, s.played_at DESC");
        List<Map<String, Object>> raw = jdbcTemplate.queryForList(sql.toString(), args.toArray());

        Map<Long, Map<String, Object>> best = new LinkedHashMap<Long, Map<String, Object>>();
        for (Map<String, Object> row : raw) {
            Long studentId = toLong(row.get("student_id"));
            if (studentId == null || best.containsKey(studentId)) {
                continue;
            }
            Map<String, Object> item = new HashMap<String, Object>();
            item.put("name", row.get("real_name"));
            item.put("className", row.get("class_name"));
            item.put("score", toInt(row.get("score")));
            item.put("wave", toInt(row.get("wave")));
            item.put("combo", toInt(row.get("max_combo")));
            item.put("accuracy", toInt(row.get("accuracy")));
            item.put("kills", toInt(row.get("kills")));
            item.put("at", toEpoch(row.get("played_at")));
            best.put(studentId, item);
            if (best.size() >= BOARD_LIMIT) {
                break;
            }
        }
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>(best.values());
        list.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                int score = Integer.compare(toInt(b.get("score")), toInt(a.get("score")));
                if (score != 0) {
                    return score;
                }
                return Long.compare(toLongValue(a.get("at")), toLongValue(b.get("at")));
            }
        });
        return list;
    }

    private int rankInClass(Long classId, Long studentId) {
        Number better = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ("
                        + "SELECT student_id, MAX(score) AS best FROM learn_typing_score "
                        + "WHERE class_id = ? GROUP BY student_id"
                        + ") t WHERE t.best > ("
                        + "SELECT COALESCE(MAX(score), 0) FROM learn_typing_score "
                        + "WHERE class_id = ? AND student_id = ?)",
                Number.class, classId, classId, studentId);
        return (better == null ? 0 : better.intValue()) + 1;
    }

    private String className(Long classId) {
        List<String> names = jdbcTemplate.query(
                "SELECT name FROM sys_class WHERE id = ?",
                (rs, rowNum) -> rs.getString(1),
                classId);
        return names.isEmpty() ? null : names.get(0);
    }

    private int clamp(Object value, int min, int max) {
        int n = toInt(value);
        if (n < min) {
            return min;
        }
        if (n > max) {
            return max;
        }
        return n;
    }

    private int toInt(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return (int) Math.round(Double.parseDouble(String.valueOf(value).trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private long toLongValue(Object value) {
        Long n = toLong(value);
        return n == null ? 0L : n;
    }

    private long toEpoch(Object value) {
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toLocalDateTime().atZone(SHANGHAI).toInstant().toEpochMilli();
        }
        if (value instanceof Date) {
            return ((Date) value).getTime();
        }
        return 0L;
    }
}
