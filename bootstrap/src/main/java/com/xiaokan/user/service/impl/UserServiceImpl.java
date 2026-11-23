package com.xiaokan.user.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaokan.error.BusinessException;
import com.xiaokan.error.ErrorCode;
import com.xiaokan.user.domain.dto.AddUserDTO;
import com.xiaokan.user.domain.dto.UpdateUserDTO;
import com.xiaokan.user.domain.dto.UserPageDTO;
import com.xiaokan.user.domain.entity.UserDO;
import com.xiaokan.user.domain.vo.UserVO;
import com.xiaokan.user.mapper.UserMapper;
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
                .username(user.getUsername())
                .role(user.getRole())
                .avatar(user.getAvatar())
                .build();
    }

    @Override
    public IPage<UserVO> getUserList(UserPageDTO userPageDTO) {
        Page<UserDO> page = new Page<>(userPageDTO.getPageNumber(), userPageDTO.getPageSize());
        Page<UserDO> userPage = userMapper.selectPage(page,
                Wrappers.lambdaQuery(UserDO.class)
                        .like(UserDO::getUsername, userPageDTO.getKeyword())
                        .or()
                        .like(UserDO::getRole, userPageDTO.getKeyword())
                        .orderByAsc(UserDO::getCreateTime));
        return userPage.convert(user -> UserVO.builder()
                .username(user.getUsername())
                .role(user.getRole())
                .avatar(user.getAvatar())
                .build());
    }

    @Override
    public void addUser(AddUserDTO addUserDTO) {
        if (addUserDTO.getUsername() == null || addUserDTO.getUsername().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "用户名不能为空");
        }
        if (addUserDTO.getPassword() == null || addUserDTO.getPassword().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "密码不能为空");
        }
        if (addUserDTO.getRole() == null || addUserDTO.getRole().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色不能为空");
        }

        UserDO user = new UserDO();
        user.setUsername(addUserDTO.getUsername());
        user.setPassword(PwdUtils.slatPassword(addUserDTO.getPassword()));
        user.setRole(addUserDTO.getRole());
        int row = userMapper.insert(user);
        if (row < 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    @Override
    public void updateUser(String id, UpdateUserDTO updateUserDTO) {
        UserDO user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "用户不存在");
        }
        if (updateUserDTO.getPassword() == null || updateUserDTO.getPassword().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "密码不能为空");
        }
        if (updateUserDTO.getRole() == null || updateUserDTO.getRole().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色不能为空");
        }
        user.setPassword(PwdUtils.slatPassword(updateUserDTO.getPassword()));
        user.setRole(updateUserDTO.getRole());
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
