package com.itech.learnspace.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itech.learnspace.entity.CourseLesson;
import com.itech.learnspace.entity.CourseTask;
import com.itech.learnspace.entity.LearnProgress;
import com.itech.learnspace.entity.LearnSubmission;
import com.itech.learnspace.entity.LearnSubmissionLog;
import com.itech.learnspace.entity.SysClass;
import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.exception.BusinessException;
import com.itech.learnspace.repository.CourseLessonRepository;
import com.itech.learnspace.repository.CourseTaskRepository;
import com.itech.learnspace.repository.LearnProgressRepository;
import com.itech.learnspace.repository.LearnSubmissionLogRepository;
import com.itech.learnspace.repository.LearnSubmissionRepository;
import com.itech.learnspace.repository.SysClassRepository;
import com.itech.learnspace.repository.SysUserRepository;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 评价中心 · 学情看板：教师侧课时诊断与导出（禁止模拟学生登录）。
 * 首期白名单：第6课(148)、第7课(149)、第一单元小测(221)。
 */
@Service
public class LearningInsightsService {

    public static final long LESSON6_ID = 148L;
    public static final long LESSON7_ID = 149L;
    public static final long UNIT1_QUIZ_ID = 221L;

    private static final int INQUIRY_COUNT = 3;
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Map<Long, LessonMeta> WHITELIST;

    static {
        Map<Long, LessonMeta> m = new LinkedHashMap<Long, LessonMeta>();
        m.put(LESSON6_ID, new LessonMeta(LESSON6_ID, "第6课「猜数字」算法设计", "activity",
                "探究完成度、小测均分率、评价提交、未交名单"));
        m.put(LESSON7_ID, new LessonMeta(LESSON7_ID, "第7课 AI 辅助算法实现", "activity",
                "探究完成度、小测、评价 + 探究三 Python 代码导出"));
        m.put(UNIT1_QUIZ_ID, new LessonMeta(UNIT1_QUIZ_ID, "第一单元小测", "unit_quiz",
                "等级分布、六域得分率、难倒题、D 档关注名单"));
        WHITELIST = Collections.unmodifiableMap(m);
    }

    private static final Map<String, String> QUIZ_STEMS = new LinkedHashMap<String, String>();

    static {
        QUIZ_STEMS.put("k1", "猜数字游戏里，da 和 cai 分别表示");
        QUIZ_STEMS.put("k2", "判断「猜大了还是猜小了」主要用到哪种控制结构");
        QUIZ_STEMS.put("a1", "猜错以后再回到「输入」那一步，主要体现");
        QUIZ_STEMS.put("a2", "如果要限制「最多猜 5 次」，算法里通常需要");
        QUIZ_STEMS.put("l1", "玩过游戏再改规则，这一步属于算法过程中的");
        QUIZ_STEMS.put("l2", "给猜数字游戏提出「更好玩」的想法，最合适的态度是");
    }

    private static final String[] DOMAIN_ORDER = {"A", "B", "C", "D", "E", "F"};

    private final DashboardService dashboardService;
    private final UnitQuizService unitQuizService;
    private final CourseLessonRepository lessonRepository;
    private final CourseTaskRepository taskRepository;
    private final SysClassRepository classRepository;
    private final SysUserRepository userRepository;
    private final LearnSubmissionRepository submissionRepository;
    private final LearnSubmissionLogRepository submissionLogRepository;
    private final LearnProgressRepository progressRepository;
    private final ObjectMapper objectMapper;

    public LearningInsightsService(DashboardService dashboardService,
                                   UnitQuizService unitQuizService,
                                   CourseLessonRepository lessonRepository,
                                   CourseTaskRepository taskRepository,
                                   SysClassRepository classRepository,
                                   SysUserRepository userRepository,
                                   LearnSubmissionRepository submissionRepository,
                                   LearnSubmissionLogRepository submissionLogRepository,
                                   LearnProgressRepository progressRepository,
                                   ObjectMapper objectMapper) {
        this.dashboardService = dashboardService;
        this.unitQuizService = unitQuizService;
        this.lessonRepository = lessonRepository;
        this.taskRepository = taskRepository;
        this.classRepository = classRepository;
        this.userRepository = userRepository;
        this.submissionRepository = submissionRepository;
        this.submissionLogRepository = submissionLogRepository;
        this.progressRepository = progressRepository;
        this.objectMapper = objectMapper;
    }

