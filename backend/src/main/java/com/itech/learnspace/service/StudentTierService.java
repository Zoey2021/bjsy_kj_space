package com.itech.learnspace.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itech.learnspace.entity.CourseLesson;
import com.itech.learnspace.entity.LearnPretestG6;
import com.itech.learnspace.entity.StudentTierEvent;
import com.itech.learnspace.entity.StudentTierState;
import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.repository.CourseGradeRepository;
import com.itech.learnspace.repository.CourseLessonRepository;
import com.itech.learnspace.repository.CourseUnitRepository;
import com.itech.learnspace.repository.LearnHintLogRepository;
import com.itech.learnspace.repository.LearnPretestG6Repository;
import com.itech.learnspace.repository.StudentTierEventRepository;
import com.itech.learnspace.repository.StudentTierStateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学期初档只记一次。六年级配套课里：
 * 再要提示或点了需要帮助，马上降一档；
 * 一个活动没要提示也没点帮助就完成，升一档。
 * 同一个活动最多升降一次。老师手动指定的档仍优先，不在这里改掉。
 */
@Service
public class StudentTierService {

    private static final Logger log = LoggerFactory.getLogger(StudentTierService.class);

    private final StudentTierStateRepository stateRepository;
    private final StudentTierEventRepository eventRepository;
    private final LearnPretestG6Repository pretestRepository;
    private final LearnHintLogRepository hintLogRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseUnitRepository unitRepository;
    private final CourseGradeRepository gradeRepository;
    private final DashboardService dashboardService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public StudentTierService(StudentTierStateRepository stateRepository,
                              StudentTierEventRepository eventRepository,
                              LearnPretestG6Repository pretestRepository,
                              LearnHintLogRepository hintLogRepository,
                              CourseLessonRepository lessonRepository,
                              CourseUnitRepository unitRepository,
                              CourseGradeRepository gradeRepository,
                              @Lazy DashboardService dashboardService) {
        this.stateRepository = stateRepository;
        this.eventRepository = eventRepository;
        this.pretestRepository = pretestRepository;
        this.hintLogRepository = hintLogRepository;
        this.lessonRepository = lessonRepository;
        this.unitRepository = unitRepository;
        this.gradeRepository = gradeRepository;
        this.dashboardService = dashboardService;
    }

    public String liveTier(SysUser student) {
        if (student == null || student.getId() == null) {
            return "B";
        }
        return ensure(student).getLiveTier();
    }

    public String startTier(SysUser student) {
        if (student == null || student.getId() == null) {
            return "B";
        }
        return ensure(student).getStartTier();
    }

