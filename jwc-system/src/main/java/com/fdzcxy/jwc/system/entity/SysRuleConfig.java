package com.fdzcxy.jwc.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 规则参数配置。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_rule_config")
public class SysRuleConfig extends BaseEntity {

    private String ruleGroup;
    private String configKey;
    private String configName;
    private String configValue;
    private String valueType;
    private String unit;
    private Long effectiveTermId;
    private LocalDate effectiveDate;
    private Integer version;
    private Integer editable;
    private Integer status;
    private String remark;
}