    public List<Map<String, Object>> listLessons() {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (LessonMeta meta : WHITELIST.values()) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("lessonId", meta.id);
            row.put("title", resolveTitle(meta));
            row.put("kind", meta.kind);
            row.put("desc", meta.desc);
            row.put("exportPython", meta.id == LESSON7_ID);
            out.add(row);
        }
        return out;
    }

    public Map<String, Object> diagnose(Long lessonId, Long classId, Long teacherId, String role) {
        Map<String, Object> data = diagnoseInternal(lessonId, classId, teacherId, role, false);
        // 列表接口不回传完整 Python 源码，减小载荷
        stripHeavyFields(data);
        return data;
    }

    /**
     * 学生层面：单个学生在该课时的学习数据（与班级汇总分开呈现）。
     */
    public Map<String, Object> studentDetail(Long lessonId, Long classId, Long studentId,
                                             Long teacherId, String role) {
        LessonMeta meta = requireWhitelist(lessonId);
        assertClassAccess(teacherId, classId, role);
        SysClass cls = classRepository.findById(classId)
                .orElseThrow(() -> new BusinessException("班级不存在"));
        SysUser student = userRepository.findById(studentId)
                .orElseThrow(() -> new BusinessException("学生不存在"));
        if (student.getClassId() == null || !student.getClassId().equals(classId)) {
            throw new BusinessException("该学生不在所选班级");
        }
        if (!"STUDENT".equals(student.getRole())) {
            throw new BusinessException("目标用户不是学生");
        }

        if ("unit_quiz".equals(meta.kind)) {
            return studentDetailUnitQuiz(meta, cls, student, teacherId, role);
        }
        return studentDetailActivity(meta, cls, student);
    }

    public ResponseEntity<Resource> export(Long lessonId, Long classId, Long teacherId, String role) {
        LessonMeta meta = requireWhitelist(lessonId);
        assertClassAccess(teacherId, classId, role);
        SysClass cls = classRepository.findById(classId)
                .orElseThrow(() -> new BusinessException("班级不存在"));
        Map<String, Object> data = diagnoseInternal(lessonId, classId, teacherId, role, true);
        String classSafe = safeFile(cls.getName());
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"));

        if (meta.id == LESSON7_ID) {
            byte[] zip = buildLesson7Zip(cls, data);
            String filename = "学情_第7课_" + classSafe + "_" + stamp + ".zip";
            return fileResponse(zip, filename, "application/zip");
        }

        String csv;
        String filename;
        if ("unit_quiz".equals(meta.kind)) {
            csv = buildUnitQuizCsv(cls, data);
            filename = "学情_第一单元小测_" + classSafe + "_" + stamp + ".csv";
        } else {
            csv = buildActivityCsv(cls, data);
            filename = "学情_第6课_" + classSafe + "_" + stamp + ".csv";
            if (meta.id == LESSON7_ID) {
                filename = "学情_第7课_" + classSafe + "_" + stamp + ".csv";
            }
        }
        byte[] bytes = withBom(csv);
        return fileResponse(bytes, filename, "text/csv;charset=UTF-8");
    }

    private Map<String, Object> diagnoseInternal(Long lessonId, Long classId, Long teacherId, String role,
                                                 boolean includeCode) {
        LessonMeta meta = requireWhitelist(lessonId);
        assertClassAccess(teacherId, classId, role);
        SysClass cls = classRepository.findById(classId)
                .orElseThrow(() -> new BusinessException("班级不存在"));
        if ("unit_quiz".equals(meta.kind)) {
            return diagnoseUnitQuiz(meta, cls, teacherId, role);
        }
        return diagnoseActivityLesson(meta, cls, includeCode);
    }

    @SuppressWarnings("unchecked")
    private void stripHeavyFields(Map<String, Object> data) {
        Object students = data.get("students");
        if (!(students instanceof List)) {
            return;
        }
        for (Object o : (List<?>) students) {
            if (!(o instanceof Map)) {
                continue;
            }
            Map<String, Object> row = (Map<String, Object>) o;
            row.remove("pythonCode");
            row.remove("prompt");
            row.remove("answers");
        }
    }

    private Map<String, Object> diagnoseActivityLesson(LessonMeta meta, SysClass cls, boolean includeCode) {
        List<SysUser> students = loadStudents(cls.getId());
        List<CourseTask> tasks = taskRepository.findByLessonIdOrderBySortOrderAsc(meta.id);
        List<Long> taskIds = new ArrayList<Long>();
        for (CourseTask t : tasks) {
            taskIds.add(t.getId());
        }

        Map<Long, LearnSubmission> subByStudent = new HashMap<Long, LearnSubmission>();
        if (!taskIds.isEmpty()) {
            for (LearnSubmission s : submissionRepository.findByTaskIdIn(taskIds)) {
                LearnSubmission prev = subByStudent.get(s.getStudentId());
                if (prev == null || newer(s.getUpdatedAt(), prev.getUpdatedAt())) {
                    subByStudent.put(s.getStudentId(), s);
                }
            }
        }

        List<Long> studentIds = new ArrayList<Long>();
        for (SysUser s : students) {
            studentIds.add(s.getId());
        }
        Map<Long, List<LearnSubmissionLog>> logsByStudent = new HashMap<Long, List<LearnSubmissionLog>>();
        if (!studentIds.isEmpty()) {
            for (LearnSubmissionLog log : submissionLogRepository.findByLessonIdAndStudentIdIn(meta.id, studentIds)) {
                List<LearnSubmissionLog> list = logsByStudent.get(log.getStudentId());
                if (list == null) {
                    list = new ArrayList<LearnSubmissionLog>();
                    logsByStudent.put(log.getStudentId(), list);
                }
                list.add(log);
            }
        }

        Map<Long, LearnProgress> progressByStudent = new HashMap<Long, LearnProgress>();
        for (LearnProgress p : progressRepository.findByLessonId(meta.id)) {
            if (studentIds.contains(p.getStudentId())) {
                progressByStudent.put(p.getStudentId(), p);
            }
        }

        int withData = 0;
        int inquiryAllDone = 0;
        int quizSubmitted = 0;
        int evalSubmitted = 0;
        int quizPercentSum = 0;
        int codeSubmitted = 0;
        int[] inquiryDoneCounts = new int[INQUIRY_COUNT + 1];
        Map<String, int[]> quizAgg = new LinkedHashMap<String, int[]>();
        List<Map<String, Object>> studentRows = new ArrayList<Map<String, Object>>();
        List<Map<String, Object>> missingInquiry = new ArrayList<Map<String, Object>>();
        List<Map<String, Object>> missingQuiz = new ArrayList<Map<String, Object>>();
        List<Map<String, Object>> missingEval = new ArrayList<Map<String, Object>>();
        List<Map<String, Object>> lowQuiz = new ArrayList<Map<String, Object>>();

        for (SysUser student : students) {
            StudentBundle bundle = mergeStudentContent(
                    subByStudent.get(student.getId()),
                    logsByStudent.get(student.getId()));
            Set<Integer> done = bundle.done;
            int inquiryDone = 0;
            for (int i = 1; i <= INQUIRY_COUNT; i++) {
                if (done.contains(i)) {
                    inquiryDone++;
                    inquiryDoneCounts[i]++;
                }
            }
            boolean hasQuiz = done.contains(99) || bundle.quizAnswers != null;
            boolean hasEval = done.contains(98) || (bundle.evalAnswers != null && !bundle.evalAnswers.isEmpty());
            boolean hasData = !done.isEmpty() || hasQuiz || hasEval || bundle.root != null;
            Integer quizPercent = null;
            if (hasQuiz) {
                quizPercent = quizPercentOf(bundle.root, bundle.quizAnswers);
                quizSubmitted++;
                if (quizPercent != null) {
                    quizPercentSum += quizPercent;
                    if (quizPercent < 60) {
                        Map<String, Object> low = studentBrief(student);
                        low.put("quizPercent", quizPercent);
                        lowQuiz.add(low);
                    }
                }
                absorbQuizAnswers(quizAgg, bundle.quizAnswers);
            }
            if (hasEval) {
                evalSubmitted++;
            }
            if (hasData) {
                withData++;
            }
            if (inquiryDone >= INQUIRY_COUNT) {
                inquiryAllDone++;
            } else {
                missingInquiry.add(studentBrief(student));
            }
            if (!hasQuiz) {
                missingQuiz.add(studentBrief(student));
            }
            if (!hasEval) {
                missingEval.add(studentBrief(student));
            }

            String pythonCode = "";
            String prompt = "";
            if (meta.id == LESSON7_ID) {
                CodePick pick = extractPython(bundle.root);
                pythonCode = pick.code;
                prompt = pick.prompt;
                if (StringUtils.hasText(pythonCode)) {
                    codeSubmitted++;
                }
            }

            LearnProgress progress = progressByStudent.get(student.getId());
            Map<String, Object> row = studentBrief(student);
            row.put("hasData", hasData);
            row.put("inquiryDone", inquiryDone);
            row.put("inquiryTotal", INQUIRY_COUNT);
            row.put("inquiryComplete", inquiryDone >= INQUIRY_COUNT);
            List<Boolean> inquiryFlags = new ArrayList<Boolean>();
            for (int i = 1; i <= INQUIRY_COUNT; i++) {
                inquiryFlags.add(done.contains(i));
            }
            row.put("inquiryFlags", inquiryFlags);
            row.put("quizSubmitted", hasQuiz);
            row.put("quizPercent", quizPercent);
            row.put("evaluationSubmitted", hasEval);
            row.put("evaluationLabels", evalLabels(bundle.evalAnswers));
            row.put("progressStatus", progress == null ? "NOT_STARTED" : progress.getStatus());
            row.put("progressPercent", progress == null ? 0 : progress.getProgressPercent());
            row.put("studySeconds", progress == null ? 0 : (progress.getStudySeconds() == null ? 0 : progress.getStudySeconds()));
            if (meta.id == LESSON7_ID) {
                row.put("hasPythonCode", StringUtils.hasText(pythonCode));
                row.put("pythonCodeLength", pythonCode == null ? 0 : pythonCode.length());
                row.put("promptPreview", truncate(prompt, 80));
                if (includeCode) {
                    row.put("pythonCode", pythonCode);
                    row.put("prompt", prompt);
                }
            }
            String concern = null;
            if (!hasData) {
                concern = "未开始";
            } else if (inquiryDone < INQUIRY_COUNT) {
                concern = "探究未完成";
            } else if (!hasQuiz) {
                concern = "小测未交";
            } else if (quizPercent != null && quizPercent < 60) {
                concern = "小测偏低";
            } else if (!hasEval) {
                concern = "评价未交";
            }
            row.put("concern", concern);
            studentRows.add(row);
        }

        sortStudents(studentRows);
        sortBrief(missingInquiry);
        sortBrief(missingQuiz);
        sortBrief(missingEval);
        lowQuiz.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                Integer pa = (Integer) a.get("quizPercent");
                Integer pb = (Integer) b.get("quizPercent");
                int cmp = Integer.compare(pa == null ? 999 : pa, pb == null ? 999 : pb);
                if (cmp != 0) {
                    return cmp;
                }
                return String.valueOf(a.get("realName")).compareTo(String.valueOf(b.get("realName")));
            }
        });

        List<Map<String, Object>> weakQuestions = new ArrayList<Map<String, Object>>();
        for (Map.Entry<String, int[]> e : quizAgg.entrySet()) {
            int wrong = e.getValue()[0];
            int total = e.getValue()[1];
            if (total <= 0) {
                continue;
            }
            double wrongRate = round1(wrong * 100.0 / total);
            Map<String, Object> q = new LinkedHashMap<String, Object>();
            q.put("questionId", e.getKey());
            q.put("stem", QUIZ_STEMS.containsKey(e.getKey()) ? QUIZ_STEMS.get(e.getKey()) : e.getKey());
            q.put("wrongCount", wrong);
            q.put("answeredCount", total);
            q.put("wrongRate", wrongRate);
            q.put("correctRate", round1(100.0 - wrongRate));
            weakQuestions.add(q);
        }
        weakQuestions.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                return Double.compare(((Number) b.get("wrongRate")).doubleValue(),
                        ((Number) a.get("wrongRate")).doubleValue());
            }
        });

        List<Map<String, Object>> inquiryStats = new ArrayList<Map<String, Object>>();
        String[] inquiryTitles = {"探究一", "探究二", "探究三"};
        for (int i = 1; i <= INQUIRY_COUNT; i++) {
            Map<String, Object> a = new LinkedHashMap<String, Object>();
            a.put("index", i);
            a.put("title", inquiryTitles[i - 1]);
            a.put("doneCount", inquiryDoneCounts[i]);
            a.put("rate", students.isEmpty() ? 0 : round1(inquiryDoneCounts[i] * 100.0 / students.size()));
            inquiryStats.add(a);
        }

        int total = students.size();
        Map<String, Object> kpi = new LinkedHashMap<String, Object>();
        kpi.put("totalStudents", total);
        kpi.put("withDataCount", withData);
        kpi.put("inquiryCompleteCount", inquiryAllDone);
        kpi.put("inquiryCompleteRate", total == 0 ? 0 : round1(inquiryAllDone * 100.0 / total));
        kpi.put("quizSubmittedCount", quizSubmitted);
        kpi.put("quizSubmitRate", total == 0 ? 0 : round1(quizSubmitted * 100.0 / total));
        kpi.put("quizAvgPercent", quizSubmitted == 0 ? null : round1(quizPercentSum * 1.0 / quizSubmitted));
        kpi.put("evaluationSubmittedCount", evalSubmitted);
        kpi.put("evaluationSubmitRate", total == 0 ? 0 : round1(evalSubmitted * 100.0 / total));
        if (meta.id == LESSON7_ID) {
            kpi.put("pythonCodeCount", codeSubmitted);
            kpi.put("pythonCodeRate", total == 0 ? 0 : round1(codeSubmitted * 100.0 / total));
        }

        List<Map<String, Object>> concerns = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> row : studentRows) {
            if (row.get("concern") != null) {
                Map<String, Object> c = studentBriefFromRow(row);
                c.put("reason", row.get("concern"));
                concerns.add(c);
            }
        }

        Map<String, Object> out = baseOut(meta, cls, total);
        out.put("kind", "activity");
        out.put("kpi", kpi);
        out.put("inquiryStats", inquiryStats);
        out.put("weakQuestions", weakQuestions);
        out.put("students", studentRows);
        out.put("missingInquiry", missingInquiry);
        out.put("missingQuiz", missingQuiz);
        out.put("missingEvaluation", missingEval);
        out.put("lowQuizStudents", lowQuiz);
        out.put("concernStudents", concerns);
        out.put("exportPython", meta.id == LESSON7_ID);
        return out;
    }

    private Map<String, Object> diagnoseUnitQuiz(LessonMeta meta, SysClass cls, Long teacherId, String role) {
        Map<String, Object> overview = unitQuizService.teacherOverview(meta.id, cls.getId(), teacherId, role);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> students = (List<Map<String, Object>>) overview.get("students");
        if (students == null) {
            students = new ArrayList<Map<String, Object>>();
        }

        JsonNode paper = loadUnitQuizPaper(meta.id, overview);

        Map<String, int[]> domainAgg = new LinkedHashMap<String, int[]>();
        for (String d : DOMAIN_ORDER) {
            domainAgg.put(d, new int[]{0, 0});
        }
        Map<String, int[]> questionAgg = new LinkedHashMap<String, int[]>();
        Map<String, String> questionStem = new LinkedHashMap<String, String>();
        if (paper != null && paper.path("questions").isArray()) {
            for (JsonNode q : paper.path("questions")) {
                String id = q.path("id").asText("");
                if (!id.isEmpty()) {
                    questionStem.put(id, q.path("stem").asText(id));
                    questionAgg.put(id, new int[]{0, 0});
                }
                if ("fill_group".equals(q.path("type").asText())) {
                    for (JsonNode blank : q.path("blanks")) {
                        String bid = blank.path("id").asText("");
                        if (!bid.isEmpty()) {
                            questionStem.put(bid, q.path("stem").asText("") + " · " + blank.path("label").asText(bid));
                            questionAgg.put(bid, new int[]{0, 0});
                        }
                    }
                }
            }
        }

        List<Map<String, Object>> notSubmitted = new ArrayList<Map<String, Object>>();
        int graded = 0;
        int scoreSum = 0;

        for (Map<String, Object> s : students) {
            boolean submitted = Boolean.TRUE.equals(s.get("submitted"));
            boolean isGraded = Boolean.TRUE.equals(s.get("graded"));
            if (!submitted) {
                Map<String, Object> miss = new LinkedHashMap<String, Object>();
                miss.put("studentId", s.get("studentId"));
                miss.put("realName", s.get("realName"));
                miss.put("username", s.get("username"));
                miss.put("studentNo", s.get("studentNo"));
                notSubmitted.add(miss);
                s.put("concern", "未交");
                continue;
            }
            if (isGraded && s.get("score") instanceof Number) {
                graded++;
                scoreSum += ((Number) s.get("score")).intValue();
            }
            if ("D".equals(String.valueOf(s.get("gradeLevel")))) {
                s.put("concern", "D档");
            } else if (!isGraded) {
                s.put("concern", "待批改");
            } else {
                s.put("concern", null);
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> answers = s.get("answers") instanceof Map
                    ? (Map<String, Object>) s.get("answers") : new LinkedHashMap<String, Object>();
            if (paper != null) {
                Map<String, Object> scored = unitQuizService.scoreAnswers(paper, answers);
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> detail = (List<Map<String, Object>>) scored.get("detail");
                Map<Integer, String> domainByNo = defaultDomainByNo();
                if (detail != null) {
                    for (Map<String, Object> item : detail) {
                        String id = String.valueOf(item.get("id"));
                        int got = item.get("score") instanceof Number ? ((Number) item.get("score")).intValue() : 0;
                        int max = item.get("maxScore") instanceof Number ? ((Number) item.get("maxScore")).intValue() : 0;
                        int[] qAgg = questionAgg.get(id);
                        if (qAgg == null) {
                            qAgg = new int[]{0, 0};
                            questionAgg.put(id, qAgg);
                            questionStem.put(id, id);
                        }
                        qAgg[1]++;
                        if (max > 0 && got < max) {
                            qAgg[0]++;
                        }
                        int no = item.get("no") instanceof Number ? ((Number) item.get("no")).intValue() : 0;
                        String domain = domainByNo.get(no);
                        if (domain != null) {
                            int[] dAgg = domainAgg.get(domain);
                            dAgg[1]++;
                            if (max > 0 && got >= max) {
                                dAgg[0]++;
                            }
                        }
                    }
                }
                s.put("suggestedScore", scored.get("suggestedScore"));
            }
        }

        List<Map<String, Object>> domains = new ArrayList<Map<String, Object>>();
        JsonNode domainTips = paper == null ? null : paper.path("domainTips");
        for (String d : DOMAIN_ORDER) {
            int[] agg = domainAgg.get(d);
            int correct = agg[0];
            int totalQ = agg[1];
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("domain", d);
            row.put("name", domainName(d, domainTips));
            row.put("correctCount", correct);
            row.put("answeredCount", totalQ);
            row.put("correctRate", totalQ == 0 ? null : round1(correct * 100.0 / totalQ));
            domains.add(row);
        }

        List<Map<String, Object>> hardQuestions = new ArrayList<Map<String, Object>>();
        for (Map.Entry<String, int[]> e : questionAgg.entrySet()) {
            int wrong = e.getValue()[0];
            int total = e.getValue()[1];
            if (total <= 0) {
                continue;
            }
            Map<String, Object> q = new LinkedHashMap<String, Object>();
            q.put("questionId", e.getKey());
            q.put("stem", questionStem.get(e.getKey()));
            q.put("wrongCount", wrong);
            q.put("answeredCount", total);
            q.put("wrongRate", round1(wrong * 100.0 / total));
            hardQuestions.add(q);
        }
        hardQuestions.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                return Double.compare(((Number) b.get("wrongRate")).doubleValue(),
                        ((Number) a.get("wrongRate")).doubleValue());
            }
        });
        if (hardQuestions.size() > 8) {
            hardQuestions = new ArrayList<Map<String, Object>>(hardQuestions.subList(0, 8));
        }

        @SuppressWarnings("unchecked")
        Map<String, Integer> levelCount = overview.get("levelCount") instanceof Map
                ? (Map<String, Integer>) overview.get("levelCount")
                : new LinkedHashMap<String, Integer>();

        List<Map<String, Object>> dStudents = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> s : students) {
            if ("D".equals(String.valueOf(s.get("gradeLevel")))) {
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("studentId", s.get("studentId"));
                row.put("realName", s.get("realName"));
                row.put("username", s.get("username"));
                row.put("studentNo", s.get("studentNo"));
                row.put("score", s.get("score"));
                row.put("gradeLevel", s.get("gradeLevel"));
                dStudents.add(row);
            }
        }

        int total = students.size();
        int submitted = overview.get("submittedCount") instanceof Number
                ? ((Number) overview.get("submittedCount")).intValue() : 0;
        Map<String, Object> kpi = new LinkedHashMap<String, Object>();
        kpi.put("totalStudents", total);
        kpi.put("submittedCount", submitted);
        kpi.put("submitRate", total == 0 ? 0 : round1(submitted * 100.0 / total));
        kpi.put("gradedCount", graded);
        kpi.put("avgScore", graded == 0 ? null : round1(scoreSum * 1.0 / graded));
        kpi.put("levelCount", levelCount);
        kpi.put("maxScore", overview.get("maxScore"));

        Map<String, Object> out = baseOut(meta, cls, total);
        out.put("kind", "unit_quiz");
        out.put("title", overview.get("title") != null ? overview.get("title") : resolveTitle(meta));
        out.put("kpi", kpi);
        out.put("domains", domains);
        out.put("hardQuestions", hardQuestions);
        out.put("students", students);
        out.put("missingStudents", notSubmitted);
        out.put("dLevelStudents", dStudents);
        out.put("exportPython", false);
        return out;
    }

    private JsonNode loadUnitQuizPaper(Long lessonId, Map<String, Object> overview) {
        for (CourseTask t : taskRepository.findByLessonIdOrderBySortOrderAsc(lessonId)) {
            if ("EXTERNAL".equals(t.getTaskType()) && t.getConfigJson() != null
                    && t.getConfigJson().contains("unit_quiz")) {
                try {
                    return objectMapper.readTree(t.getConfigJson());
                } catch (Exception ignored) {
                }
            }
        }
        try {
            Object questions = overview.get("questions");
            Map<String, Object> wrap = new LinkedHashMap<String, Object>();
            wrap.put("questions", questions);
            wrap.put("maxScore", overview.get("maxScore"));
            wrap.put("domainTips", overview.get("domainTips"));
            return objectMapper.valueToTree(wrap);
        } catch (Exception e) {
            return objectMapper.createObjectNode();
        }
    }

    private String buildActivityCsv(SysClass cls, Map<String, Object> data) {
        StringBuilder sb = new StringBuilder();
        sb.append("班级,学号,姓名,用户名,探究完成数,探究一,探究二,探究三,小测已交,小测得分率,评价已交,关注,学习状态\n");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> students = (List<Map<String, Object>>) data.get("students");
        if (students == null) {
            return sb.toString();
        }
        for (Map<String, Object> s : students) {
            @SuppressWarnings("unchecked")
            List<Boolean> flags = s.get("inquiryFlags") instanceof List
                    ? (List<Boolean>) s.get("inquiryFlags") : Collections.<Boolean>emptyList();
            sb.append(csv(cls.getName())).append(',')
                    .append(csv(s.get("studentNo"))).append(',')
                    .append(csv(s.get("realName"))).append(',')
                    .append(csv(s.get("username"))).append(',')
                    .append(csv(s.get("inquiryDone"))).append(',')
                    .append(yn(flags, 0)).append(',')
                    .append(yn(flags, 1)).append(',')
                    .append(yn(flags, 2)).append(',')
                    .append(Boolean.TRUE.equals(s.get("quizSubmitted")) ? "是" : "否").append(',')
                    .append(csv(s.get("quizPercent"))).append(',')
                    .append(Boolean.TRUE.equals(s.get("evaluationSubmitted")) ? "是" : "否").append(',')
                    .append(csv(s.get("concern"))).append(',')
                    .append(csv(s.get("progressStatus"))).append('\n');
        }
        return sb.toString();
    }

    private String buildUnitQuizCsv(SysClass cls, Map<String, Object> data) {
        StringBuilder sb = new StringBuilder();
        sb.append("班级,学号,姓名,用户名,已提交,已批改,分数,等级,关注\n");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> students = (List<Map<String, Object>>) data.get("students");
        if (students == null) {
            return sb.toString();
        }
        for (Map<String, Object> s : students) {
            sb.append(csv(cls.getName())).append(',')
                    .append(csv(s.get("studentNo"))).append(',')
                    .append(csv(s.get("realName"))).append(',')
                    .append(csv(s.get("username"))).append(',')
                    .append(Boolean.TRUE.equals(s.get("submitted")) ? "是" : "否").append(',')
                    .append(Boolean.TRUE.equals(s.get("graded")) ? "是" : "否").append(',')
                    .append(csv(s.get("score"))).append(',')
                    .append(csv(s.get("gradeLevel"))).append(',')
                    .append(csv(s.get("concern"))).append('\n');
        }
        return sb.toString();
    }

    private byte[] buildLesson7Zip(SysClass cls, Map<String, Object> data) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            ZipOutputStream zos = new ZipOutputStream(bos);
            String csv = buildActivityCsv(cls, data);
            // 补充代码列摘要 CSV
            StringBuilder codeCsv = new StringBuilder();
            codeCsv.append("班级,学号,姓名,用户名,有代码,提示词摘要,代码行数\n");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> students = (List<Map<String, Object>>) data.get("students");
            if (students != null) {
                for (Map<String, Object> s : students) {
                    String code = s.get("pythonCode") == null ? "" : String.valueOf(s.get("pythonCode"));
                    int lines = 0;
                    if (StringUtils.hasText(code)) {
                        lines = code.split("\\r?\\n").length;
                    }
                    codeCsv.append(csv(cls.getName())).append(',')
                            .append(csv(s.get("studentNo"))).append(',')
                            .append(csv(s.get("realName"))).append(',')
                            .append(csv(s.get("username"))).append(',')
                            .append(Boolean.TRUE.equals(s.get("hasPythonCode")) ? "是" : "否").append(',')
                            .append(csv(truncate(String.valueOf(s.get("prompt") == null ? "" : s.get("prompt")), 120))).append(',')
                            .append(lines).append('\n');
                }
            }
            putZipText(zos, "班级学情总表.csv", withBom(csv));
            putZipText(zos, "探究三代码清单.csv", withBom(codeCsv.toString()));

            String folder = "python/";
            if (students != null) {
                for (Map<String, Object> s : students) {
                    String code = s.get("pythonCode") == null ? "" : String.valueOf(s.get("pythonCode"));
                    if (!StringUtils.hasText(code)) {
                        continue;
                    }
                    String no = padNo(String.valueOf(s.get("studentNo") == null ? "" : s.get("studentNo")));
                    String name = safeFile(String.valueOf(s.get("realName") == null ? "学生" : s.get("realName")));
                    String user = safeFile(String.valueOf(s.get("username") == null ? "" : s.get("username")));
                    String fname = no + "_" + name + (user.isEmpty() ? "" : "_" + user) + ".py";
                    String header = "# 班级: " + cls.getName() + "\n# 学生: " + s.get("realName")
                            + "\n# 用户名: " + s.get("username") + "\n\n";
                    putZipText(zos, folder + fname, (header + code).getBytes(StandardCharsets.UTF_8));
                }
            }
            zos.close();
            return bos.toByteArray();
        } catch (Exception e) {
            throw new BusinessException("导出失败：" + e.getMessage());
        }
    }

    private void putZipText(ZipOutputStream zos, String name, byte[] bytes) throws Exception {
        ZipEntry entry = new ZipEntry(name);
        zos.putNextEntry(entry);
        zos.write(bytes);
        zos.closeEntry();
    }

    private ResponseEntity<Resource> fileResponse(byte[] bytes, String filename, String contentType) {
        ByteArrayResource body = new ByteArrayResource(bytes);
        String encoded = filename;
        try {
            encoded = java.net.URLEncoder.encode(filename, "UTF-8").replace("+", "%20");
        } catch (Exception ignored) {
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(contentType))
                .contentLength(bytes.length)
                .body(body);
    }

    private Map<String, Object> studentDetailActivity(LessonMeta meta, SysClass cls, SysUser student) {
        List<CourseTask> tasks = taskRepository.findByLessonIdOrderBySortOrderAsc(meta.id);
        List<Long> taskIds = new ArrayList<Long>();
        for (CourseTask t : tasks) {
            taskIds.add(t.getId());
        }
        LearnSubmission latest = null;
        if (!taskIds.isEmpty()) {
            for (LearnSubmission s : submissionRepository.findByTaskIdIn(taskIds)) {
                if (!student.getId().equals(s.getStudentId())) {
                    continue;
                }
                if (latest == null || newer(s.getUpdatedAt(), latest.getUpdatedAt())) {
                    latest = s;
                }
            }
        }
        List<LearnSubmissionLog> logs = submissionLogRepository.findByLessonIdAndStudentIdIn(
                meta.id, Collections.singletonList(student.getId()));
        StudentBundle bundle = mergeStudentContent(latest, logs);
        Set<Integer> done = bundle.done;

        int inquiryDone = 0;
        List<Map<String, Object>> inquiries = new ArrayList<Map<String, Object>>();
        String[] inquiryTitles = {"探究一", "探究二", "探究三"};
        for (int i = 1; i <= INQUIRY_COUNT; i++) {
            boolean ok = done.contains(i);
            if (ok) {
                inquiryDone++;
            }
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("index", i);
            item.put("title", inquiryTitles[i - 1]);
            item.put("done", ok);
            inquiries.add(item);
        }

        boolean hasQuiz = done.contains(99) || bundle.quizAnswers != null;
        boolean hasEval = done.contains(98) || (bundle.evalAnswers != null && !bundle.evalAnswers.isEmpty());
        boolean hasData = !done.isEmpty() || hasQuiz || hasEval || bundle.root != null;
        Integer quizPercent = hasQuiz ? quizPercentOf(bundle.root, bundle.quizAnswers) : null;

        List<Map<String, Object>> quizItems = buildQuizItems(bundle.quizAnswers);
        LearnProgress progress = null;
        for (LearnProgress p : progressRepository.findByLessonId(meta.id)) {
            if (student.getId().equals(p.getStudentId())) {
                progress = p;
                break;
            }
        }

        String pythonCode = "";
        String prompt = "";
        if (meta.id == LESSON7_ID) {
            CodePick pick = extractPython(bundle.root);
            pythonCode = pick.code;
            prompt = pick.prompt;
        }

        String concern = null;
        if (!hasData) {
            concern = "未开始";
        } else if (inquiryDone < INQUIRY_COUNT) {
            concern = "探究未完成";
        } else if (!hasQuiz) {
            concern = "小测未交";
        } else if (quizPercent != null && quizPercent < 60) {
            concern = "小测偏低";
        } else if (!hasEval) {
            concern = "评价未交";
        }

        Map<String, Object> out = baseOut(meta, cls, 1);
        out.put("kind", "activity");
        out.put("view", "student");
        out.put("student", studentBrief(student));
        out.put("concern", concern);
        out.put("hasData", hasData);
        out.put("inquiryDone", inquiryDone);
        out.put("inquiryTotal", INQUIRY_COUNT);
        out.put("inquiries", inquiries);
        out.put("quizSubmitted", hasQuiz);
        out.put("quizPercent", quizPercent);
        out.put("quizItems", quizItems);
        out.put("evaluationSubmitted", hasEval);
        out.put("evaluationLabels", evalLabels(bundle.evalAnswers));
        out.put("progressStatus", progress == null ? "NOT_STARTED" : progress.getStatus());
        out.put("progressPercent", progress == null ? 0 : progress.getProgressPercent());
        out.put("studySeconds", progress == null ? 0 : (progress.getStudySeconds() == null ? 0 : progress.getStudySeconds()));
        if (meta.id == LESSON7_ID) {
            out.put("hasPythonCode", StringUtils.hasText(pythonCode));
            out.put("pythonCode", pythonCode);
            out.put("prompt", prompt);
        }
        out.put("exportPython", meta.id == LESSON7_ID);
        return out;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> studentDetailUnitQuiz(LessonMeta meta, SysClass cls, SysUser student,
                                                      Long teacherId, String role) {
        Map<String, Object> overview = unitQuizService.teacherOverview(meta.id, cls.getId(), teacherId, role);
        List<Map<String, Object>> students = (List<Map<String, Object>>) overview.get("students");
        if (students == null) {
            students = new ArrayList<Map<String, Object>>();
        }
        Map<String, Object> row = null;
        for (Map<String, Object> s : students) {
            Object sid = s.get("studentId");
            if (sid != null && student.getId().equals(Long.valueOf(String.valueOf(sid)))) {
                row = s;
                break;
            }
        }
        if (row == null) {
            row = studentBrief(student);
            row.put("submitted", false);
            row.put("score", null);
            row.put("gradeLevel", null);
            row.put("concern", "未交");
        }

        String concern = null;
        Boolean submitted = row.get("submitted") instanceof Boolean ? (Boolean) row.get("submitted") : false;
        if (!Boolean.TRUE.equals(submitted)) {
            concern = "未交";
        } else if ("D".equals(String.valueOf(row.get("gradeLevel")))) {
            concern = "D档";
        }

        Map<String, Object> out = baseOut(meta, cls, 1);
        out.put("kind", "unit_quiz");
        out.put("view", "student");
        out.put("student", studentBrief(student));
        out.put("concern", concern != null ? concern : row.get("concern"));
        out.put("submitted", submitted);
        out.put("score", row.get("score"));
        out.put("gradeLevel", row.get("gradeLevel"));
        out.put("domainScores", row.get("domainScores"));
        out.put("answers", row.get("answers"));
        out.put("exportPython", false);
        return out;
    }

    private List<Map<String, Object>> buildQuizItems(JsonNode answers) {
        List<Map<String, Object>> items = new ArrayList<Map<String, Object>>();
        if (answers == null || !answers.isArray()) {
            return items;
        }
        for (JsonNode ans : answers) {
            String id = ans.path("questionId").asText("");
            if (id.isEmpty()) {
                id = ans.path("id").asText("");
            }
            if (id.isEmpty()) {
                id = ans.path("qid").asText("");
            }
            if (id.isEmpty()) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("questionId", id);
            item.put("stem", QUIZ_STEMS.containsKey(id) ? QUIZ_STEMS.get(id) : id);
            boolean correct = ans.path("isCorrect").asBoolean(false) || ans.path("correct").asBoolean(false);
            item.put("correct", correct);
            String chosen = ans.path("selectedLabel").asText("");
            if (!StringUtils.hasText(chosen)) {
                chosen = ans.path("answer").asText("");
            }
            if (!StringUtils.hasText(chosen)) {
                chosen = ans.path("choice").asText("");
            }
            item.put("answer", chosen);
            items.add(item);
        }
        return items;
    }

    private LessonMeta requireWhitelist(Long lessonId) {
        LessonMeta meta = WHITELIST.get(lessonId);
        if (meta == null) {
            throw new BusinessException("该课时暂未纳入学情看板（首期：第6课、第7课、第一单元小测）");
        }
        return meta;
    }

    private void assertClassAccess(Long teacherId, Long classId, String role) {
        if (!"ADMIN".equals(role)) {
            dashboardService.checkTeacherOwnsClass(teacherId, classId);
        }
    }

    private String resolveTitle(LessonMeta meta) {
        CourseLesson lesson = lessonRepository.findById(meta.id).orElse(null);
        if (lesson != null && StringUtils.hasText(lesson.getTitle())) {
            return lesson.getTitle();
        }
        return meta.title;
    }

    private Map<String, Object> baseOut(LessonMeta meta, SysClass cls, int total) {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("lessonId", meta.id);
        out.put("title", resolveTitle(meta));
        out.put("classId", cls.getId());
        out.put("className", cls.getName());
        out.put("totalStudents", total);
        out.put("generatedAt", LocalDateTime.now().format(TS));
        return out;
    }

    private List<SysUser> loadStudents(Long classId) {
        List<SysUser> list = userRepository.findByClassIdAndRoleAndStatus(classId, "STUDENT", 1);
        list.sort(new Comparator<SysUser>() {
            @Override
            public int compare(SysUser a, SysUser b) {
                int na = parseNoOrder(PretestG4Service.parseStudentNo(a.getUsername()));
                int nb = parseNoOrder(PretestG4Service.parseStudentNo(b.getUsername()));
                if (na != nb) {
                    return Integer.compare(na, nb);
                }
                return String.valueOf(a.getRealName()).compareTo(String.valueOf(b.getRealName()));
            }
        });
        return list;
    }

    private StudentBundle mergeStudentContent(LearnSubmission sub, List<LearnSubmissionLog> logs) {
        StudentBundle b = new StudentBundle();
        if (sub != null) {
            JsonNode node = parseJson(sub.getContentJson());
            absorbNode(b, node);
            b.root = mergeRoot(b.root, node);
        }
        if (logs != null) {
            for (LearnSubmissionLog log : logs) {
                JsonNode node = parseJson(log.getContentJson());
                absorbNode(b, node);
                b.root = mergeRoot(b.root, node);
                Integer idx = log.getActivityIndex();
                if (idx != null && idx > 0 && idx < 10) {
                    b.done.add(idx);
                }
                if ((idx != null && idx == 99) || "quiz".equals(log.getActivityKey())) {
                    b.done.add(99);
                }
                if ((idx != null && idx == 98) || "evaluation".equals(log.getActivityKey())) {
                    b.done.add(98);
                }
            }
        }
        return b;
    }

    private void absorbNode(StudentBundle b, JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return;
        }
        if (node.has("completedActivities") && node.get("completedActivities").isArray()) {
            for (JsonNode item : node.get("completedActivities")) {
                int idx = item.asInt(0);
                if (idx > 0 && idx < 10) {
                    b.done.add(idx);
                }
            }
        }
        if (node.path("stepCompleted").asBoolean(false)) {
            String type = node.path("type").asText("");
            int idx = node.path("activityIndex").asInt(0);
            if (idx > 0 && idx < 10 && !"quiz".equals(type) && !"evaluation".equals(type)) {
                b.done.add(idx);
            }
        }
        if (hasQuiz(node)) {
            b.done.add(99);
            JsonNode answers = node.path("quizAnswers");
            if (!answers.isArray()) {
                answers = node.path("answers");
            }
            if (answers.isArray() && answers.size() > 0) {
                b.quizAnswers = answers;
            }
        }
        if (hasEval(node)) {
            b.done.add(98);
            JsonNode answers = node.path("evaluationAnswers");
            if (!answers.isArray()) {
                answers = node.path("answers");
            }
            if (answers.isArray() && answers.size() > 0) {
                b.evalAnswers = answers;
            }
        }
    }

    private JsonNode mergeRoot(JsonNode current, JsonNode incoming) {
        if (incoming == null || incoming.isMissingNode() || incoming.isNull()) {
            return current;
        }
        if (current == null) {
            return incoming;
        }
        // 优先保留带 activityDrafts / quiz 的完整节点
        boolean inBetter = incoming.has("activityDrafts") || incoming.has("quizAnswers")
                || incoming.has("pythonCode") || incoming.has("codeInput");
        boolean curBetter = current.has("activityDrafts") || current.has("quizAnswers");
        if (inBetter && !curBetter) {
            return incoming;
        }
        if (incoming.has("activityDrafts") && current.has("activityDrafts")) {
            // 简单合并：若探究三草稿更完整则换
            String inCode = pickField(incoming.path("activityDrafts").path("3").path("fields"), "codeInput");
            String curCode = pickField(current.path("activityDrafts").path("3").path("fields"), "codeInput");
            if (inCode.length() > curCode.length()) {
                return incoming;
            }
        }
        return current;
    }

    private boolean hasQuiz(JsonNode node) {
        if (node.has("dimensionScores") || node.has("quizScore") || node.path("quizSubmitted").asBoolean(false)) {
            return true;
        }
        if ("quiz".equals(node.path("type").asText())) {
            return true;
        }
        if (node.has("quizAnswers") && node.get("quizAnswers").isArray() && node.get("quizAnswers").size() > 0) {
            return true;
        }
        JsonNode answers = node.path("answers");
        if (answers.isArray()) {
            for (JsonNode ans : answers) {
                if (ans.has("dimension") || ans.has("isCorrect") || ans.has("questionId")) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasEval(JsonNode node) {
        if (node.path("evaluationSubmitted").asBoolean(false)) {
            return true;
        }
        if (node.has("evaluationAnswers") && node.get("evaluationAnswers").size() > 0) {
            return true;
        }
        return "evaluation".equals(node.path("type").asText())
                && node.has("answers") && node.get("answers").size() > 0;
    }

    private Integer quizPercentOf(JsonNode root, JsonNode answers) {
        if (root != null) {
            int totalQ = root.path("totalQuestions").asInt(0);
            int correct = root.path("correctCount").asInt(-1);
            if (totalQ > 0 && correct >= 0) {
                return Math.min(100, Math.round(correct * 100f / totalQ));
            }
            if (root.has("quizScore")) {
                int raw = root.get("quizScore").asInt(0);
                if (raw > 6) {
                    return Math.min(100, raw);
                }
                return Math.min(100, Math.round(raw * 100f / 6f));
            }
        }
        JsonNode list = answers;
        if (list == null || !list.isArray()) {
            list = root == null ? null : root.path("answers");
        }
        if (list != null && list.isArray() && list.size() > 0) {
            int ok = 0;
            int n = 0;
            for (JsonNode ans : list) {
                if (ans.has("isCorrect") || ans.has("dimension") || ans.has("questionId") || ans.has("id")) {
                    n++;
                    if (ans.path("isCorrect").asBoolean(false) || ans.path("correct").asBoolean(false)) {
                        ok++;
                    }
                }
            }
            if (n > 0) {
                return Math.round(ok * 100f / n);
            }
        }
        return null;
    }

    private void absorbQuizAnswers(Map<String, int[]> quizAgg, JsonNode answers) {
        if (answers == null || !answers.isArray()) {
            return;
        }
        for (JsonNode ans : answers) {
            String id = ans.path("questionId").asText("");
            if (id.isEmpty()) {
                id = ans.path("id").asText("");
            }
            if (id.isEmpty()) {
                id = ans.path("qid").asText("");
            }
            if (id.isEmpty()) {
                continue;
            }
            int[] agg = quizAgg.get(id);
            if (agg == null) {
                agg = new int[]{0, 0};
                quizAgg.put(id, agg);
            }
            agg[1]++;
            boolean correct = ans.path("isCorrect").asBoolean(false) || ans.path("correct").asBoolean(false);
            if (!correct) {
                agg[0]++;
            }
        }
    }

    private List<String> evalLabels(JsonNode answers) {
        List<String> labels = new ArrayList<String>();
        if (answers == null || !answers.isArray()) {
            return labels;
        }
        for (JsonNode ans : answers) {
            labels.add(ans.path("label").asText(""));
        }
        return labels;
    }

    private CodePick extractPython(JsonNode root) {
        CodePick pick = new CodePick();
        if (root == null) {
            return pick;
        }
        for (String key : new String[]{"pythonCode", "code", "codeText", "sourceCode", "pyCode"}) {
            String val = root.path(key).asText("").trim();
            if (looksLikePython(val)) {
                pick.code = val;
                break;
            }
        }
        for (String key : new String[]{"prompt", "promptText", "userPrompt"}) {
            String val = root.path(key).asText("").trim();
            if (StringUtils.hasText(val)) {
                pick.prompt = val;
                break;
            }
        }
        JsonNode drafts = root.path("activityDrafts");
        if (drafts.isObject()) {
            // 优先探究三
            String[] keys = {"3", "2", "1", "4"};
            for (String k : keys) {
                JsonNode draft = drafts.path(k);
                if (draft.isMissingNode()) {
                    continue;
                }
                String c = pickField(draft.path("fields"), "codeInput");
                String p = pickField(draft.path("fields"), "promptInput");
                boolean prefer = "3".equals(k);
                if (StringUtils.hasText(c) && (prefer || !looksLikePython(pick.code) || looksLikePython(c))) {
                    if (prefer || looksLikePython(c) || c.length() > pick.code.length()) {
                        pick.code = c;
                    }
                }
                if (StringUtils.hasText(p) && (prefer || !StringUtils.hasText(pick.prompt))) {
                    pick.prompt = p;
                }
                JsonNode extra = draft.path("extra");
                if (extra.isObject()) {
                    for (String key : new String[]{"pythonCode", "code", "codeText"}) {
                        String val = extra.path(key).asText("").trim();
                        if (looksLikePython(val) && (prefer || !looksLikePython(pick.code))) {
                            pick.code = val;
                        }
                    }
                }
            }
        }
        if (!looksLikePython(pick.code)) {
            String deep = deepFindPython(root);
            if (StringUtils.hasText(deep)) {
                pick.code = deep;
            }
        }
        return pick;
    }

    private String deepFindPython(JsonNode node) {
        if (node == null || node.isNull()) {
            return "";
        }
        if (node.isTextual()) {
            String s = node.asText();
            return looksLikePython(s) ? s : "";
        }
        if (node.isObject()) {
            String best = "";
            java.util.Iterator<Map.Entry<String, JsonNode>> it = node.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> e = it.next();
                String found = deepFindPython(e.getValue());
                if (found.length() > best.length()) {
                    best = found;
                }
            }
            return best;
        }
        if (node.isArray()) {
            String best = "";
            for (JsonNode child : node) {
                String found = deepFindPython(child);
                if (found.length() > best.length()) {
                    best = found;
                }
            }
            return best;
        }
        return "";
    }

    private boolean looksLikePython(String text) {
        if (!StringUtils.hasText(text)) {
            return false;
        }
        String s = text.trim();
        if (s.length() < 12) {
            return false;
        }
        int hits = 0;
        String[] tokens = {"import ", "def ", "while ", "if ", "print(", "input(", "random", "for "};
        for (String t : tokens) {
            if (s.contains(t)) {
                hits++;
            }
        }
        return hits >= 2 || (s.contains("import random") && s.contains("input"))
                || (s.contains("print(") && s.contains("input("));
    }

    private String pickField(JsonNode fields, String fieldId) {
        if (fields == null || !fields.isArray()) {
            return "";
        }
        for (JsonNode f : fields) {
            if (fieldId.equals(f.path("id").asText(""))) {
                return f.path("value").asText("").trim();
            }
        }
        return "";
    }

    private JsonNode parseJson(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return objectMapper.readTree(raw);
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> studentBrief(SysUser student) {
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        row.put("studentId", student.getId());
        row.put("realName", student.getRealName());
        row.put("username", student.getUsername());
        row.put("studentNo", PretestG4Service.parseStudentNo(student.getUsername()));
        return row;
    }

    private Map<String, Object> studentBriefFromRow(Map<String, Object> s) {
        Map<String, Object> row = new LinkedHashMap<String, Object>();
        row.put("studentId", s.get("studentId"));
        row.put("realName", s.get("realName"));
        row.put("username", s.get("username"));
        row.put("studentNo", s.get("studentNo"));
        return row;
    }

    private void sortStudents(List<Map<String, Object>> rows) {
        rows.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                int na = parseNoOrder(String.valueOf(a.get("studentNo") == null ? "" : a.get("studentNo")));
                int nb = parseNoOrder(String.valueOf(b.get("studentNo") == null ? "" : b.get("studentNo")));
                if (na != nb) {
                    return Integer.compare(na, nb);
                }
                return String.valueOf(a.get("realName")).compareTo(String.valueOf(b.get("realName")));
            }
        });
    }

    private void sortBrief(List<Map<String, Object>> rows) {
        sortStudents(rows);
    }

    private static int parseNoOrder(String no) {
        if (no == null || no.trim().isEmpty()) {
            return 9999;
        }
        try {
            return Integer.parseInt(no.trim());
        } catch (Exception e) {
            return 9999;
        }
    }

    private static boolean newer(LocalDateTime a, LocalDateTime b) {
        if (a == null) {
            return false;
        }
        if (b == null) {
            return true;
        }
        return a.isAfter(b);
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static String yn(List<Boolean> flags, int idx) {
        if (flags == null || idx < 0 || idx >= flags.size()) {
            return "否";
        }
        return Boolean.TRUE.equals(flags.get(idx)) ? "是" : "否";
    }

    private static String csv(Object v) {
        if (v == null) {
            return "";
        }
        String s = String.valueOf(v);
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private static byte[] withBom(String csv) {
        byte[] body = csv.getBytes(StandardCharsets.UTF_8);
        byte[] bom = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] out = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, out, 0, bom.length);
        System.arraycopy(body, 0, out, bom.length, body.length);
        return out;
    }

    private static String safeFile(String text) {
        if (text == null) {
            return "unnamed";
        }
        String s = text.trim().replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        if (s.isEmpty()) {
            return "unnamed";
        }
        return s.length() > 60 ? s.substring(0, 60) : s;
    }

    private static String padNo(String no) {
        if (no == null || no.trim().isEmpty()) {
            return "00";
        }
        try {
            return String.format(Locale.ROOT, "%02d", Integer.parseInt(no.trim()));
        } catch (Exception e) {
            return no;
        }
    }

    private static String truncate(String s, int n) {
        if (s == null) {
            return "";
        }
        return s.length() <= n ? s : s.substring(0, n) + "…";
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

    private static String domainName(String d, JsonNode domainTips) {
        if (domainTips != null && domainTips.isObject() && domainTips.has(d)) {
            String name = domainTips.path(d).path("name").asText("");
            if (StringUtils.hasText(name)) {
                return name;
            }
        }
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

    private static final class LessonMeta {
        final long id;
        final String title;
        final String kind;
        final String desc;

        LessonMeta(long id, String title, String kind, String desc) {
            this.id = id;
            this.title = title;
            this.kind = kind;
            this.desc = desc;
        }
    }

    private static final class StudentBundle {
        final Set<Integer> done = new HashSet<Integer>();
        JsonNode root;
        JsonNode quizAnswers;
        JsonNode evalAnswers;
    }

    private static final class CodePick {
        String code = "";
        String prompt = "";
    }
}
