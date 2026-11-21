package com.xiaokan.user.service;

import com.xiaokan.user.domain.dto.LoginDTO;
import com.xiaokan.user.domain.vo.LoginVO;

public interface AuthService {
    /**
     * 登录
     *
     * @param loginDTO 登录参数
     * @return 登录结果
     */
    LoginVO login(LoginDTO loginDTO);

    /**
     * 登出
     */
    void logout();
}
