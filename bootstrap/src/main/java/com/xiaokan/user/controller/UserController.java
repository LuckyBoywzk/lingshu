package com.xiaokan.user.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.common.UserContext;
import com.xiaokan.user.controller.request.AddUserRequest;
import com.xiaokan.user.controller.request.UpdateUserRequest;
import com.xiaokan.user.controller.request.UserPageRequest;
import com.xiaokan.user.controller.vo.UserVO;
import com.xiaokan.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 用户控制器
 */
@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/user/me")
    public Result<UserVO> getUserInfo() {
        String userId = UserContext.getUserId();

        UserVO userVO = userService.getUserInfo(userId);
        return Results.success(userVO);
    }

    @GetMapping("/user/list")
    public Result<IPage<UserVO>> getUserList(UserPageRequest userPageRequest) {
        StpUtil.checkRole("admin");
        IPage<UserVO> page = userService.getUserList(userPageRequest);
        return Results.success(page);
    }

    @PostMapping("/user/add")
    public Result<Void> addUser(@RequestBody AddUserRequest addUserRequest) {
        StpUtil.checkRole("admin");
        userService.addUser(addUserRequest);
        return Results.success();
    }

    @PutMapping("/user/{id}")
    public Result<Void> updateUser(@PathVariable String id, @RequestBody UpdateUserRequest updateUserRequest) {
        StpUtil.checkRole("admin");
        userService.updateUser(id, updateUserRequest);
        return Results.success();
    }

    @DeleteMapping("/user/{id}")
    public Result<Void> deleteUser(@PathVariable String id) {
        StpUtil.checkRole("admin");
        userService.deleteUser(id);
        return Results.success();
    }
}
