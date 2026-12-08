package com.itech.learnspace.service;

import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.exception.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PythonLabService {

    private static final int MAX_CHARS = 20000;

    private final JdbcTemplate jdbcTemplate;

    public PythonLabService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void ensureTable() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS learn_python_code ("
                + "user_id BIGINT NOT NULL,"
                + "source MEDIUMTEXT NOT NULL,"
                + "updated_at DATETIME NOT NULL,"
                + "PRIMARY KEY (user_id)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    }

    public Map<String, Object> load(SysUser user) {
        requireUser(user);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT source, updated_at FROM learn_python_code WHERE user_id = ?",
                user.getId());
        Map<String, Object> data = new HashMap<String, Object>();
        if (rows.isEmpty()) {
            data.put("saved", false);
            data.put("source", "");
            return data;
        }
        Object source = rows.get(0).get("source");
        data.put("saved", true);
        data.put("source", source == null ? "" : String.valueOf(source));
        return data;
    }

    public Map<String, Object> save(SysUser user, Map<String, Object> body) {
        requireUser(user);
        String source = "";
        if (body != null && body.get("source") != null) {
            source = String.valueOf(body.get("source"));
        }
        if (source.length() > MAX_CHARS) {
            throw new BusinessException("代码太长了，请删短一些再保存");
        }
        jdbcTemplate.update(
                "INSERT INTO learn_python_code (user_id, source, updated_at) VALUES (?, ?, NOW()) "
                        + "ON DUPLICATE KEY UPDATE source = VALUES(source), updated_at = NOW()",
                user.getId(), source);
        Map<String, Object> data = new HashMap<String, Object>();
        data.put("saved", true);
        return data;
    }

    private void requireUser(SysUser user) {
        if (user == null || user.getId() == null) {
            throw new BusinessException(401, "请先登录");
        }
    }
}
