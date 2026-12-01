package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * wf_node_definition 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_node_definition")
public class WfNodeDefinition extends BaseEntity {

    /** 流程定义 */
    private Long definitionId;

    /** 节点编码，如 `DEPT_REVIEW`、`ACADEMIC_REVIEW`、`END` */
    private String nodeCode;

    /** 节点名称 */
    private String nodeName;

    /** 节点顺序，从 1 开始 */
    private Integer nodeOrder;

    /** APPROVE 审批 / END 结束 */
    private String nodeType;

    /** ROLE 按角色 / DEPT_ROLE 按系部+角色 / USER 指定人 */
    private String approverType;

    /** 角色编码/用户 ID 列表 */
    private String approverValue;

    /** 是否允许申请人撤回；1 是 / 0 否 */
    private Integer allowWithdraw;

    /** 超时催办小时数 */
    private Integer timeoutHours;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
