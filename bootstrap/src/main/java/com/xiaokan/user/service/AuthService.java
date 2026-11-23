package com.xiaokan.user.service;

import com.xiaokan.user.controller.request.LoginRequest;
import com.xiaokan.user.controller.vo.LoginVO;

public interface AuthService {
    /**
     * 登录
     *
     * @param loginRequest 登录参数
     * @return 登录结果
     */
    LoginVO login(LoginRequest loginRequest);

    /**
     * 登出
     */
    void logout();
}
