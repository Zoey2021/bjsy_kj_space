package com.itech.learnspace.controller;

import com.itech.learnspace.dto.ApiResponse;
import com.itech.learnspace.dto.HintUsedRequest;
import com.itech.learnspace.dto.MallRedeemRequest;
import com.itech.learnspace.dto.SubmitRequest;
import com.itech.learnspace.dto.VisitRequest;
import com.itech.learnspace.entity.LearnSubmission;
import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.exception.BusinessException;
import com.itech.learnspace.service.AvatarService;
import com.itech.learnspace.service.AuthService;
import com.itech.learnspace.service.DashboardService;
import com.itech.learnspace.service.LearnService;
import com.itech.learnspace.service.NotificationService;
import com.itech.learnspace.service.ParkService;
import com.itech.learnspace.service.PointsMallService;
import com.itech.learnspace.service.PretestG4Service;
import com.itech.learnspace.service.PretestG6Service;
import com.itech.learnspace.service.ScaffoldService;
import com.itech.learnspace.service.SseService;
import com.itech.learnspace.service.UnitQuizService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/learn")
public class LearnController {

    private final LearnService learnService;
    private final AuthService authService;
    private final NotificationService notificationService;
    private final ParkService parkService;
    private final PretestG4Service pretestG4Service;
    private final PretestG6Service pretestG6Service;
    private final UnitQuizService unitQuizService;
    private final SseService sseService;
    private final DashboardService dashboardService;
    private final PointsMallService pointsMallService;
    private final ScaffoldService scaffoldService;
    private final AvatarService avatarService;

    public LearnController(LearnService learnService, AuthService authService,
                           NotificationService notificationService, ParkService parkService,
                           PretestG4Service pretestG4Service, PretestG6Service pretestG6Service,
                           UnitQuizService unitQuizService,
                           SseService sseService, DashboardService dashboardService,
                           PointsMallService pointsMallService, ScaffoldService scaffoldService,
                           AvatarService avatarService) {
        this.learnService = learnService;
        this.authService = authService;
        this.notificationService = notificationService;
        this.parkService = parkService;
        this.pretestG4Service = pretestG4Service;
        this.pretestG6Service = pretestG6Service;
        this.unitQuizService = unitQuizService;
        this.sseService = sseService;
        this.dashboardService = dashboardService;
        this.pointsMallService = pointsMallService;
        this.scaffoldService = scaffoldService;
        this.avatarService = avatarService;
    }

