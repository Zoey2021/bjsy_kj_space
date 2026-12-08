package com.itech.learnspace.controller;

import com.itech.learnspace.dto.ApiResponse;
import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.exception.BusinessException;
import com.itech.learnspace.service.AccountAccessService;
import com.itech.learnspace.service.AuthService;
import com.itech.learnspace.service.LearningInsightsService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 评价中心 · 学情看板教师 API。
 */
@RestController
@RequestMapping("/api/teacher/learning-insights")
public class LearningInsightsController {

    private final LearningInsightsService learningInsightsService;
    private final AuthService authService;
    private final AccountAccessService accountAccessService;

    public LearningInsightsController(LearningInsightsService learningInsightsService,
                                      AuthService authService,
                                      AccountAccessService accountAccessService) {
        this.learningInsightsService = learningInsightsService;
        this.authService = authService;
        this.accountAccessService = accountAccessService;
    }

    private SysUser checkTeacher() {
        SysUser user = authService.currentUser();
        if (!"TEACHER".equals(user.getRole()) && !"ADMIN".equals(user.getRole())) {
            throw new BusinessException(403, "仅教师可操作");
        }
        accountAccessService.assertClassData(user);
        return user;
    }

    @GetMapping("/lessons")
    public ApiResponse<List<Map<String, Object>>> lessons() {
        checkTeacher();
        return ApiResponse.ok(learningInsightsService.listLessons());
    }

    @GetMapping("/{lessonId}")
    public ApiResponse<Map<String, Object>> diagnose(@PathVariable Long lessonId,
                                                     @RequestParam Long classId) {
        SysUser teacher = checkTeacher();
        return ApiResponse.ok(learningInsightsService.diagnose(
                lessonId, classId, teacher.getId(), teacher.getRole()));
    }

    /** 学生层面：查看单个学生在该课时的学习数据 */
    @GetMapping("/{lessonId}/students/{studentId}")
    public ApiResponse<Map<String, Object>> studentDetail(@PathVariable Long lessonId,
                                                          @PathVariable Long studentId,
                                                          @RequestParam Long classId) {
        SysUser teacher = checkTeacher();
        return ApiResponse.ok(learningInsightsService.studentDetail(
                lessonId, classId, studentId, teacher.getId(), teacher.getRole()));
    }

    @GetMapping("/{lessonId}/export")
    public ResponseEntity<Resource> export(@PathVariable Long lessonId,
                                           @RequestParam Long classId) {
        SysUser teacher = checkTeacher();
        return learningInsightsService.export(lessonId, classId, teacher.getId(), teacher.getRole());
    }
}
