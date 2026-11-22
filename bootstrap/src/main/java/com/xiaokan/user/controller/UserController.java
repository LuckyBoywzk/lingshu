package com.xiaokan.user.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaokan.common.Result;
import com.xiaokan.common.Results;
import com.xiaokan.common.UserContext;
import com.xiaokan.user.domain.dto.AddUserDTO;
import com.xiaokan.user.domain.dto.UpdateUserDTO;
import com.xiaokan.user.domain.dto.UserPageDTO;
import com.xiaokan.user.domain.vo.UserVO;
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
    public Result<IPage<UserVO>> getUserList(UserPageDTO userPageDTO) {
        StpUtil.checkRole("admin");
        IPage<UserVO> page = userService.getUserList(userPageDTO);
        return Results.success(page);
    }

    @PostMapping("/user/add")
    public Result<Void> addUser(@RequestBody AddUserDTO addUserDTO) {
        StpUtil.checkRole("admin");
        userService.addUser(addUserDTO);
        return Results.success();
    }

    @PutMapping("/user/{id}")
    public Result<Void> updateUser(@PathVariable String id, @RequestBody UpdateUserDTO updateUserDTO) {
        StpUtil.checkRole("admin");
        userService.updateUser(id, updateUserDTO);
        return Results.success();
    }

    @DeleteMapping("/user/{id}")
    public Result<Void> deleteUser(@PathVariable String id) {
        StpUtil.checkRole("admin");
        userService.deleteUser(id);
        return Results.success();
    }
}
