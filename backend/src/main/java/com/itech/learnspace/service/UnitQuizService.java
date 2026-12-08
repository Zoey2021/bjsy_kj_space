package com.itech.learnspace.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itech.learnspace.entity.CourseLesson;
import com.itech.learnspace.entity.CourseTask;
import com.itech.learnspace.entity.LearnProgress;
import com.itech.learnspace.entity.SysClass;
import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.entity.UnitQuizSubmission;
import com.itech.learnspace.exception.BusinessException;
import com.itech.learnspace.repository.CourseLessonRepository;
import com.itech.learnspace.repository.CourseTaskRepository;
import com.itech.learnspace.repository.LearnProgressRepository;
import com.itech.learnspace.repository.SysClassRepository;
import com.itech.learnspace.repository.SysUserRepository;
import com.itech.learnspace.repository.UnitQuizSubmissionRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class UnitQuizService {

    private final JdbcTemplate jdbcTemplate;
    private final UnitQuizSubmissionRepository submissionRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseTaskRepository taskRepository;
    private final SysClassRepository classRepository;
    private final SysUserRepository userRepository;
    private final LearnProgressRepository progressRepository;
    private final DashboardService dashboardService;
    private final ObjectMapper objectMapper;

    public UnitQuizService(JdbcTemplate jdbcTemplate,
                           UnitQuizSubmissionRepository submissionRepository,
                           CourseLessonRepository lessonRepository,
                           CourseTaskRepository taskRepository,
                           SysClassRepository classRepository,
                           SysUserRepository userRepository,
                           LearnProgressRepository progressRepository,
                           DashboardService dashboardService,
                           ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.submissionRepository = submissionRepository;
        this.lessonRepository = lessonRepository;
        this.taskRepository = taskRepository;
        this.classRepository = classRepository;
        this.userRepository = userRepository;
        this.progressRepository = progressRepository;
        this.dashboardService = dashboardService;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void ensureSchema() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS unit_quiz_submission ("
                + "id BIGINT NOT NULL AUTO_INCREMENT,"
                + "lesson_id BIGINT NOT NULL,"
                + "quiz_key VARCHAR(64) NULL,"
                + "student_id BIGINT NOT NULL,"
                + "class_id BIGINT NULL,"
                + "student_name VARCHAR(50) NOT NULL,"
                + "class_name VARCHAR(50) NULL,"
                + "student_no VARCHAR(20) NULL,"
                + "answers_json LONGTEXT NOT NULL,"
                + "status VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',"
                + "score INT NULL,"
                + "grade_level VARCHAR(4) NULL,"
                + "feedback TEXT NULL,"
                + "submitted_at DATETIME NULL,"
                + "graded_at DATETIME NULL,"
                + "graded_by BIGINT NULL,"
                + "updated_at DATETIME NULL,"
                + "PRIMARY KEY (id),"
                + "UNIQUE KEY uk_unit_quiz_lesson_student (lesson_id, student_id),"
                + "KEY idx_unit_quiz_lesson_class (lesson_id, class_id)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    }

    public Map<String, Object> studentBundle(Long lessonId, SysUser student) {
        ensureUnitQuizLesson(lessonId);
        JsonNode paper = loadPaper(lessonId);
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("lessonId", lessonId);
        out.put("title", text(paper, "title", "单元小测"));
        out.put("subtitle", text(paper, "subtitle", ""));
        out.put("intro", text(paper, "intro", ""));
        out.put("maxScore", paper.path("maxScore").asInt(100));
        out.put("sections", paper.path("sections"));
        out.put("questions", sanitizeQuestionsForStudent(paper.path("questions")));
        Optional<UnitQuizSubmission> mine =
                submissionRepository.findByLessonIdAndStudentId(lessonId, student.getId());
        if (mine.isPresent() && !"GRADED".equals(mine.get().getStatus())) {
            mine = Optional.of(ensureAutoGraded(mine.get()));
        }
        if (mine.isPresent() && "GRADED".equals(mine.get().getStatus())) {
            markUnitQuizLessonCompleted(student.getId(), lessonId);
        }
        out.put("mine", studentView(mine));
        return out;
    }

    /**
     * 学生端学习建议：仅批改后可看。返回本人错题/半对解析与个性化建议，不含总分。
     */
    public Map<String, Object> studentAdvice(Long lessonId, SysUser student) {
        ensureUnitQuizLesson(lessonId);
        UnitQuizSubmission row = submissionRepository.findByLessonIdAndStudentId(lessonId, student.getId())
                .orElseThrow(() -> new BusinessException("请先完成并提交单元小测"));
        row = ensureAutoGraded(row);
        if (!"GRADED".equals(row.getStatus())) {
            throw new BusinessException("批改完成后才能查看学习建议");
        }
        JsonNode paper = loadPaper(lessonId);
        @SuppressWarnings("unchecked")
        Map<String, Object> answers = (Map<String, Object>) parseAnswers(row.getAnswersJson());
        Map<String, Object> scored = scoreAnswers(paper, answers);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> detail = (List<Map<String, Object>>) scored.get("detail");
        if (detail == null) {
            detail = new ArrayList<Map<String, Object>>();
        }

        Map<Integer, String> domainByNo = resolveDomainByNo(paper);
        Map<String, Integer> domainWrong = new LinkedHashMap<String, Integer>();
        Map<String, Integer> domainTotal = new LinkedHashMap<String, Integer>();
        for (String d : new String[]{"A", "B", "C", "D", "E", "F"}) {
            domainWrong.put(d, 0);
            domainTotal.put(d, 0);
        }

        JsonNode tipRoot = paper.path("studentTips");
        List<Map<String, Object>> wrongItems = new ArrayList<Map<String, Object>>();
        List<Map<String, Object>> halfItems = new ArrayList<Map<String, Object>>();
        int fullCount = 0;
        for (Map<String, Object> item : detail) {
            int got = item.get("score") instanceof Number ? ((Number) item.get("score")).intValue() : 0;
            int max = item.get("maxScore") instanceof Number ? ((Number) item.get("maxScore")).intValue() : 0;
            int no = item.get("no") instanceof Number ? ((Number) item.get("no")).intValue() : 0;
            String domain = domainByNo.get(no);
            if (domain != null) {
                domainTotal.put(domain, domainTotal.get(domain) + 1);
                if (got < max) {
                    domainWrong.put(domain, domainWrong.get(domain) + 1);
                }
            }
            if (max > 0 && got >= max) {
                fullCount++;
                continue;
            }
            String tipId = String.valueOf(item.get("id"));
            JsonNode tip = tipRoot.path(tipId);
            Map<String, Object> rowItem = new LinkedHashMap<String, Object>();
            rowItem.put("id", tipId);
            rowItem.put("no", no);
            rowItem.put("label", item.get("label"));
            rowItem.put("stem", findStem(paper, tipId, no));
            rowItem.put("type", item.get("type"));
            rowItem.put("student", formatAnswerDisplay(item.get("student")));
            rowItem.put("answer", formatAnswerDisplay(item.get("answer")));
            rowItem.put("options", findQuestionOptions(paper, tipId, no));
            rowItem.put("correct", false);
            rowItem.put("partial", got > 0 && got < max);
            rowItem.put("explain", text(tip, "explain", defaultExplain(tipId, no)));
            rowItem.put("advice", text(tip, "advice", defaultAdvice(domain)));
            rowItem.put("domain", domain);
            if (got > 0 && got < max) {
                halfItems.add(rowItem);
            } else {
                wrongItems.add(rowItem);
            }
        }

        List<Map<String, Object>> weakDomains = new ArrayList<Map<String, Object>>();
        JsonNode domainTips = paper.path("domainTips");
        for (String d : new String[]{"A", "B", "C", "D", "E", "F"}) {
            int total = domainTotal.get(d);
            int wrong = domainWrong.get(d);
            if (total == 0 || wrong == 0) {
                continue;
            }
            // 错一半以上视为薄弱域
            if (wrong * 2 >= total) {
                JsonNode tip = domainTips.path(d);
                Map<String, Object> dom = new LinkedHashMap<String, Object>();
                dom.put("id", d);
                dom.put("name", text(tip, "name", defaultDomainName(d)));
                dom.put("wrong", wrong);
                dom.put("total", total);
                dom.put("advice", text(tip, "advice", defaultAdvice(d)));
                weakDomains.add(dom);
            }
        }

        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("lessonId", lessonId);
        out.put("title", text(paper, "title", "单元小测"));
        out.put("gradeLevel", row.getGradeLevel());
        out.put("feedback", row.getFeedback());
        out.put("itemCount", detail.size());
        out.put("fullCount", fullCount);
        out.put("wrongCount", wrongItems.size());
        out.put("halfCount", halfItems.size());
        out.put("wrongItems", wrongItems);
        out.put("halfItems", halfItems);
        out.put("weakDomains", weakDomains);
        out.put("summary", buildAdviceSummary(row.getGradeLevel(), wrongItems.size(), halfItems.size(), weakDomains));
        // 不返回 score
        return out;
    }

    @Transactional
    public Map<String, Object> submit(Long lessonId, SysUser student, Map<String, Object> body) {
        ensureUnitQuizLesson(lessonId);
        if (student.getClassId() == null) {
            throw new BusinessException("当前账号未绑定班级，无法提交");
        }
        JsonNode paper = loadPaper(lessonId);
        Optional<UnitQuizSubmission> existing =
                submissionRepository.findByLessonIdAndStudentId(lessonId, student.getId());
        if (existing.isPresent() && "GRADED".equals(existing.get().getStatus())) {
            throw new BusinessException("已批改，不可再修改作答");
        }

        Map<String, Object> payload = extractAnswers(body);
        validateRequired(paper, payload);

        String className = classRepository.findById(student.getClassId())
                .map(SysClass::getName)
                .orElse("");
        String studentNo = PretestG4Service.parseStudentNo(student.getUsername());

        UnitQuizSubmission row = existing.orElseGet(UnitQuizSubmission::new);
        row.setLessonId(lessonId);
        row.setQuizKey(text(paper, "quizKey", "unit-quiz"));
        row.setStudentId(student.getId());
        row.setClassId(student.getClassId());
        row.setStudentName(student.getRealName());
        row.setClassName(className);
        row.setStudentNo(studentNo);
        try {
            row.setAnswersJson(objectMapper.writeValueAsString(payload));
        } catch (Exception e) {
            throw new BusinessException("作答数据无法保存");
        }
        row.setSubmittedAt(LocalDateTime.now());
        // 提交即自动批改：按参考答案计分并给出等级（教师仍可事后改分）
        applyAutoGrade(row, paper, payload);
        submissionRepository.save(row);
        return studentView(Optional.of(row));
    }

    /** 将尚未批改的提交按参考答案自动打分（兼容旧数据）。 */
    @Transactional
    public UnitQuizSubmission ensureAutoGraded(UnitQuizSubmission row) {
        if (row == null) {
            return null;
        }
        if ("GRADED".equals(row.getStatus()) && row.getScore() != null && row.getGradeLevel() != null) {
            return row;
        }
        JsonNode paper = loadPaper(row.getLessonId());
        @SuppressWarnings("unchecked")
        Map<String, Object> answers = (Map<String, Object>) parseAnswers(row.getAnswersJson());
        applyAutoGrade(row, paper, answers);
        return submissionRepository.save(row);
    }

    private void applyAutoGrade(UnitQuizSubmission row, JsonNode paper, Map<String, Object> answers) {
        Map<String, Object> scored = scoreAnswers(paper, answers);
        int score = 0;
        Object suggested = scored.get("suggestedScore");
        if (suggested instanceof Number) {
            score = ((Number) suggested).intValue();
        }
        GradeResult gr = resolveGrade(score, paper);
        row.setScore(score);
        row.setGradeLevel(gr.level);
        row.setFeedback(gr.feedback);
        row.setStatus("GRADED");
        row.setGradedAt(LocalDateTime.now());
        // null = 系统自动批改
        row.setGradedBy(null);
        markUnitQuizLessonCompleted(row.getStudentId(), row.getLessonId());
    }

    /** 单元小测批改完成后，同步课时进度为已完成，便于目录出现「学习建议」。 */
    private void markUnitQuizLessonCompleted(Long studentId, Long lessonId) {
        if (studentId == null || lessonId == null) {
            return;
        }
        LearnProgress progress = progressRepository.findByStudentIdAndLessonId(studentId, lessonId).orElse(null);
        if (progress == null) {
            progress = new LearnProgress();
            progress.setStudentId(studentId);
            progress.setLessonId(lessonId);
            progress.setStudySeconds(0);
        }
        progress.setStatus("COMPLETED");
        progress.setProgressPercent(100);
        progress.setLastVisitAt(LocalDateTime.now());
        if (progress.getCompletedAt() == null) {
            progress.setCompletedAt(LocalDateTime.now());
        }
        try {
            progressRepository.save(progress);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            progressRepository.findByStudentIdAndLessonId(studentId, lessonId).ifPresent(existing -> {
                existing.setStatus("COMPLETED");
                existing.setProgressPercent(100);
                existing.setLastVisitAt(LocalDateTime.now());
                if (existing.getCompletedAt() == null) {
                    existing.setCompletedAt(LocalDateTime.now());
                }
                progressRepository.save(existing);
            });
        }
    }

    public Map<String, Object> teacherOverview(Long lessonId, Long classId, Long teacherId, String role) {
        ensureUnitQuizLesson(lessonId);
        if (!"ADMIN".equals(role)) {
            dashboardService.checkTeacherOwnsClass(teacherId, classId);
        }
        SysClass cls = classRepository.findById(classId)
                .orElseThrow(() -> new BusinessException("班级不存在"));
        JsonNode paper = loadPaper(lessonId);
        List<SysUser> students = userRepository.findByClassIdAndRoleAndStatus(classId, "STUDENT", 1);
        List<UnitQuizSubmission> rows =
                submissionRepository.findByLessonIdAndClassIdOrderBySubmittedAtDesc(lessonId, classId);
        Map<Long, UnitQuizSubmission> byStudent = new HashMap<Long, UnitQuizSubmission>();
        for (UnitQuizSubmission row : rows) {
            byStudent.put(row.getStudentId(), row);
        }

        int submitted = 0;
        int graded = 0;
        Map<String, Integer> levelCount = new LinkedHashMap<String, Integer>();
        levelCount.put("A", 0);
        levelCount.put("B", 0);
        levelCount.put("C", 0);
        levelCount.put("D", 0);

        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        for (SysUser s : students) {
            UnitQuizSubmission row = byStudent.get(s.getId());
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("studentId", s.getId());
            item.put("realName", s.getRealName());
            item.put("username", s.getUsername());
            item.put("studentNo", PretestG4Service.parseStudentNo(s.getUsername()));
            item.put("className", cls.getName());
            if (row == null) {
                item.put("submitted", false);
                item.put("graded", false);
                item.put("status", "NOT_SUBMITTED");
            } else {
                if (!"GRADED".equals(row.getStatus()) || row.getScore() == null) {
                    row = ensureAutoGraded(row);
                    byStudent.put(s.getId(), row);
                }
                submitted++;
                boolean isGraded = "GRADED".equals(row.getStatus());
                if (isGraded) {
                    graded++;
                    String lv = row.getGradeLevel();
                    if (lv != null && levelCount.containsKey(lv)) {
                        levelCount.put(lv, levelCount.get(lv) + 1);
                    }
                }
                item.put("submitted", true);
                item.put("graded", isGraded);
                item.put("status", row.getStatus());
                item.put("score", row.getScore());
                item.put("gradeLevel", row.getGradeLevel());
                item.put("feedback", row.getFeedback());
                item.put("submittedAt", row.getSubmittedAt());
                item.put("gradedAt", row.getGradedAt());
                item.put("answers", parseAnswers(row.getAnswersJson()));
            }
            list.add(item);
        }

        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("lessonId", lessonId);
        out.put("title", text(paper, "title", "单元小测"));
        out.put("subtitle", text(paper, "subtitle", ""));
        out.put("maxScore", paper.path("maxScore").asInt(100));
        out.put("sections", paper.path("sections"));
        out.put("questions", paper.path("questions"));
        out.put("paperHtmlTeacher", text(paper, "paperHtmlTeacher", ""));
        out.put("classId", classId);
        out.put("className", cls.getName());
        out.put("totalStudents", students.size());
        out.put("submittedCount", submitted);
        out.put("gradedCount", graded);
        out.put("levelCount", levelCount);
        out.put("students", list);
        return out;
    }

    /** 教师端：按参考答案自动计分（填空可再人工微调） */
    public Map<String, Object> autoScore(Long lessonId, Long studentId, Long teacherId, String role) {
        ensureUnitQuizLesson(lessonId);
        UnitQuizSubmission row = submissionRepository.findByLessonIdAndStudentId(lessonId, studentId)
                .orElseThrow(() -> new BusinessException("该学生尚未提交"));
        if (row.getClassId() != null && !"ADMIN".equals(role)) {
            dashboardService.checkTeacherOwnsClass(teacherId, row.getClassId());
        }
        JsonNode paper = loadPaper(lessonId);
        @SuppressWarnings("unchecked")
        Map<String, Object> answers = (Map<String, Object>) parseAnswers(row.getAnswersJson());
        return scoreAnswers(paper, answers);
    }

    @Transactional
    public Map<String, Object> grade(Long lessonId, Long teacherId, String role, Map<String, Object> body) {
        ensureUnitQuizLesson(lessonId);
        if (body == null) {
            throw new BusinessException("缺少批改数据");
        }
        Long studentId = toLong(body.get("studentId"));
        if (studentId == null) {
            throw new BusinessException("缺少学生 ID");
        }
        Integer score = toInt(body.get("score"));
        if (score == null) {
            throw new BusinessException("请填写分数");
        }
        int maxScore = loadPaper(lessonId).path("maxScore").asInt(100);
        if (score < 0 || score > maxScore) {
            throw new BusinessException("分数须在 0～" + maxScore + " 之间");
        }

        UnitQuizSubmission row = submissionRepository.findByLessonIdAndStudentId(lessonId, studentId)
                .orElseThrow(() -> new BusinessException("该学生尚未提交"));
        if (row.getClassId() != null && !"ADMIN".equals(role)) {
            dashboardService.checkTeacherOwnsClass(teacherId, row.getClassId());
        }

        GradeResult gr = resolveGrade(score, loadPaper(lessonId));
        row.setScore(score);
        row.setGradeLevel(gr.level);
        row.setFeedback(gr.feedback);
        row.setStatus("GRADED");
        row.setGradedAt(LocalDateTime.now());
        row.setGradedBy(teacherId);
        submissionRepository.save(row);
        markUnitQuizLessonCompleted(studentId, lessonId);

        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("studentId", studentId);
        out.put("score", score);
        out.put("gradeLevel", gr.level);
        out.put("feedback", gr.feedback);
        out.put("status", "GRADED");
        out.put("gradedAt", row.getGradedAt());
        return out;
    }

    public static GradeResult resolveGrade(int score, JsonNode paper) {
        JsonNode rules = paper.path("gradeRules");
        if (rules.isObject() && rules.has("A")) {
            if (score >= rules.path("A").path("min").asInt(80)) {
                return new GradeResult("A", text(rules.path("A"), "feedback", "本单元学的很好！继续保持"));
            }
            if (score >= rules.path("B").path("min").asInt(60)) {
                return new GradeResult("B", text(rules.path("B"), "feedback",
                        "本单元学的还行！但是还需要查缺补漏，有问题多问问张老师噢！"));
            }
            if (score >= rules.path("C").path("min").asInt(40)) {
                return new GradeResult("C", text(rules.path("C"), "feedback",
                        "本单元学起来是不是感觉很困难！多找张老师聊一聊吧！"));
            }
            return new GradeResult("D", text(rules.path("D"), "feedback", "你是不是没有好好学？"));
        }
        if (score >= 80) {
            return new GradeResult("A", "本单元学的很好！继续保持");
        }
        if (score >= 60) {
            return new GradeResult("B", "本单元学的还行！但是还需要查缺补漏，有问题多问问张老师噢！");
        }
        if (score >= 40) {
            return new GradeResult("C", "本单元学起来是不是感觉很困难！多找张老师聊一聊吧！");
        }
        return new GradeResult("D", "你是不是没有好好学？");
    }

    public boolean isUnitQuizLesson(Long lessonId) {
        CourseLesson lesson = lessonRepository.findById(lessonId).orElse(null);
        if (lesson != null && lesson.getTitle() != null && lesson.getTitle().contains("单元小测")) {
            return true;
        }
        for (CourseTask t : taskRepository.findByLessonIdOrderBySortOrderAsc(lessonId)) {
            if (t.getConfigJson() != null && t.getConfigJson().contains("\"layout\"")
                    && t.getConfigJson().contains("unit_quiz")) {
                return true;
            }
        }
        return false;
    }

    private void ensureUnitQuizLesson(Long lessonId) {
        if (!isUnitQuizLesson(lessonId)) {
            throw new BusinessException("该课时不是单元小测");
        }
    }

    private JsonNode loadPaper(Long lessonId) {
        for (CourseTask t : taskRepository.findByLessonIdOrderBySortOrderAsc(lessonId)) {
            if ("EXTERNAL".equals(t.getTaskType()) && t.getConfigJson() != null
                    && t.getConfigJson().contains("unit_quiz")) {
                try {
                    return objectMapper.readTree(t.getConfigJson());
                } catch (Exception ignored) {
                    // fall through
                }
            }
        }
        try {
            ClassPathResource res = new ClassPathResource("seed/g6-up-unit1-quiz.json");
            String json = StreamUtils.copyToString(res.getInputStream(), StandardCharsets.UTF_8);
            return objectMapper.readTree(json);
        } catch (Exception e) {
            throw new BusinessException("单元小测试卷配置缺失");
        }
    }

    private Map<String, Object> studentView(Optional<UnitQuizSubmission> opt) {
        Map<String, Object> mine = new LinkedHashMap<String, Object>();
        if (!opt.isPresent()) {
            mine.put("submitted", false);
            mine.put("graded", false);
            mine.put("status", "NOT_SUBMITTED");
            return mine;
        }
        UnitQuizSubmission row = opt.get();
        boolean graded = "GRADED".equals(row.getStatus());
        mine.put("submitted", true);
        mine.put("graded", graded);
        mine.put("status", row.getStatus());
        mine.put("submittedAt", row.getSubmittedAt());
        mine.put("answers", parseAnswers(row.getAnswersJson()));
        if (graded) {
            // 学生端只返回等级与评语，不返回分数；可查看个性化学习建议
            mine.put("gradeLevel", row.getGradeLevel());
            mine.put("feedback", row.getFeedback());
            mine.put("gradedAt", row.getGradedAt());
            mine.put("hasAdvice", true);
        } else {
            mine.put("hasAdvice", false);
        }
        return mine;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractAnswers(Map<String, Object> body) {
        if (body == null) {
            return new LinkedHashMap<String, Object>();
        }
        Object answers = body.get("answers");
        if (answers instanceof Map) {
            return new LinkedHashMap<String, Object>((Map<String, Object>) answers);
        }
        Map<String, Object> copy = new LinkedHashMap<String, Object>(body);
        copy.remove("answers");
        return copy;
    }

    private void validateRequired(JsonNode paper, Map<String, Object> payload) {
        JsonNode questions = paper.path("questions");
        if (!questions.isArray()) {
            return;
        }
        for (JsonNode q : questions) {
            if (!q.path("required").asBoolean(false)) {
                continue;
            }
            String type = q.path("type").asText("single");
            String id = q.path("id").asText("");
            String stem = q.path("stem").asText(id);
            if ("fill_group".equals(type)) {
                for (JsonNode blank : q.path("blanks")) {
                    String bid = blank.path("id").asText("");
                    Object val = payload.get(bid);
                    if (val == null || String.valueOf(val).trim().isEmpty()) {
                        throw new BusinessException("请完成填空：" + blank.path("label").asText(stem));
                    }
                }
                continue;
            }
            Object val = payload.get(id);
            if ("multi".equals(type)) {
                if (!(val instanceof List) || ((List<?>) val).isEmpty()) {
                    throw new BusinessException("请完成多选题第 " + q.path("no").asInt(0) + " 题");
                }
                continue;
            }
            if (val == null || String.valueOf(val).trim().isEmpty()) {
                throw new BusinessException("请完成第 " + q.path("no").asInt(0) + " 题");
            }
        }
    }

    private Object sanitizeQuestionsForStudent(JsonNode questions) {
        if (!questions.isArray()) {
            return questions;
        }
        try {
            com.fasterxml.jackson.databind.node.ArrayNode arr = objectMapper.createArrayNode();
            for (JsonNode q : questions) {
                com.fasterxml.jackson.databind.node.ObjectNode copy =
                        (com.fasterxml.jackson.databind.node.ObjectNode) q.deepCopy();
                copy.remove("answer");
                copy.remove("accept");
                copy.remove("halfAccept");
                if (copy.has("blanks") && copy.get("blanks").isArray()) {
                    for (JsonNode blank : copy.get("blanks")) {
                        if (blank instanceof com.fasterxml.jackson.databind.node.ObjectNode) {
                            com.fasterxml.jackson.databind.node.ObjectNode b =
                                    (com.fasterxml.jackson.databind.node.ObjectNode) blank;
                            b.remove("answer");
                            b.remove("accept");
                            b.remove("halfAccept");
                        }
                    }
                }
                arr.add(copy);
            }
            return arr;
        } catch (Exception e) {
            return questions;
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> scoreAnswers(JsonNode paper, Map<String, Object> answers) {
        if (answers == null) {
            answers = new LinkedHashMap<String, Object>();
        }
        int total = 0;
        int max = 0;
        List<Map<String, Object>> detail = new ArrayList<Map<String, Object>>();
        for (JsonNode q : paper.path("questions")) {
            String type = q.path("type").asText("single");
            if ("fill_group".equals(type)) {
                for (JsonNode blank : q.path("blanks")) {
                    int blankMax = blank.path("score").asInt(4);
                    max += blankMax;
                    String bid = blank.path("id").asText("");
                    String raw = answers.get(bid) == null ? "" : String.valueOf(answers.get(bid)).trim();
                    int got = scoreFillBlank(blank, raw);
                    total += got;
                    Map<String, Object> item = new LinkedHashMap<String, Object>();
                    item.put("id", bid);
                    item.put("questionId", q.path("id").asText(""));
                    item.put("no", q.path("no").asInt(0));
                    item.put("label", blank.path("label").asText(""));
                    item.put("type", "fill");
                    item.put("student", raw);
                    item.put("answer", blank.path("answer").asText(""));
                    item.put("score", got);
                    item.put("maxScore", blankMax);
                    detail.add(item);
                }
                continue;
            }
            int qMax = q.path("score").asInt(4);
            max += qMax;
            String id = q.path("id").asText("");
            int got;
            Object studentAns = answers.get(id);
            if ("multi".equals(type)) {
                got = scoreMulti(q, studentAns);
            } else {
                got = scoreSingle(q, studentAns);
            }
            total += got;
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("id", id);
            item.put("questionId", id);
            item.put("no", q.path("no").asInt(0));
            item.put("type", type);
            item.put("student", studentAns);
            item.put("answer", "multi".equals(type) ? q.path("answer") : q.path("answer").asText(""));
            item.put("score", got);
            item.put("maxScore", qMax);
            detail.add(item);
        }
        Object unsure = answers.get("unsure");
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("suggestedScore", total);
        out.put("maxScore", max > 0 ? max : paper.path("maxScore").asInt(100));
        out.put("detail", detail);
        out.put("unsure", unsure);
        return out;
    }

    private int scoreSingle(JsonNode q, Object studentAns) {
        String expect = q.path("answer").asText("");
        String got = studentAns == null ? "" : String.valueOf(studentAns).trim().toUpperCase();
        if (!got.isEmpty() && got.equalsIgnoreCase(expect)) {
            return q.path("score").asInt(4);
        }
        return 0;
    }

    private int scoreMulti(JsonNode q, Object studentAns) {
        List<String> expect = new ArrayList<String>();
        for (JsonNode n : q.path("answer")) {
            expect.add(n.asText().toUpperCase());
        }
        java.util.Collections.sort(expect);
        List<String> got = new ArrayList<String>();
        if (studentAns instanceof List) {
            for (Object o : (List<?>) studentAns) {
                if (o != null && !String.valueOf(o).trim().isEmpty()) {
                    got.add(String.valueOf(o).trim().toUpperCase());
                }
            }
        } else if (studentAns != null) {
            String s = String.valueOf(studentAns).replace(",", "").replace(" ", "").toUpperCase();
            for (int i = 0; i < s.length(); i++) {
                got.add(String.valueOf(s.charAt(i)));
            }
        }
        java.util.Collections.sort(got);
        if (got.isEmpty()) {
            return 0;
        }
        if (got.equals(expect)) {
            return q.path("score").asInt(4);
        }
        // 漏选：所选全部正确且为期望子集
        if (expect.containsAll(got)) {
            return q.path("partialScore").asInt(2);
        }
        return 0;
    }

    private int scoreFillBlank(JsonNode blank, String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return 0;
        }
        String norm = normalizeFill(raw);
        int full = blank.path("score").asInt(4);
        String answer = blank.path("answer").asText("");
        if (!answer.isEmpty() && normalizeFill(answer).equals(norm)) {
            return full;
        }
        for (JsonNode a : blank.path("accept")) {
            String acc = normalizeFill(a.asText());
            if (!acc.isEmpty() && (acc.equals(norm) || norm.contains(acc))) {
                return full;
            }
        }
        // 关键词组合：如同时提到「投票+作品」或「投票+内容」即满分
        for (JsonNode group : blank.path("acceptAllOf")) {
            if (!group.isArray() || group.size() == 0) {
                continue;
            }
            boolean all = true;
            for (JsonNode part : group) {
                String p = normalizeFill(part.asText());
                if (p.isEmpty() || !norm.contains(p)) {
                    all = false;
                    break;
                }
            }
            if (all) {
                return full;
            }
        }
        // 半对：如 19(1) 写 ≠ 给 2 分
        for (JsonNode a : blank.path("halfAccept")) {
            String h = normalizeFill(a.asText());
            if (!h.isEmpty() && (norm.equals(h) || norm.contains(h) || h.contains(norm))) {
                return Math.max(1, full / 2);
            }
        }
        return 0;
    }

    private static String normalizeFill(String s) {
        if (s == null) {
            return "";
        }
        return s.trim()
                .replace(" ", "")
                .replace("　", "")
                .replace("\"", "")
                .replace("'", "")
                .replace("（", "(")
                .replace("）", ")")
                .replace("的", "")
                .toLowerCase();
    }

    /**
     * 按最新试卷规则整卷重判已提交答卷（幂等）。用于放宽填空采分点后回补分数与等级。
     * @return [touched, raised]
     */
    @Transactional
    public int[] rescoreAllSubmissions(Long lessonId) {
        ensureUnitQuizLesson(lessonId);
        JsonNode paper = loadPaper(lessonId);
        int maxScore = paper.path("maxScore").asInt(100);
        List<UnitQuizSubmission> rows = submissionRepository.findByLessonIdOrderBySubmittedAtDesc(lessonId);
        int touched = 0;
        int raised = 0;
        for (UnitQuizSubmission row : rows) {
            if (row.getAnswersJson() == null || row.getAnswersJson().isEmpty()) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> answers = (Map<String, Object>) parseAnswers(row.getAnswersJson());
            Map<String, Object> scored = scoreAnswers(paper, answers);
            int newScore = 0;
            Object suggested = scored.get("suggestedScore");
            if (suggested instanceof Number) {
                newScore = ((Number) suggested).intValue();
            }
            if (newScore > maxScore) {
                newScore = maxScore;
            }
            Integer oldScore = row.getScore();
            GradeResult gr = resolveGrade(newScore, paper);
            boolean changed = oldScore == null
                    || oldScore.intValue() != newScore
                    || row.getGradeLevel() == null
                    || !gr.level.equals(row.getGradeLevel())
                    || !"GRADED".equals(row.getStatus());
            if (!changed) {
                continue;
            }
            if (oldScore != null && newScore > oldScore) {
                raised++;
            }
            row.setScore(newScore);
            row.setGradeLevel(gr.level);
            row.setFeedback(gr.feedback);
            row.setStatus("GRADED");
            row.setGradedAt(LocalDateTime.now());
            // 保持系统自动批改标记；若老师曾手改总分，仍以最新规则整卷为准回写
            if (row.getGradedBy() == null) {
                row.setGradedBy(null);
            }
            submissionRepository.save(row);
            touched++;
        }
        return new int[]{touched, raised};
    }

    private Object parseAnswers(String json) {
        if (json == null || json.isEmpty()) {
            return new LinkedHashMap<String, Object>();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            return new LinkedHashMap<String, Object>();
        }
    }

    /** 优先读试卷 domainMap / 题目 domain，否则回退六年级第一单元默认映射。 */
    private static Map<Integer, String> resolveDomainByNo(JsonNode paper) {
        Map<Integer, String> m = new HashMap<Integer, String>();
        if (paper != null) {
            JsonNode map = paper.path("domainMap");
            if (map != null && map.isObject()) {
                java.util.Iterator<java.util.Map.Entry<String, JsonNode>> it = map.fields();
                while (it.hasNext()) {
                    java.util.Map.Entry<String, JsonNode> e = it.next();
                    try {
                        m.put(Integer.parseInt(e.getKey()), e.getValue().asText(""));
                    } catch (Exception ignored) {
                    }
                }
            }
            if (m.isEmpty()) {
                for (JsonNode q : paper.path("questions")) {
                    int no = q.path("no").asInt(0);
                    String domain = q.path("domain").asText("");
                    if (no > 0 && !domain.isEmpty()) {
                        m.put(no, domain);
                    }
                }
            }
        }
        if (!m.isEmpty()) {
            return m;
        }
        return defaultDomainByNo();
    }

    private static Map<Integer, String> defaultDomainByNo() {
        Map<Integer, String> m = new HashMap<Integer, String>();
        m.put(1, "A");
        m.put(2, "A");
        m.put(3, "B");
        m.put(4, "B");
        m.put(14, "B");
        m.put(5, "C");
        m.put(6, "C");
        m.put(12, "C");
        m.put(17, "C");
        m.put(19, "C");
        m.put(7, "D");
        m.put(8, "D");
        m.put(11, "D");
        m.put(16, "D");
        m.put(9, "E");
        m.put(13, "E");
        m.put(18, "E");
        m.put(10, "F");
        m.put(15, "F");
        return m;
    }

    private static String defaultDomainName(String d) {
        if ("A".equals(d)) {
            return "问题解决过程 / 算法与程序";
        }
        if ("B".equals(d)) {
            return "抽象与建模";
        }
        if ("C".equals(d)) {
            return "算法设计与控制结构";
        }
        if ("D".equals(d)) {
            return "Python 语法与程序阅读";
        }
        if ("E".equals(d)) {
            return "执行、调试与错误分类";
        }
        if ("F".equals(d)) {
            return "AI 辅助与多组验证";
        }
        return d;
    }

    private static String defaultAdvice(String domain) {
        if (domain == null) {
            return "把错题对应的教材例程再读一遍，改一行、跑一遍，有疑问找张老师。";
        }
        if ("A".equals(domain)) {
            return "建议重看问题解决四步，并能说出算法与程序的区别。";
        }
        if ("B".equals(domain)) {
            return "练习从问题里找出要用变量表示的量，分清已知和未知。";
        }
        if ("C".equals(domain)) {
            return "重点练循环条件与变量更新，对照投票/猜数/鸡兔程序改一行再运行。";
        }
        if ("D".equals(domain)) {
            return "加强读代码：== 与 =、input 与 int、大小写、缩进与冒号。";
        }
        if ("E".equals(domain)) {
            return "报错时先分录入/语法/逻辑三类，再对症修改。";
        }
        if ("F".equals(domain)) {
            return "AI 代码要读懂，并用多组数据验证后再使用。";
        }
        return "把错题对应的教材例程再读一遍，有疑问找张老师。";
    }

    private static String defaultExplain(String tipId, int no) {
        return "请对照参考答案与教材程序，想一想自己错在哪一步。";
    }

    private String findStem(JsonNode paper, String tipId, int no) {
        JsonNode q = findQuestionNode(paper, tipId, no);
        return q == null ? "" : q.path("stem").asText("");
    }

    /** 学习建议页展示选项原文（单选/多选）；填空题返回空列表。 */
    private List<Map<String, Object>> findQuestionOptions(JsonNode paper, String tipId, int no) {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        JsonNode q = findQuestionNode(paper, tipId, no);
        if (q == null) {
            return out;
        }
        String type = q.path("type").asText("");
        if (!"single".equals(type) && !"multi".equals(type) && !"choice".equals(type)) {
            return out;
        }
        for (JsonNode opt : q.path("options")) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("value", opt.path("value").asText(""));
            row.put("label", opt.path("label").asText(""));
            out.add(row);
        }
        return out;
    }

    private JsonNode findQuestionNode(JsonNode paper, String tipId, int no) {
        for (JsonNode q : paper.path("questions")) {
            if (q.path("id").asText("").equals(tipId) || q.path("no").asInt(0) == no) {
                if ("fill_group".equals(q.path("type").asText(""))) {
                    for (JsonNode b : q.path("blanks")) {
                        if (tipId.equals(b.path("id").asText(""))) {
                            return q;
                        }
                    }
                    if (q.path("id").asText("").equals(tipId) || q.path("no").asInt(0) == no) {
                        return q;
                    }
                } else {
                    return q;
                }
            }
            if ("fill_group".equals(q.path("type").asText(""))) {
                for (JsonNode b : q.path("blanks")) {
                    if (tipId.equals(b.path("id").asText(""))) {
                        return q;
                    }
                }
            }
        }
        return null;
    }

    private static Object formatAnswerDisplay(Object ans) {
        if (ans == null) {
            return "（未作答）";
        }
        if (ans instanceof List) {
            List<?> list = (List<?>) ans;
            if (list.isEmpty()) {
                return "（未作答）";
            }
            StringBuilder sb = new StringBuilder();
            for (Object o : list) {
                if (sb.length() > 0) {
                    sb.append("、");
                }
                sb.append(String.valueOf(o));
            }
            return sb.toString();
        }
        if (ans instanceof JsonNode) {
            JsonNode n = (JsonNode) ans;
            if (n.isArray()) {
                StringBuilder sb = new StringBuilder();
                for (JsonNode x : n) {
                    if (sb.length() > 0) {
                        sb.append("、");
                    }
                    sb.append(x.asText());
                }
                return sb.length() == 0 ? "（未作答）" : sb.toString();
            }
            String s = n.asText("");
            return s.isEmpty() ? "（未作答）" : s;
        }
        String s = String.valueOf(ans).trim();
        return s.isEmpty() ? "（未作答）" : s;
    }

    private static String buildAdviceSummary(String level, int wrong, int half,
                                             List<Map<String, Object>> weakDomains) {
        StringBuilder sb = new StringBuilder();
        if (wrong == 0 && half == 0) {
            sb.append("本卷作答很扎实，继续保持！可以把教材程序再独立默写一遍巩固。");
            return sb.toString();
        }
        sb.append("根据你的作答，整理了 ");
        sb.append(wrong);
        sb.append(" 道需订正的题");
        if (half > 0) {
            sb.append("、");
            sb.append(half);
            sb.append(" 道部分正确的题");
        }
        sb.append("。");
        if (!weakDomains.isEmpty()) {
            sb.append(" 优先加强：");
            for (int i = 0; i < weakDomains.size(); i++) {
                if (i > 0) {
                    sb.append("、");
                }
                sb.append(String.valueOf(weakDomains.get(i).get("name")));
            }
            sb.append("。");
        }
        if ("D".equals(level) || "C".equals(level)) {
            sb.append(" 建议本周找张老师当面过一遍错题。");
        } else if ("B".equals(level)) {
            sb.append(" 把错题对应例程改通后，再做一组类似练习。");
        } else {
            sb.append(" 查漏补缺后可以尝试给同学讲一题。");
        }
        return sb.toString();
    }

    private static String text(JsonNode node, String field, String fallback) {
        JsonNode v = node.path(field);
        if (v.isMissingNode() || v.isNull()) {
            return fallback;
        }
        String s = v.asText();
        return s == null || s.isEmpty() ? fallback : s;
    }

    private static Long toLong(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            return null;
        }
    }

    private static Integer toInt(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (Exception e) {
            return null;
        }
    }

    public static class GradeResult {
        public final String level;
        public final String feedback;

        public GradeResult(String level, String feedback) {
            this.level = level;
            this.feedback = feedback;
        }
    }
}
