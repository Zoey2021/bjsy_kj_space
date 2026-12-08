package com.itech.learnspace.controller;

import com.itech.learnspace.dto.ApiResponse;
import com.itech.learnspace.entity.SysUser;
import com.itech.learnspace.service.AuthService;
import com.itech.learnspace.service.PythonLabService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class PythonLabController {

    private final AuthService authService;
    private final PythonLabService pythonLabService;

    public PythonLabController(AuthService authService, PythonLabService pythonLabService) {
        this.authService = authService;
        this.pythonLabService = pythonLabService;
    }

    @GetMapping("/api/learn/python-lab/code")
    public ApiResponse<Map<String, Object>> load() {
        SysUser user = authService.currentUser();
        return ApiResponse.ok(pythonLabService.load(user));
    }

    @PostMapping("/api/learn/python-lab/code")
    public ApiResponse<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        SysUser user = authService.currentUser();
        return ApiResponse.ok("已保存", pythonLabService.save(user, body));
    }
}
