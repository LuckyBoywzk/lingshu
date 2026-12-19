package com.xiaokan.user.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.user.controller.request.AddUserRequest;
import com.xiaokan.user.controller.request.UpdateUserRequest;
import com.xiaokan.user.controller.request.UserPageRequest;
import com.xiaokan.user.dao.entity.UserDO;
import com.xiaokan.user.controller.vo.UserVO;
import com.xiaokan.user.dao.mapper.UserMapper;
import com.xiaokan.user.service.UserService;
import com.xiaokan.util.PwdUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;

    @Override
    public UserVO getUserInfo(String userId) {
        UserDO user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return UserVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .role(user.getRole())
                .avatar(user.getAvatar())
                .createTime(user.getCreateTime())
                .updateTime(user.getUpdateTime())
                .build();
    }

    @Override
    public IPage<UserVO> getUserList(UserPageRequest userPageRequest) {
        Page<UserDO> page = new Page<>(userPageRequest.getCurrent(), userPageRequest.getSize());
        Page<UserDO> userPage = userMapper.selectPage(page,
                Wrappers.lambdaQuery(UserDO.class)
                        .eq(UserDO::getDeleted, 0)
                        .and(w -> w
                                .like(UserDO::getUsername, userPageRequest.getKeyword())
                                .or()
                                .like(UserDO::getRole, userPageRequest.getKeyword())
                        )
                        .orderByAsc(UserDO::getCreateTime));
        return userPage.convert(user -> UserVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .role(user.getRole())
                .avatar(user.getAvatar())
                .createTime(user.getCreateTime())
                .updateTime(user.getUpdateTime())
                .build());
    }

    @Override
    public void addUser(AddUserRequest addUserRequest) {
        if (addUserRequest.getUsername() == null || addUserRequest.getUsername().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "用户名不能为空");
        }
        if (addUserRequest.getPassword() == null || addUserRequest.getPassword().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "密码不能为空");
        }
        if (addUserRequest.getRole() == null || addUserRequest.getRole().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色不能为空");
        }

        UserDO user = new UserDO();
        user.setUsername(addUserRequest.getUsername());
        user.setPassword(PwdUtils.slatPassword(addUserRequest.getPassword()));
        user.setRole(addUserRequest.getRole());
        int row = userMapper.insert(user);
        if (row < 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    @Override
    public void updateUser(String id, UpdateUserRequest updateUserRequest) {
        UserDO user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "用户不存在");
        }
        if (updateUserRequest.getPassword() == null || updateUserRequest.getPassword().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "密码不能为空");
        }
        if (updateUserRequest.getRole() == null || updateUserRequest.getRole().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色不能为空");
        }
        user.setPassword(PwdUtils.slatPassword(updateUserRequest.getPassword()));
        user.setRole(updateUserRequest.getRole());
        int row = userMapper.updateById(user);
        if (row < 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    @Override
    public void deleteUser(String id) {
        UserDO user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "用户不存在");
        }
        int row = userMapper.deleteById(id);
        if (row < 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
