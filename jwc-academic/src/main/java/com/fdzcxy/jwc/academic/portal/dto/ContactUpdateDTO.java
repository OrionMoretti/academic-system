package com.fdzcxy.jwc.academic.portal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 联系方式修改入参。学号、工号、姓名、身份证等身份字段不开放修改。
 * 三项全空时由 Service 抛 40001。
 */
@Data
public class ContactUpdateDTO {

    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱过长")
    private String email;

    @Size(max = 255, message = "住址过长")
    private String address;
}