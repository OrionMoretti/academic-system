package com.fdzcxy.jwc.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 规则参数修改留痕。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_rule_config_log")
public class SysRuleConfigLog extends BaseEntity {

    private Long configId;
    private String configKey;
    private String oldValue;
    private String newValue;
    private String changeReason;
    private Long effectiveTermId;
    private Long operatorId;
    private LocalDateTime operateTime;
}