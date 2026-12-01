package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * wf_definition 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_definition")
public class WfDefinition extends BaseEntity {

    /** 流程编码，如 `MAJOR_TRANSFER` */
    private String flowCode;

    /** 流程名称 */
    private String flowName;

    /** 业务类型，与申请业务表一一对应 */
    private String businessType;

    /** 版本号 */
    private Integer versionNo;

    /** 说明 */
    private String description;

    /** 1 启用 / 0 停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
