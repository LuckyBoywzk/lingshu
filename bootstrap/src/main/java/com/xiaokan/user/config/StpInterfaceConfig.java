package com.xiaokan.user.config;

import cn.dev33.satoken.stp.StpInterface;
import com.xiaokan.user.dao.entity.UserDO;
import com.xiaokan.user.dao.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * 自定义权限加载接口配置
 */
@Component
@RequiredArgsConstructor
public class StpInterfaceConfig implements StpInterface {

    private final UserMapper userMapper;

    /**
     * 返回一个账号所拥有的权限码列表
     *
     * @param loginId  账号id
     * @param loginType 账号类型
     * @return 权限码列表
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return Collections.emptyList();
    }

    /**
     * 返回一个账号所拥有的角色列表
     *
     * @param loginId  账号id
     * @param loginType 账号类型
     * @return 角色列表
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        if (loginId == null) {
            return Collections.emptyList();
        }
        UserDO user = userMapper.selectById(loginId.toString());
        if (user == null || user.getRole() == null) {
            return Collections.emptyList();
        }
        return List.of(user.getRole());
    }
}
