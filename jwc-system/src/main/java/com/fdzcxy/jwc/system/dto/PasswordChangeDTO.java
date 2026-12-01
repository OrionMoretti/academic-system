package com.fdzcxy.jwc.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改密码入参。
 * 新密码至少 6 位、最多 32 位，且不允许与旧密码相同。
 */
@Data
public class PasswordChangeDTO {

    @NotBlank(message = "旧密码不能为空")
    @Size(max = 64, message = "旧密码长度不正确")
    private String oldPassword;

    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 32, message = "新密码长度必须为 6～32 位")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "新密码必须同时包含字母和数字")
    private String newPassword;
}