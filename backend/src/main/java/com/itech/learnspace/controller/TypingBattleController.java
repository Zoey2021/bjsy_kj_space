package com.itech.learnspace.controller;

import com.itech.learnspace.dto.ApiResponse;
import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.service.AuthService;
import com.itech.learnspace.service.TypingBattleService;
import com.itech.learnspace.exception.BusinessException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class TypingBattleController {

    private final AuthService authService;
    private final TypingBattleService typingBattleService;

    public TypingBattleController(AuthService authService, TypingBattleService typingBattleService) {
        this.authService = authService;
        this.typingBattleService = typingBattleService;
    }

    @GetMapping("/api/learn/typing-battle/settings")
    public ApiResponse<Map<String, Object>> settings() {
        return ApiResponse.ok(typingBattleService.settingsFor(authService.currentUser()));
    }

    @PutMapping("/api/learn/typing-battle/teacher/settings")
    public ApiResponse<Map<String, Object>> saveSettings(@RequestBody Map<String, Object> body) {
        requireTeacher();
        return ApiResponse.ok("已保存", typingBattleService.saveSettings(body));
    }

    @PostMapping("/api/learn/typing-battle/score")
    public ApiResponse<Map<String, Object>> submit(@RequestBody Map<String, Object> body) {
        SysUser user = authService.currentUser();
        return ApiResponse.ok(typingBattleService.submit(user, body));
    }

    @GetMapping("/api/learn/typing-battle/board")
    public ApiResponse<Map<String, Object>> board(@RequestParam(required = false) Long classId) {
        SysUser user = authService.currentUser();
        return ApiResponse.ok(typingBattleService.boardFor(user, classId));
    }

    private void requireTeacher() {
        SysUser user = authService.currentUser();
        if (user == null || !("TEACHER".equals(user.getRole()) || "ADMIN".equals(user.getRole()))) {
            throw new BusinessException(403, "仅教师可操作");
        }
    }
}
