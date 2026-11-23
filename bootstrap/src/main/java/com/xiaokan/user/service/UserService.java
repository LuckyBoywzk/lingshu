package com.xiaokan.user.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.user.controller.request.AddUserRequest;
import com.xiaokan.user.controller.request.UpdateUserRequest;
import com.xiaokan.user.controller.request.UserPageRequest;
import com.xiaokan.user.controller.vo.UserVO;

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
     * @param userPageRequest 用户分页参数
     * @return 用户列表
     */
    IPage<UserVO> getUserList(UserPageRequest userPageRequest);

    /**
     * 添加用户
     *
     * @param addUserRequest 添加用户参数
     */
    void addUser(AddUserRequest addUserRequest);

    /**
     * 更新用户信息
     *
     * @param id             用户 ID
     * @param updateUserRequest 更新用户参数
     */
    void updateUser(String id, UpdateUserRequest updateUserRequest);

    /**
     * 删除用户
     *
     * @param id 用户 ID
     */
    void deleteUser(String id);
}
