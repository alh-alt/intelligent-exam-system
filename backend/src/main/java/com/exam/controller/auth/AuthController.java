package com.exam.controller.auth;

import com.exam.annotation.OperationLog;
import com.exam.common.Constants;
import com.exam.common.Result;
import com.exam.dto.LoginDTO;
import com.exam.dto.RegisterDTO;
import com.exam.service.TokenService;
import com.exam.service.UserService;
import com.exam.util.JwtUtil;
import com.exam.vo.LoginVO;
import com.exam.vo.UserVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.Map;

/**
 * 认证控制器
 */
@Api(tags = "认证管理")
@Validated
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired(required = false)
    private TokenService tokenService;

    @OperationLog(module = "认证管理", operation = "用户注册")
    @ApiOperation("用户注册")
    @PostMapping("/register")
    public Result<UserVO> register(@RequestBody @Valid RegisterDTO dto) {
        UserVO userVO = userService.register(
                dto.getUsername(), dto.getPassword(), dto.getRole(),
                dto.getRealName(), dto.getEmail(), dto.getPhone());
        return Result.success("注册成功", userVO);
    }

    @OperationLog(module = "认证管理", operation = "用户登录")
    @ApiOperation("用户登录")
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody @Valid LoginDTO loginDTO) {
        LoginVO loginVO = userService.login(loginDTO.getUsername(), loginDTO.getPassword());
        return Result.success("登录成功", loginVO);
    }

    @ApiOperation("获取当前用户信息")
    @GetMapping("/userInfo")
    public Result<UserVO> getUserInfo(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        UserVO userVO = userService.getUserInfo(userId);
        return Result.success(userVO);
    }

    @OperationLog(module = "认证管理", operation = "退出登录")
    @ApiOperation("退出登录")
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        if (tokenService != null) {
            String token = request.getHeader(Constants.TOKEN_HEADER);
            if (token != null && token.startsWith(Constants.TOKEN_PREFIX)) {
                token = token.substring(Constants.TOKEN_PREFIX.length());
                tokenService.blacklist(token, jwtUtil.getExpiration());
            }
        }
        return Result.success("退出成功", null);
    }

    @OperationLog(module = "认证管理", operation = "修改密码")
    @ApiOperation("修改密码")
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        userService.changePassword(userId, body.get("oldPassword"), body.get("newPassword"));
        return Result.success("密码修改成功", null);
    }

    @OperationLog(module = "认证管理", operation = "更新个人信息")
    @ApiOperation("更新个人信息")
    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        UserVO vo = userService.updateProfile(userId,
                body.get("realName"), body.get("email"), body.get("phone"));
        return Result.success("更新成功", vo);
    }
}
