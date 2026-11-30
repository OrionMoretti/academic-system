package com.fdzcxy.jwc.system.vo;

import lombok.Data;

import java.util.List;

/**
 * 登录结果。/me 接口复用该结构，token 为 null，避免重复下发。
 */
@Data
public class LoginVO {

    private Long userId;
    private String username;
    private String realName;
    private String userType;
    private List<String> roles;
    private String token;
    private Long expireSeconds;
}