    @PostMapping("/submit")
    public ApiResponse<LearnSubmission> submit(@RequestBody SubmitRequest request) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可提交");
        }
        return ApiResponse.ok("提交成功", learnService.submit(request, user.getId()));
    }

    @PostMapping("/visit")
    public ApiResponse<String> visit(@RequestBody VisitRequest request) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可记录访问");
        }
        learnService.recordVisit(request, user.getId());
        return ApiResponse.ok("记录成功", "ok");
    }

    @GetMapping("/records")
    public ApiResponse<Map<String, Object>> myRecords() {
        SysUser user = authService.currentUser();
        return ApiResponse.ok(learnService.getMyRecords(user.getId()));
    }

    @GetMapping("/records/lesson/{lessonId}")
    public ApiResponse<Map<String, Object>> lessonRecords(@PathVariable Long lessonId) {
        SysUser user = authService.currentUser();
        if (!canViewStudentPage(user)) {
            throw new BusinessException(403, "仅学生可查看");
        }
        Map<String, Object> records = learnService.getLessonRecords(lessonId, user.getId());
        if (!"STUDENT".equals(user.getRole())) {
            records.put("preview", Boolean.TRUE);
        }
        return ApiResponse.ok(records);
    }

    /** 学生登录后获取班级当前课时 */
    @GetMapping("/current-lesson")
    public ApiResponse<Map<String, Object>> currentLesson() {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可访问");
        }
        return ApiResponse.ok(notificationService.getCurrentLessonForStudent(user.getId()));
    }

    /** 学生端 SSE：接收教师干预消息 */
    @GetMapping(value = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter studentSse() {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可连接");
        }
        return sseService.subscribeStudent(user.getId());
    }

    /** 拉取离线期间通知 */
    @GetMapping("/notifications")
    public ApiResponse<List<Map<String, Object>>> notifications(
            @RequestParam(required = false) Long since) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可访问");
        }
        return ApiResponse.ok(notificationService.getNotificationsSince(user.getId(), since));
    }

    /** 教师一键关闭后，学生端无论停在哪个页面都要看到下课提示 */
    @GetMapping("/class-dismiss")
    public ApiResponse<Map<String, Object>> classDismiss() {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可访问");
        }
        return ApiResponse.ok(parkService.classDismissStatus(user.getId()));
    }

    /** 游学乐园：当前状态（是否可申请 / 是否已解锁） */
    @GetMapping("/park/status")
    public ApiResponse<Map<String, Object>> parkStatus() {
        SysUser user = authService.currentUser();
        if (!canViewStudentPage(user)) {
            throw new BusinessException(403, "仅学生可访问");
        }
        if (!"STUDENT".equals(user.getRole())) {
            return ApiResponse.ok(parkService.previewStatus());
        }
        return ApiResponse.ok(parkService.getStatus(user.getId()));
    }

    /** 游学乐园：学生提交开启申请 */
    @PostMapping("/park/apply")
    public ApiResponse<Map<String, Object>> parkApply() {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可申请");
        }
        return ApiResponse.ok("申请已提交", parkService.apply(user.getId()));
    }

    /** 游学乐园：记录一次游玩时长 */
    @PostMapping("/park/play")
    public ApiResponse<Map<String, Object>> parkPlay(@RequestBody Map<String, Object> body) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可记录游玩");
        }
        String gameId = body.get("gameId") == null ? "" : String.valueOf(body.get("gameId"));
        Integer seconds = null;
        Object raw = body.get("durationSeconds");
        if (raw instanceof Number) {
            seconds = ((Number) raw).intValue();
        } else if (raw != null) {
            try {
                seconds = Integer.parseInt(String.valueOf(raw));
            } catch (NumberFormatException ignored) {
                seconds = 0;
            }
        }
        return ApiResponse.ok(parkService.recordPlay(user.getId(), gameId, seconds));
    }

    @PostMapping("/pretest/g4")
    public ApiResponse<Map<String, Object>> submitPretestG4(@RequestBody(required = false) Map<String, Object> body) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可提交前测");
        }
        return ApiResponse.ok("提交成功", pretestG4Service.submit(user, body));
    }

    @GetMapping("/pretest/g4/mine")
    public ApiResponse<Map<String, Object>> myPretestG4() {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可查看");
        }
        return ApiResponse.ok(pretestG4Service.mySubmission(user.getId()));
    }

    @PostMapping("/pretest/g6")
    public ApiResponse<Map<String, Object>> submitPretestG6(@RequestBody(required = false) Map<String, Object> body) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可提交前测");
        }
        return ApiResponse.ok("提交成功", pretestG6Service.submit(user, body));
    }

    @GetMapping("/pretest/g6/mine")
    public ApiResponse<Map<String, Object>> myPretestG6() {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可查看");
        }
        return ApiResponse.ok(pretestG6Service.mySubmission(user.getId()));
    }

    /** 单元小测：试卷 + 本人提交/等级（不含分数） */
    @GetMapping("/unit-quiz/{lessonId}")
    public ApiResponse<Map<String, Object>> unitQuiz(@PathVariable Long lessonId) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可作答单元小测");
        }
        return ApiResponse.ok(unitQuizService.studentBundle(lessonId, user));
    }

    @PostMapping("/unit-quiz/{lessonId}/submit")
    public ApiResponse<Map<String, Object>> submitUnitQuiz(@PathVariable Long lessonId,
                                                           @RequestBody(required = false) Map<String, Object> body) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可提交单元小测");
        }
        return ApiResponse.ok("提交成功", unitQuizService.submit(lessonId, user, body));
    }

    /** 单元小测学习建议：错题解析 + 个性化建议（不含总分） */
    @GetMapping("/unit-quiz/{lessonId}/advice")
    public ApiResponse<Map<String, Object>> unitQuizAdvice(@PathVariable Long lessonId) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可查看学习建议");
        }
        return ApiResponse.ok(unitQuizService.studentAdvice(lessonId, user));
    }

    /** 班级学习大屏：本班排行 + 本课环节完成人数 */
    @GetMapping("/class-screen")
    public ApiResponse<Map<String, Object>> classScreen(@RequestParam Long lessonId) {
        SysUser user = authService.currentUser();
        if (!canViewStudentPage(user)) {
            throw new BusinessException(403, "仅学生可查看");
        }
        if (!"STUDENT".equals(user.getRole())) {
            return ApiResponse.ok(dashboardService.buildTeacherClassScreen(user.getId(), lessonId));
        }
        if (user.getClassId() == null) {
            throw new BusinessException("当前账号未绑定班级");
        }
        return ApiResponse.ok(dashboardService.buildStudentClassScreen(user.getClassId(), lessonId, user.getId()));
    }

    @GetMapping("/mall")
    public ApiResponse<Map<String, Object>> mall() {
        SysUser user = authService.currentUser();
        if (!canViewStudentPage(user)) {
            throw new BusinessException(403, "仅学生可查看");
        }
        if (!"STUDENT".equals(user.getRole())) {
            return ApiResponse.ok(pointsMallService.previewMall(user));
        }
        return ApiResponse.ok(pointsMallService.studentMall(user));
    }

    @GetMapping("/lesson-content")
    public ApiResponse<Map<String, Object>> lessonContent(@RequestParam Long lessonId) {
        SysUser user = authService.currentUser();
        if (!canViewStudentPage(user)) {
            throw new BusinessException(403, "仅学生可查看");
        }
        return ApiResponse.ok(scaffoldService.studentLessonContent(user, lessonId));
    }

    @PostMapping("/hint-used")
    public ApiResponse<Map<String, Object>> hintUsed(@RequestBody HintUsedRequest request) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可上报");
        }
        return ApiResponse.ok(scaffoldService.hintUsed(user, request));
    }

    @GetMapping("/avatar")
    public ApiResponse<Map<String, Object>> avatar() {
        SysUser user = authService.currentUser();
        if (!canViewStudentPage(user)) {
            throw new BusinessException(403, "仅学生可查看");
        }
        if (!"STUDENT".equals(user.getRole())) {
            return ApiResponse.ok(avatarService.preview(user));
        }
        return ApiResponse.ok(avatarService.profile(user));
    }

    @PostMapping("/avatar/figure")
    public ApiResponse<Map<String, Object>> avatarFigure(@RequestBody Map<String, String> body) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可设置");
        }
        String figure = body == null ? null : body.get("figure");
        return ApiResponse.ok(avatarService.chooseFigure(user, figure));
    }

    @PostMapping("/avatar/equip")
    public ApiResponse<Map<String, Object>> avatarEquip(@RequestBody Map<String, String> body) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可装扮");
        }
        String itemId = body == null ? null : body.get("itemId");
        return ApiResponse.ok(avatarService.equip(user, itemId));
    }

    @PostMapping("/mall/redeem")
    public ApiResponse<Map<String, Object>> mallRedeem(@RequestBody MallRedeemRequest request) {
        SysUser user = authService.currentUser();
        if (!"STUDENT".equals(user.getRole())) {
            throw new BusinessException(403, "仅学生可兑换");
        }
        return ApiResponse.ok("申请成功", pointsMallService.redeem(user, request));
    }

    private boolean canViewStudentPage(SysUser user) {
        String role = user.getRole();
        return "STUDENT".equals(role) || "TEACHER".equals(role) || "ADMIN".equals(role);
    }
}
