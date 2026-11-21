package com.xiaokan.user.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.user.domain.dto.LoginDTO;
import com.xiaokan.user.domain.entity.User;
import com.xiaokan.user.domain.vo.LoginVO;
import com.xiaokan.user.mapper.UserMapper;
import com.xiaokan.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;

    private static final String DEFAULT_AVATAR = "https://mental-health-1234.oss-cn-hangzhou.aliyuncs.com/%E5%BE%AE%E4%BF%A1%E5%9B%BE%E7%89%87_2026-11-21_165605_430.jpg";

    @Override
    public LoginVO login(LoginDTO loginDTO) {
        if (loginDTO.getUsername().isBlank()) {
            throw new BusinessException(ErrorCode.USERNAME_OR_PASSWORD_ERROR);
        }
        if (loginDTO.getPassword().isBlank()) {
            throw new BusinessException(ErrorCode.USERNAME_OR_PASSWORD_ERROR);
        }

        User user = userMapper.selectOne(
                Wrappers.lambdaQuery(User.class).eq(User::getUsername, loginDTO.getUsername())
        );
        if (user == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "用户不存在");
        }
        String password = slatPassword(loginDTO.getPassword());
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

    /**
     * 对密码进行加盐处理
     * @param password 密码
     *
     * @return 加盐处理后的密码
     */
    private String slatPassword(String password) {
        String slat = "lingshu";
        return DigestUtils.md5DigestAsHex((slat + password).getBytes());
    }
}
