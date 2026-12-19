package com.itech.learnspace.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itech.learnspace.config.ActivityProperties;
import com.itech.learnspace.entity.CourseLesson;
import com.itech.learnspace.entity.SysClass;
import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.exception.BusinessException;
import com.itech.learnspace.repository.CourseLessonRepository;
import com.itech.learnspace.repository.SysClassRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@Service
public class ScratchCommunityService {

    private static final Logger log = LoggerFactory.getLogger(ScratchCommunityService.class);

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_PUBLISHED = "published";
    public static final String STATUS_REJECTED = "rejected";
    public static final String STATUS_WITHDRAWN = "withdrawn";

    /** 内置示范作品的展示作者：学生作品一律化名，不展示真实姓名 */
    private static final String BUILTIN_AUTHOR = "匿名同学";

    private final JdbcTemplate jdbcTemplate;
    private final SysClassRepository classRepository;
    private final CourseLessonRepository lessonRepository;
    private final ParkService parkService;
    private final ActivityProperties activityProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ScratchCommunityService(JdbcTemplate jdbcTemplate,
                                   SysClassRepository classRepository,
                                   CourseLessonRepository lessonRepository,
                                   ParkService parkService,
                                   ActivityProperties activityProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.classRepository = classRepository;
        this.lessonRepository = lessonRepository;
        this.parkService = parkService;
        this.activityProperties = activityProperties;
    }

