package com.fdzcxy.jwc.academic.cms.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 办事指南实体，对应 cms_guide。
 * status：1 上架 / 0 下架。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("cms_guide")
public class CmsGuide extends BaseEntity {

    private String title;
    private String category;
    private String content;
    private Integer sortNo;
    private Integer status;
    private Long publisherId;
    private LocalDateTime publishTime;
    private String remark;
}