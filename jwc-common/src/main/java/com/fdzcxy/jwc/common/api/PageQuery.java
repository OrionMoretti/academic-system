package com.fdzcxy.jwc.common.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serializable;

/**
 * 统一分页入参。默认 10 条/页，最大 100 条，防止一次拖全表。
 */
@Data
public class PageQuery implements Serializable {

    @Min(value = 1, message = "页码不能小于 1")
    private Integer pageNum = 1;

    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页条数不能超过 100")
    private Integer pageSize = 10;

    /** 排序字段由后端白名单校验，禁止直接拼 SQL */
    private String orderBy;
    private String orderDirection = "asc";
}