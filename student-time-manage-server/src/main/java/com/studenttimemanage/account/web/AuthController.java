package com.studenttimemanage.account.web;

import com.studenttimemanage.account.service.AccountService;
import com.studenttimemanage.common.web.ApiResponse;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 登录入口：微信小程序免密、Android 手机号密码 / 设备标识首登。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AccountService accountService;

    public AuthController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping("/login/wechat")
    public ApiResponse<Map<String, Object>> loginWechat(@Validated @RequestBody WechatLoginRequest req) {
        AccountService.AuthResult result = accountService.loginWechat(req.code(), req.nickname(), req.avatarUrl());
        return ApiResponse.ok(buildBody(result));
    }

    @PostMapping("/login/android")
    public ApiResponse<Map<String, Object>> loginAndroid(@RequestBody AndroidLoginRequest req) {
        AccountService.AuthResult result = accountService.loginAndroid(
                req.phone(), req.password(), req.nickname(), req.deviceId());
        return ApiResponse.ok(buildBody(result));
    }

    private Map<String, Object> buildBody(AccountService.AuthResult result) {
        Map<String, Object> body = new HashMap<>();
        body.put("token", result.token());
        body.put("user", Map.of(
                "id", result.userId(),
                "nickname", result.nickname() == null ? "" : result.nickname(),
                "avatarUrl", result.avatarUrl() == null ? "" : result.avatarUrl()));
        if (result.member() != null) {
            var m = result.member();
            body.put("member", Map.of(
                    "familyId", m.familyId(),
                    "userId", m.userId(),
                    "role", m.role(),
                    "status", m.status(),
                    "alias", m.alias() == null ? "" : m.alias()));
        }
        return body;
    }

    public record WechatLoginRequest(@NotBlank String code, String nickname, String avatarUrl) {
    }

    public record AndroidLoginRequest(String phone, String password, String nickname, String deviceId) {
    }
}
