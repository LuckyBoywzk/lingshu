package com.xiaokan.user.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.user.controller.request.LoginRequest;
import com.xiaokan.user.dao.entity.UserDO;
import com.xiaokan.user.controller.vo.LoginVO;
import com.xiaokan.user.dao.mapper.UserMapper;
import com.xiaokan.user.service.AuthService;
import com.xiaokan.util.PwdUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;

    private static final String DEFAULT_AVATAR = "https://static.deepseek.com/user-avatar/yoQyEO7rbu11QYvFMDP-oJjt";

    @Override
    public LoginVO login(LoginRequest loginRequest) {
        if (loginRequest.getUsername().isBlank()) {
            throw new BusinessException(ErrorCode.USERNAME_OR_PASSWORD_ERROR);
        }
        if (loginRequest.getPassword().isBlank()) {
            throw new BusinessException(ErrorCode.USERNAME_OR_PASSWORD_ERROR);
        }

        UserDO user = userMapper.selectOne(
                Wrappers.lambdaQuery(UserDO.class)
                        .eq(UserDO::getUsername, loginRequest.getUsername())
                        .eq(UserDO::getDeleted, 0)
        );
        if (user == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "用户不存在");
        }
        String password = PwdUtils.slatPassword(loginRequest.getPassword());
        if (!user.getPassword().equals(password)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "密码错误");
        }

        StpUtil.login(user.getId());

        return LoginVO.builder()
                .username(user.getUsername())
                .token(StpUtil.getTokenValue())
                .avatar(user.getAvatar() == null ? DEFAULT_AVATAR : user.getAvatar())
                .build();
    }

    @Override
    public void logout() {
        StpUtil.logout();
    }
}