    @PostConstruct
    public void ensureSchema() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS learn_scratch_community_setting ("
                + "id INT NOT NULL,"
                + "config_json TEXT NOT NULL,"
                + "updated_at DATETIME NULL,"
                + "PRIMARY KEY (id)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS scratch_project ("
                + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                + "title VARCHAR(120) NOT NULL,"
                + "author_id BIGINT NULL,"
                + "author_name VARCHAR(64) NOT NULL,"
                + "class_id BIGINT NULL,"
                + "class_name VARCHAR(64) NULL,"
                + "cover_url VARCHAR(500) NULL,"
                + "scratch_id VARCHAR(32) NULL,"
                + "sb3_path VARCHAR(500) NULL,"
                + "view_count INT NOT NULL DEFAULT 0,"
                + "like_count INT NOT NULL DEFAULT 0,"
                + "featured TINYINT NOT NULL DEFAULT 0,"
                + "published TINYINT NOT NULL DEFAULT 0,"
                + "status VARCHAR(20) NOT NULL DEFAULT 'pending',"
                + "reject_reason VARCHAR(200) NULL,"
                + "created_at DATETIME NOT NULL,"
                + "updated_at DATETIME NOT NULL"
                + ")");
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS scratch_project_like ("
                + "project_id BIGINT NOT NULL,"
                + "student_id BIGINT NOT NULL,"
                + "created_at DATETIME NOT NULL,"
                + "PRIMARY KEY (project_id, student_id)"
                + ")");
        ensureColumn("scratch_project", "class_id", "BIGINT NULL");
        ensureColumn("scratch_project", "status", "VARCHAR(20) NOT NULL DEFAULT 'pending'");
        ensureColumn("scratch_project", "reject_reason", "VARCHAR(200) NULL");
        // 先补齐旧数据 status，再撤回所有没有 .sb3 的作品（含早期示范课）
        jdbcTemplate.update(
                "UPDATE scratch_project SET status = 'published' WHERE published = 1 AND (status IS NULL OR status = '')");
        jdbcTemplate.update(
                "UPDATE scratch_project SET status = 'pending' WHERE published = 0 AND (status IS NULL OR status = '')");
        jdbcTemplate.update(
                "UPDATE scratch_project SET status = ?, published = 0, updated_at = NOW() "
                        + "WHERE (sb3_path IS NULL OR TRIM(sb3_path) = '')",
                STATUS_WITHDRAWN);
        // 早期示范作品曾用学生真名命名，先把旧路径/旧作者迁移为化名，再按新路径幂等上架
        migrateLegacySample("/scratch-samples/jiangchenxi.sb3",
                "/scratch-samples/sample-starship.sb3",
                "/scratch-samples/sample-starship-cover.png", "勇闯星际");
        migrateLegacySample("/scratch-samples/jiangchenxi-cat-mouse.sb3",
                "/scratch-samples/sample-cat-mouse.sb3",
                "/scratch-samples/sample-cat-mouse-cover.png", "猫抓老鼠");
        ensureBuiltinSample("勇闯星际", BUILTIN_AUTHOR, "2021级9班",
                "/scratch-samples/sample-starship.sb3",
                "/scratch-samples/sample-starship-cover.png");
        ensureBuiltinSample("猫抓老鼠", BUILTIN_AUTHOR, "2021级9班",
                "/scratch-samples/sample-cat-mouse.sb3",
                "/scratch-samples/sample-cat-mouse-cover.png");
        backfillOpeningCovers();
    }

    /** 旧路径 → 新路径迁移（幂等）。新路径已有记录时删除旧记录，避免同一作品重复出现。 */
    private void migrateLegacySample(String oldPath, String newPath, String coverUrl, String title) {
        if (resolveExistingFile(newPath) == null) {
            return;
        }
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM scratch_project WHERE sb3_path = ?", Integer.class, newPath);
        if (exists != null && exists > 0) {
            jdbcTemplate.update("DELETE FROM scratch_project WHERE sb3_path = ?", oldPath);
            return;
        }
        jdbcTemplate.update(
                "UPDATE scratch_project SET sb3_path = ?, cover_url = ?, title = ?, author_name = ?, "
                        + "updated_at = NOW() WHERE sb3_path = ?",
                newPath, coverUrl, title, BUILTIN_AUTHOR, oldPath);
    }

    /** 内置示范作品：存在 .sb3 则发布/刷新元数据；仅按 sb3_path 匹配，互不覆盖。 */
    private void ensureBuiltinSample(String title, String authorName, String className,
                                     String sb3Path, String coverUrl) {
        if (resolveExistingFile(sb3Path) == null) {
            return;
        }
        String cover = (coverUrl != null && resolveExistingFile(coverUrl) != null) ? coverUrl : "";
        int fixed = jdbcTemplate.update(
                "UPDATE scratch_project SET title = ?, author_name = ?, class_name = ?, cover_url = ?, "
                        + "sb3_path = ?, status = ?, published = 1, featured = 1, "
                        + "reject_reason = NULL, updated_at = NOW() WHERE sb3_path = ?",
                title, authorName, className, cover, sb3Path, STATUS_PUBLISHED, sb3Path);
        if (fixed > 0) {
            return;
        }
        Integer n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM scratch_project WHERE sb3_path = ?",
                Integer.class, sb3Path);
        if (n != null && n > 0) {
            return;
        }
        long id = insertProject(title, null, authorName, null, className, sb3Path, 1, 1, STATUS_PUBLISHED);
        if (cover != null && !cover.isEmpty()) {
            jdbcTemplate.update(
                    "UPDATE scratch_project SET cover_url = ?, updated_at = NOW() WHERE id = ?",
                    cover, id);
        }
    }

    private void ensureColumn(String table, String column, String ddl) {
        Integer n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                Integer.class, table, column);
        if (n == null || n == 0) {
            jdbcTemplate.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + ddl);
        }
    }

    /** 全校开关：对学生是否开放编程作品社区（默认开启） */
    public Map<String, Object> getSettings() {
        return normalizeSettings(readSettingsRaw());
    }

    public Map<String, Object> saveSettings(Map<String, Object> body) {
        Map<String, Object> clean = normalizeSettings(body);
        try {
            String json = objectMapper.writeValueAsString(clean);
            jdbcTemplate.update(
                    "INSERT INTO learn_scratch_community_setting (id, config_json, updated_at) VALUES (1, ?, NOW()) "
                            + "ON DUPLICATE KEY UPDATE config_json = VALUES(config_json), updated_at = NOW()",
                    json);
        } catch (Exception e) {
            throw new BusinessException("编程社区设置保存失败");
        }
        return clean;
    }

    public boolean isCommunityOpen() {
        return !Boolean.FALSE.equals(getSettings().get("enabled"));
    }

    /** 学生端是否可进入：全校开关打开，且已完成本班当前课时。教师不受限。 */
    public Map<String, Object> settingsFor(SysUser user) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.putAll(getSettings());
        boolean enabled = !Boolean.FALSE.equals(out.get("enabled"));
        if (isStaff(user)) {
            out.put("canEnter", Boolean.TRUE);
            out.put("lessonReady", Boolean.TRUE);
            out.put("blockReason", "");
            return out;
        }
        String lessonBlock = unfinishedLesson(user);
        boolean ready = lessonBlock == null;
        out.put("lessonReady", ready);
        if (!enabled) {
            out.put("canEnter", Boolean.FALSE);
            out.put("blockReason", "老师暂未开放编程作品社区");
            return out;
        }
        out.put("canEnter", ready);
        out.put("blockReason", ready ? "" : lessonBlock);
        return out;
    }

    /** 学生侧接口：未开放或未完成本课则拒绝；教师/管理员不受影响 */
    public void requireOpenForStudent(SysUser user) {
        if (isStaff(user)) {
            return;
        }
        if (!isCommunityOpen()) {
            throw new BusinessException(403, "编程作品社区暂未开放，请等待老师开启");
        }
        String lessonBlock = unfinishedLesson(user);
        if (lessonBlock != null) {
            throw new BusinessException(403, lessonBlock);
        }
    }

    private boolean isStaff(SysUser user) {
        return user != null && ("TEACHER".equals(user.getRole()) || "ADMIN".equals(user.getRole()));
    }

    /** 未完成本班当前课时时返回提示；已完成返回 null。 */
    private String unfinishedLesson(SysUser student) {
        if (student == null || student.getClassId() == null) {
            return "请先完成本课的学习后再进入编程作品社区";
        }
        SysClass clazz = classRepository.findById(student.getClassId()).orElse(null);
        Long lessonId = clazz == null ? null : clazz.getCurrentLessonId();
        if (lessonId == null) {
            return "请先完成本课的学习后再进入编程作品社区";
        }
        if (parkService.isLessonCompleted(student.getId(), lessonId)) {
            return null;
        }
        String title = lessonRepository.findById(lessonId).map(CourseLesson::getTitle).orElse("");
        String name = StringUtils.hasText(title) ? "「" + title + "」" : "本课";
        return "请先完成" + name + "的学习后再进入编程作品社区";
    }

    private Map<String, Object> readSettingsRaw() {
        try {
            List<String> rows = jdbcTemplate.query(
                    "SELECT config_json FROM learn_scratch_community_setting WHERE id = 1 LIMIT 1",
                    (rs, rowNum) -> rs.getString(1));
            if (!rows.isEmpty() && StringUtils.hasText(rows.get(0))) {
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

    /** 社区广场：仅已发布（老师推荐优先） */
    public List<Map<String, Object>> list(String sort, SysUser viewer) {
        requireOpenForStudent(viewer);
        String order = "hot".equalsIgnoreCase(sort)
                ? "featured DESC, like_count DESC, view_count DESC, id DESC"
                : "featured DESC, id DESC";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM scratch_project WHERE status = ? AND published = 1 "
                        + "AND sb3_path IS NOT NULL AND TRIM(sb3_path) <> '' ORDER BY " + order,
                STATUS_PUBLISHED);
        Long viewerId = studentId(viewer);
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> row : rows) {
            out.add(card(row, viewerId, false, null));
        }
        return out;
    }

    /** 学生自己的投稿 */
    public List<Map<String, Object>> mine(SysUser student) {
        if (student == null || !"STUDENT".equals(student.getRole())) {
            throw new BusinessException(403, "请用学生账号查看");
        }
        requireOpenForStudent(student);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM scratch_project WHERE author_id = ? ORDER BY id DESC", student.getId());
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> row : rows) {
            out.add(card(row, student.getId(), false, null));
        }
        return out;
    }

    /** 教师审核列表 */
    public List<Map<String, Object>> teacherList(String status) {
        String st = status == null ? "" : status.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> rows;
        if ("pending".equals(st) || "published".equals(st) || "rejected".equals(st) || "withdrawn".equals(st)) {
            rows = jdbcTemplate.queryForList(
                    "SELECT * FROM scratch_project WHERE status = ? ORDER BY id DESC", st);
        } else {
            rows = jdbcTemplate.queryForList(
                    "SELECT * FROM scratch_project ORDER BY "
                            + "FIELD(status,'pending','published','rejected','withdrawn'), id DESC");
        }
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> row : rows) {
            out.add(card(row, null, false, null));
        }
        return out;
    }

    public Map<String, Object> teacherCounts() {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("pending", countStatus(STATUS_PENDING));
        m.put("published", countStatus(STATUS_PUBLISHED));
        m.put("rejected", countStatus(STATUS_REJECTED));
        m.put("withdrawn", countStatus(STATUS_WITHDRAWN));
        return m;
    }

    private int countStatus(String status) {
        Integer n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM scratch_project WHERE status = ?", Integer.class, status);
        return n == null ? 0 : n;
    }

    @Transactional
    public Map<String, Object> detail(long id, SysUser viewer, String publicOrigin) {
        requireOpenForStudent(viewer);
        Map<String, Object> row = oneAny(id);
        String status = str(row.get("status"));
        boolean published = intVal(row.get("published")) == 1 && STATUS_PUBLISHED.equals(status);
        boolean owner = viewer != null && "STUDENT".equals(viewer.getRole())
                && row.get("author_id") != null
                && viewer.getId().equals(((Number) row.get("author_id")).longValue());
        boolean teacher = viewer != null
                && ("TEACHER".equals(viewer.getRole()) || "ADMIN".equals(viewer.getRole()));
        if (!published && !owner && !teacher) {
            throw new BusinessException(404, "作品不存在或尚未发布");
        }
        if (published) {
            jdbcTemplate.update("UPDATE scratch_project SET view_count = view_count + 1 WHERE id = ?", id);
            row.put("view_count", intVal(row.get("view_count")) + 1);
        }
        return card(row, studentId(viewer), true, publicOrigin);
    }

    @Transactional
    public Map<String, Object> toggleLike(long id, SysUser student) {
        if (student == null || !"STUDENT".equals(student.getRole())) {
            throw new BusinessException(403, "请用学生账号点赞");
        }
        requireOpenForStudent(student);
        Map<String, Object> row = onePublished(id);
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM scratch_project_like WHERE project_id = ? AND student_id = ?",
                Integer.class, id, student.getId());
        boolean liked;
        if (exists != null && exists > 0) {
            jdbcTemplate.update("DELETE FROM scratch_project_like WHERE project_id = ? AND student_id = ?",
                    id, student.getId());
            jdbcTemplate.update("UPDATE scratch_project SET like_count = GREATEST(like_count - 1, 0) WHERE id = ?", id);
            liked = false;
        } else {
            jdbcTemplate.update(
                    "INSERT INTO scratch_project_like (project_id, student_id, created_at) VALUES (?,?,?)",
                    id, student.getId(), Timestamp.valueOf(LocalDateTime.now()));
            jdbcTemplate.update("UPDATE scratch_project SET like_count = like_count + 1 WHERE id = ?", id);
            liked = true;
        }
        Map<String, Object> card = card(oneAny(id), student.getId(), true, null);
        card.put("liked", liked);
        card.put("message", liked ? "已点赞" : "已取消点赞");
        return card;
    }

    @Transactional
    public Map<String, Object> submit(SysUser student, String title, MultipartFile file) {
        if (student == null || !"STUDENT".equals(student.getRole())) {
            throw new BusinessException(403, "请用学生账号投稿");
        }
        requireOpenForStudent(student);
        String t = normalizeTitle(title);
        String publicPath = saveSb3(file);

        Long classId = student.getClassId();
        String className = null;
        if (classId != null) {
            className = classRepository.findById(classId).map(c -> c.getName()).orElse(null);
        }

        long id = insertProject(
                t,
                student.getId(),
                student.getRealName() != null ? student.getRealName() : student.getUsername(),
                classId,
                className,
                publicPath,
                0,
                0,
                STATUS_PENDING);
        Map<String, Object> card = card(oneAny(id), student.getId(), false, null);
        card.put("message", "已提交，等待老师审核");
        return card;
    }

    /**
     * 教师直接上传并发布到编程作品社区，学生可见、可玩、可点赞。
     */
    @Transactional
    public Map<String, Object> teacherPublish(SysUser teacher, String title, MultipartFile file) {
        if (teacher == null || !("TEACHER".equals(teacher.getRole()) || "ADMIN".equals(teacher.getRole()))) {
            throw new BusinessException(403, "仅教师可上传发布");
        }
        String t = normalizeTitle(title);
        String publicPath = saveSb3(file);
        String authorName = teacher.getRealName() != null && !teacher.getRealName().trim().isEmpty()
                ? teacher.getRealName().trim() + "（老师）"
                : "老师推荐";
        long id = insertProject(
                t,
                teacher.getId(),
                authorName,
                null,
                "老师推荐",
                publicPath,
                1,
                1,
                STATUS_PUBLISHED);
        rememberOpeningCover(id, publicPath);
        Map<String, Object> card = card(oneAny(id), null, true, null);
        card.put("message", "已发布到编程作品社区");
        return card;
    }

    private String normalizeTitle(String title) {
        String t = title == null ? "" : title.trim();
        if (t.isEmpty() || t.length() > 40) {
            throw new BusinessException("请为作品取名（1～40 个字）");
        }
        return t;
    }

    private String saveSb3(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请上传 Scratch 作品文件（.sb3）");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!original.endsWith(".sb3")) {
            throw new BusinessException("请上传 .sb3 文件（在 Scratch 中：文件 → 保存到电脑）");
        }
        if (file.getSize() > 40L * 1024 * 1024) {
            throw new BusinessException("文件太大，请控制在 40MB 以内");
        }
        String fileName = "p" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + ".sb3";
        Path dir = Paths.get(activityProperties.getHtmlOutputDir(), "scratch");
        try {
            Files.createDirectories(dir);
            file.transferTo(dir.resolve(fileName).toFile());
        } catch (IOException e) {
            throw new BusinessException("上传失败，请稍后再试");
        }
        return "/lessons/generated/scratch/" + fileName;
    }

    private long insertProject(String title, Long authorId, String authorName, Long classId, String className,
                               String sb3Path, int featured, int published, String status) {
        LocalDateTime now = LocalDateTime.now();
        KeyHolder keys = new GeneratedKeyHolder();
        final String finalClassName = className;
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO scratch_project (title, author_id, author_name, class_id, class_name, cover_url, scratch_id,"
                            + " sb3_path, view_count, like_count, featured, published, status, reject_reason, created_at, updated_at)"
                            + " VALUES (?,?,?,?,?,?,NULL,?,0,0,?,?,?,NULL,?,?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, title);
            if (authorId == null) {
                ps.setObject(2, null);
            } else {
                ps.setLong(2, authorId);
            }
            ps.setString(3, authorName);
            if (classId == null) {
                ps.setObject(4, null);
            } else {
                ps.setLong(4, classId);
            }
            ps.setString(5, finalClassName);
            ps.setString(6, "");
            ps.setString(7, sb3Path);
            ps.setInt(8, featured);
            ps.setInt(9, published);
            ps.setString(10, status);
            ps.setTimestamp(11, Timestamp.valueOf(now));
            ps.setTimestamp(12, Timestamp.valueOf(now));
            return ps;
        }, keys);
        Number key = keys.getKey();
        if (key == null) {
            throw new BusinessException("提交失败，请稍后再试");
        }
        return key.longValue();
    }

    /** 教师强制修改作品名称（含学生投稿） */
    @Transactional
    public Map<String, Object> teacherRename(long id, SysUser teacher, String title) {
        if (teacher == null || !("TEACHER".equals(teacher.getRole()) || "ADMIN".equals(teacher.getRole()))) {
            throw new BusinessException(403, "仅教师可改名");
        }
        oneAny(id);
        String t = normalizeTitle(title);
        jdbcTemplate.update(
                "UPDATE scratch_project SET title = ?, updated_at = ? WHERE id = ?",
                t, Timestamp.valueOf(LocalDateTime.now()), id);
        Map<String, Object> card = card(oneAny(id), null, false, null);
        card.put("message", "作品名称已更新");
        return card;
    }

    @Transactional
    public Map<String, Object> review(long id, SysUser teacher, String action, String reason) {
        if (teacher == null || !("TEACHER".equals(teacher.getRole()) || "ADMIN".equals(teacher.getRole()))) {
            throw new BusinessException(403, "仅教师可审核");
        }
        Map<String, Object> row = oneAny(id);
        String act = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
        LocalDateTime now = LocalDateTime.now();
        if ("approve".equals(act) || "publish".equals(act)) {
            jdbcTemplate.update(
                    "UPDATE scratch_project SET status = ?, published = 1, reject_reason = NULL, updated_at = ? WHERE id = ?",
                    STATUS_PUBLISHED, Timestamp.valueOf(now), id);
            String sb3 = row.get("sb3_path") == null ? "" : String.valueOf(row.get("sb3_path"));
            rememberOpeningCover(id, sb3);
        } else if ("reject".equals(act)) {
            String r = reason == null ? "" : reason.trim();
            if (r.length() > 100) {
                r = r.substring(0, 100);
            }
            jdbcTemplate.update(
                    "UPDATE scratch_project SET status = ?, published = 0, reject_reason = ?, updated_at = ? WHERE id = ?",
                    STATUS_REJECTED, r.isEmpty() ? "请修改后重新上传" : r, Timestamp.valueOf(now), id);
        } else if ("withdraw".equals(act)) {
            jdbcTemplate.update(
                    "UPDATE scratch_project SET status = ?, published = 0, updated_at = ? WHERE id = ?",
                    STATUS_WITHDRAWN, Timestamp.valueOf(now), id);
        } else {
            throw new BusinessException("未知操作");
        }
        Map<String, Object> card = card(oneAny(id), null, false, null);
        if ("approve".equals(act) || "publish".equals(act)) {
            card.put("message", "已发布到学生社区");
        } else if ("reject".equals(act)) {
            card.put("message", "已退回");
        } else {
            card.put("message", "已撤回");
        }
        return card;
    }

    /** 已发布但还没有封面的作品，用开场造型补一张。失败不影响启动。 */
    private void backfillOpeningCovers() {
        List<Map<String, Object>> rows;
        try {
            rows = jdbcTemplate.queryForList(
                    "SELECT id, sb3_path FROM scratch_project WHERE status = ? AND published = 1 "
                            + "AND (cover_url IS NULL OR TRIM(cover_url) = '') "
                            + "AND sb3_path IS NOT NULL AND TRIM(sb3_path) <> ''",
                    STATUS_PUBLISHED);
        } catch (Exception e) {
            log.warn("读取待补封面作品失败: {}", e.getMessage());
            return;
        }
        for (Map<String, Object> row : rows) {
            if (row.get("id") == null) {
                continue;
            }
            rememberOpeningCover(((Number) row.get("id")).longValue(), String.valueOf(row.get("sb3_path")));
        }
    }

    /**
     * 从 .sb3 取出开场时最前面那个可见角色的当前造型，作为封面。
     * 没有角色时用舞台背景。抽不出来就保持原封面，不打断审核。
     */
    private void rememberOpeningCover(long projectId, String sb3PublicPath) {
        try {
            String coverUrl = writeOpeningCover(projectId, sb3PublicPath);
            if (!StringUtils.hasText(coverUrl)) {
                return;
            }
            jdbcTemplate.update(
                    "UPDATE scratch_project SET cover_url = ?, updated_at = NOW() WHERE id = ?",
                    coverUrl, projectId);
        } catch (Exception e) {
            log.warn("作品 {} 封面提取失败: {}", projectId, e.getMessage());
        }
    }

    private String writeOpeningCover(long projectId, String sb3PublicPath) throws IOException {
        Path sb3 = resolveExistingFile(sb3PublicPath);
        if (sb3 == null) {
            return null;
        }
        byte[] bytes;
        String ext;
        ZipFile zip = new ZipFile(sb3.toFile());
        try {
            ZipEntry project = zip.getEntry("project.json");
            if (project == null) {
                return null;
            }
            JsonNode root;
            InputStream in = zip.getInputStream(project);
            try {
                root = objectMapper.readTree(in);
            } finally {
                in.close();
            }
            String asset = pickOpeningAsset(root);
            if (!StringUtils.hasText(asset) || asset.contains("..") || asset.contains("/") || asset.contains("\\")) {
                return null;
            }
            int dot = asset.lastIndexOf('.');
            ext = dot < 0 ? "" : asset.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (!"png".equals(ext) && !"jpg".equals(ext) && !"jpeg".equals(ext) && !"svg".equals(ext)) {
                return null;
            }
            ZipEntry image = zip.getEntry(asset);
            if (image == null) {
                return null;
            }
            InputStream img = zip.getInputStream(image);
            try {
                bytes = readLimited(img, 8 * 1024 * 1024);
            } finally {
                img.close();
            }
        } finally {
            zip.close();
        }
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        Path dir = Paths.get(activityProperties.getHtmlOutputDir(), "scratch", "covers");
        Files.createDirectories(dir);
        String fileName = "p" + projectId + "." + ext;
        Files.write(dir.resolve(fileName), bytes);
        return "/lessons/generated/scratch/covers/" + fileName;
    }

    /** 空白舞台背景，不能当封面。 */
    private static final String BLANK_BACKDROP = "cd21514d0531fdffb22204e0ec5ed84a";

    private String pickOpeningAsset(JsonNode root) {
        JsonNode targets = root == null ? null : root.get("targets");
        if (targets == null || !targets.isArray()) {
            return null;
        }
        JsonNode stage = null;
        JsonNode frontSprite = null;
        for (JsonNode target : targets) {
            if (target.path("isStage").asBoolean(false)) {
                if (stage == null) {
                    stage = target;
                }
            } else if (target.path("visible").asBoolean(true)) {
                frontSprite = target;
            }
        }
        String spriteAsset = costumeAsset(frontSprite);
        if (StringUtils.hasText(spriteAsset)) {
            return spriteAsset;
        }
        String stageAsset = costumeAsset(stage);
        if (stageAsset != null && stageAsset.startsWith(BLANK_BACKDROP)) {
            return null;
        }
        return stageAsset;
    }

    private String costumeAsset(JsonNode target) {
        if (target == null) {
            return null;
        }
        JsonNode costumes = target.get("costumes");
        if (costumes == null || !costumes.isArray() || costumes.size() == 0) {
            return null;
        }
        int index = target.path("currentCostume").asInt(0);
        if (index < 0 || index >= costumes.size()) {
            index = 0;
        }
        JsonNode costume = costumes.get(index);
        String md5ext = costume.path("md5ext").asText("");
        if (!StringUtils.hasText(md5ext)) {
            String assetId = costume.path("assetId").asText("");
            String format = costume.path("dataFormat").asText("png");
            if (!StringUtils.hasText(assetId)) {
                return null;
            }
            md5ext = assetId + "." + format;
        }
        return md5ext.trim();
    }

    private byte[] readLimited(InputStream in, int max) throws IOException {
        byte[] buf = new byte[8192];
        int total = 0;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int n;
        while ((n = in.read(buf)) >= 0) {
            if (total + n > max) {
                return null;
            }
            out.write(buf, 0, n);
            total += n;
        }
        return out.toByteArray();
    }

    private Map<String, Object> onePublished(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM scratch_project WHERE id = ? AND status = ? AND published = 1",
                id, STATUS_PUBLISHED);
        if (rows.isEmpty()) {
            throw new BusinessException(404, "作品不存在或尚未发布");
        }
        return rows.get(0);
    }

    private Map<String, Object> oneAny(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM scratch_project WHERE id = ?", id);
        if (rows.isEmpty()) {
            throw new BusinessException(404, "作品不存在");
        }
        return rows.get(0);
    }

    private Map<String, Object> card(Map<String, Object> row, Long viewerId, boolean withPlay, String publicOrigin) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        long id = ((Number) row.get("id")).longValue();
        String sb3 = row.get("sb3_path") == null ? "" : String.valueOf(row.get("sb3_path"));
        String status = str(row.get("status"));
        m.put("id", id);
        m.put("title", row.get("title"));
        m.put("authorName", row.get("author_name"));
        m.put("className", row.get("class_name"));
        m.put("coverUrl", row.get("cover_url"));
        m.put("sb3Path", sb3);
        m.put("viewCount", intVal(row.get("view_count")));
        m.put("likeCount", intVal(row.get("like_count")));
        m.put("featured", intVal(row.get("featured")) == 1);
        m.put("status", status);
        m.put("statusLabel", statusLabel(status));
        m.put("rejectReason", row.get("reject_reason"));
        m.put("published", intVal(row.get("published")) == 1);
        m.put("createdAt", row.get("created_at"));
        m.put("updatedAt", row.get("updated_at"));
        if (viewerId != null) {
            Integer liked = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM scratch_project_like WHERE project_id = ? AND student_id = ?",
                    Integer.class, id, viewerId);
            m.put("liked", liked != null && liked > 0);
        } else {
            m.put("liked", false);
        }
        if (withPlay && sb3 != null && !sb3.isEmpty()) {
            // 一律走后端 API：iframe 内可带登录头；静态 /scratch-samples 易因文件权限被 nginx 403
            boolean published = STATUS_PUBLISHED.equals(status) && intVal(row.get("published")) == 1;
            String fetchSb3 = published
                    ? "/api/scratch/projects/" + id + "/sb3"
                    : "/api/scratch/teacher/projects/" + id + "/sb3";
            m.put("playUrl", "/scratch-player/index.html?sb3=" + encode(fetchSb3) + "&fit=1");
            m.put("sb3Url", fetchSb3);
            // 学生端不提供下载；教师审核页自行拼 teacher sb3 地址
            m.put("sb3StaticPath", sb3);
        }
        return m;
    }

    /** 已发布作品的磁盘路径；未发布或不存在则抛错 */
    public Path resolvePublishedSb3File(long id) {
        Map<String, Object> row = onePublished(id);
        return requireSb3File(row, "服务器上找不到该作品文件，请老师重新上传");
    }

    /** 教师查看任意状态作品文件（审核试玩） */
    public Path resolveAnySb3File(long id) {
        Map<String, Object> row = oneAny(id);
        return requireSb3File(row, "服务器上找不到该作品文件");
    }

    private Path requireSb3File(Map<String, Object> row, String missingMsg) {
        String sb3 = row.get("sb3_path") == null ? "" : String.valueOf(row.get("sb3_path")).trim();
        if (sb3.isEmpty()) {
            throw new BusinessException(404, "作品文件不存在");
        }
        Path file = resolveExistingFile(sb3);
        if (file == null) {
            throw new BusinessException(404, missingMsg);
        }
        return file;
    }

    /**
     * 解析作品磁盘路径：
     * - /lessons/generated/... → lesson-generated 卷
     * - /scratch-samples/... → 后端挂载的样例目录（或常见候选路径）
     */
    Path resolveExistingFile(String sb3Path) {
        if (sb3Path == null) {
            return null;
        }
        String sb3 = sb3Path.trim();
        if (sb3.isEmpty()) {
            return null;
        }
        if (sb3.startsWith("/lessons/generated/")) {
            Path file = Paths.get(activityProperties.getHtmlOutputDir(), sb3.substring("/lessons/generated/".length()));
            return Files.isRegularFile(file) ? file : null;
        }
        if (sb3.startsWith("/scratch-samples/")) {
            String relative = sb3.substring("/scratch-samples/".length());
            Path[] candidates = new Path[]{
                    Paths.get("/app/scratch-samples", relative),
                    Paths.get(activityProperties.getHtmlOutputDir(), "scratch-samples", relative),
                    Paths.get("frontend/public/scratch-samples", relative),
                    Paths.get("scratch-samples", relative)
            };
            for (Path file : candidates) {
                if (Files.isRegularFile(file)) {
                    return file;
                }
            }
            return null;
        }
        return null;
    }

    private String statusLabel(String status) {
        if (STATUS_PENDING.equals(status)) return "待审核";
        if (STATUS_PUBLISHED.equals(status)) return "已发布";
        if (STATUS_REJECTED.equals(status)) return "已退回";
        if (STATUS_WITHDRAWN.equals(status)) return "已撤回";
        return status == null ? "" : status;
    }

    private String encode(String s) {
        try {
            return java.net.URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private Long studentId(SysUser viewer) {
        return viewer != null && "STUDENT".equals(viewer.getRole()) ? viewer.getId() : null;
    }

    private String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private int intVal(Object v) {
        if (v == null) {
            return 0;
        }
        return ((Number) v).intValue();
    }
}