    public List<Map<String, Object>> history(Long studentId) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        if (studentId == null) {
            return rows;
        }
        for (StudentTierEvent event : eventRepository.findByStudentIdOrderByIdAsc(studentId)) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("at", event.getCreatedAt());
            row.put("lessonId", event.getLessonId());
            row.put("activityIndex", event.getActivityIndex());
            row.put("eventType", event.getEventType());
            row.put("fromTier", event.getFromTier());
            row.put("toTier", event.getToTier());
            row.put("reason", event.getReason());
            rows.add(row);
        }
        return rows;
    }

    /** 学生又要了一条提示。同一活动只降一次。 */
    @Transactional
    public String onExtraHint(SysUser student, Long lessonId, Integer activityIndex) {
        return move(student, lessonId, activityIndex, true, "这个活动又要了提示，马上多给一点帮助");
    }

    /** 学生点了需要帮助。同一活动只降一次。 */
    @Transactional
    public String onHelp(SysUser student, Long lessonId, Integer activityIndex) {
        return move(student, lessonId, activityIndex, true, "点了需要帮助，马上多给一点帮助");
    }

    /**
     * 活动完成时看这一关有没有求助。没求助就升一档，求助过就只记下、不再降第二次。
     */
    @Transactional
    public void observeSubmission(SysUser student, Long lessonId, String contentJson) {
        if (student == null || !tieredLesson(lessonId) || contentJson == null) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(contentJson);
            if (node.has("helpNeeded") && node.get("helpNeeded").isObject()) {
                java.util.Iterator<java.util.Map.Entry<String, JsonNode>> fields = node.get("helpNeeded").fields();
                while (fields.hasNext()) {
                    java.util.Map.Entry<String, JsonNode> entry = fields.next();
                    if (entry.getValue() != null && entry.getValue().asBoolean(false)) {
                        int act = parseIndex(entry.getKey());
                        if (act > 0) {
                            onHelp(student, lessonId, act);
                        }
                    }
                }
            }
            boolean done = node.path("stepCompleted").asBoolean(false);
            String type = node.path("type").asText("");
            int act = node.path("activityIndex").asInt(0);
            if (!done || act <= 0 || act >= 10 || "quiz".equals(type) || "evaluation".equals(type)
                    || "progress".equals(type) || "handin".equals(type)) {
                return;
            }
            if (alreadyMoved(student.getId(), lessonId, act)) {
                note(student, lessonId, act, "这个活动已经调过档，完成时不再改");
                return;
            }
            long hints = hintLogRepository.countByStudentAndActivity(student.getId(), lessonId, act);
            boolean helped = node.path("helpNeeded").path(String.valueOf(act)).asBoolean(false);
            if (hints == 0 && !helped) {
                move(student, lessonId, act, false, "这个活动自己做完，没有要提示，也没有点需要帮助");
            } else {
                note(student, lessonId, act, "这个活动用过提示或帮助，完成后档位保持不变");
            }
        } catch (Exception ex) {
            log.warn("记录随学调档失败 studentId={} lessonId={}", student.getId(), lessonId);
        }
    }

    private String move(SysUser student, Long lessonId, Integer activityIndex, boolean down, String reason) {
        if (student == null || !tieredLesson(lessonId) || activityIndex == null) {
            return student == null ? "B" : liveTier(student);
        }
        StudentTierState state = ensure(student);
        if (alreadyMoved(student.getId(), lessonId, activityIndex)) {
            return state.getLiveTier();
        }
        String from = state.getLiveTier();
        String to = down ? thicker(from) : thinner(from);
        if (from.equals(to)) {
            note(student, lessonId, activityIndex, down
                    ? "已经是 C 档，继续多给帮助"
                    : "已经是 A 档，继续少给帮助");
            return to;
        }
        state.setLiveTier(to);
        state.setUpdatedAt(LocalDateTime.now());
        stateRepository.save(state);
        writeEvent(student.getId(), lessonId, activityIndex, down ? "DOWN" : "UP", from, to, reason);
        if (student.getClassId() != null) {
            dashboardService.invalidateClass(student.getClassId());
        }
        return to;
    }

    private void note(SysUser student, Long lessonId, Integer activityIndex, String reason) {
        if (student == null || hasEvent(student.getId(), lessonId, activityIndex, "NOTE")) {
            return;
        }
        StudentTierState state = ensure(student);
        writeEvent(student.getId(), lessonId, activityIndex, "NOTE", state.getLiveTier(), state.getLiveTier(), reason);
    }

    private boolean hasEvent(Long studentId, Long lessonId, Integer activityIndex, String type) {
        if (studentId == null || lessonId == null || activityIndex == null) {
            return false;
        }
        for (StudentTierEvent event : eventRepository.findByStudentIdAndLessonIdAndActivityIndex(
                studentId, lessonId, activityIndex)) {
            if (type.equals(event.getEventType())) {
                return true;
            }
        }
        return false;
    }

    private boolean alreadyMoved(Long studentId, Long lessonId, Integer activityIndex) {
        if (studentId == null || lessonId == null || activityIndex == null) {
            return false;
        }
        for (StudentTierEvent event : eventRepository.findByStudentIdAndLessonIdAndActivityIndex(
                studentId, lessonId, activityIndex)) {
            if ("UP".equals(event.getEventType()) || "DOWN".equals(event.getEventType())) {
                return true;
            }
        }
        return false;
    }

    private StudentTierState ensure(SysUser student) {
        StudentTierState found = stateRepository.findById(student.getId()).orElse(null);
        if (found != null) {
            return found;
        }
        String start = pretestTier(student.getId());
        StudentTierState state = new StudentTierState();
        state.setStudentId(student.getId());
        state.setStartTier(start);
        state.setLiveTier(start);
        state.setUpdatedAt(LocalDateTime.now());
        try {
            stateRepository.save(state);
        } catch (DataIntegrityViolationException ex) {
            return stateRepository.findById(student.getId()).orElse(state);
        }
        writeEvent(student.getId(), null, null, "START", null, start, "记下学期初档位");
        return state;
    }

    private String pretestTier(Long studentId) {
        LearnPretestG6 row = pretestRepository.findByStudentId(studentId).orElse(null);
        if (row == null) {
            return "B";
        }
        String level = row.getLevelCode() == null ? "" : row.getLevelCode().trim().toUpperCase();
        if ("A".equals(level) || "B".equals(level) || "C".equals(level)) {
            return level;
        }
        return "B";
    }

    private boolean tieredLesson(Long lessonId) {
        if (lessonId == null) {
            return false;
        }
        CourseLesson lesson = lessonRepository.findById(lessonId).orElse(null);
        if (lesson == null || lesson.getUnitId() == null) {
            return false;
        }
        return unitRepository.findById(lesson.getUnitId())
                .flatMap(unit -> gradeRepository.findById(unit.getGradeId()))
                .map(grade -> "MAIN".equals(grade.getTextbookType())
                        && String.valueOf(grade.getName()).startsWith("六年级"))
                .orElse(false);
    }

    private void writeEvent(Long studentId, Long lessonId, Integer activityIndex, String type,
                            String from, String to, String reason) {
        StudentTierEvent event = new StudentTierEvent();
        event.setStudentId(studentId);
        event.setLessonId(lessonId);
        event.setActivityIndex(activityIndex);
        event.setEventType(type);
        event.setFromTier(from);
        event.setToTier(to);
        event.setReason(reason);
        event.setCreatedAt(LocalDateTime.now());
        eventRepository.save(event);
    }

    private String thicker(String tier) {
        if ("A".equals(tier)) {
            return "B";
        }
        if ("B".equals(tier)) {
            return "C";
        }
        return "C";
    }

    private String thinner(String tier) {
        if ("C".equals(tier)) {
            return "B";
        }
        if ("B".equals(tier)) {
            return "A";
        }
        return "A";
    }

    private int parseIndex(String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (Exception ex) {
            return 0;
        }
    }
}
