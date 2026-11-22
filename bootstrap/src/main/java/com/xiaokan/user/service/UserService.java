package com.xiaokan.user.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.user.domain.dto.AddUserDTO;
import com.xiaokan.user.domain.dto.UpdateUserDTO;
import com.xiaokan.user.domain.dto.UserPageDTO;
import com.xiaokan.user.domain.vo.UserVO;

public interface UserService {
    /**
     * 根据用户 ID 获取用户信息
     *
     * @param userId 用户 ID
     * @return 用户信息
     */
    UserVO getUserInfo(String userId);

    /**
     * 根据用户分页参数获取用户列表
     *
     * @param userPageDTO 用户分页参数
     * @return 用户列表
     */
    IPage<UserVO> getUserList(UserPageDTO userPageDTO);

    /**
     * 添加用户
     *
     * @param addUserDTO 添加用户参数
     */
    void addUser(AddUserDTO addUserDTO);

    /**
     * 更新用户信息
     *
     * @param id             用户 ID
     * @param updateUserDTO 更新用户参数
     */
    void updateUser(String id, UpdateUserDTO updateUserDTO);

    /**
     * 删除用户
     *
     * @param id 用户 ID
     */
    void deleteUser(String id);
}
