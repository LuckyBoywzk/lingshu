package com.xiaokan.user.controller;

import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.user.controller.request.LoginRequest;
import com.xiaokan.user.controller.vo.LoginVO;
import com.xiaokan.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证控制器
 */
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/auth/login")
    public Result<LoginVO> login(@RequestBody LoginRequest loginRequest) {
        LoginVO loginVO = authService.login(loginRequest);
        return Results.success(loginVO);
    }

    @PostMapping("/auth/logout")
    public Result<Void> logout() {
        authService.logout();
        return Results.success();
    }
}
