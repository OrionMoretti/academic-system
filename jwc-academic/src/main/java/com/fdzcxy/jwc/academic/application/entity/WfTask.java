package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/**
 * wf_task 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_task")
public class WfTask extends BaseEntity {

    /** 流程实例 */
    private Long instanceId;

    /** 节点编码 */
    private String nodeCode;

    /** 节点顺序 */
    private Integer nodeOrder;

    /** 审批人；角色池待认领时为空 */
    private Long assigneeId;

    /** 审批角色 */
    private String assigneeRole;

    /** 审批人部门 */
    private Long assigneeDeptId;

    /** PENDING / APPROVED / REJECTED / TRANSFERRED / CANCELED */
    private String status;

    /** 审批意见 */
    private String comment;

    /** 处理时间 */
    private LocalDateTime handleTime;

    /** 处理截止时间，用于超时提醒 */
    private LocalDateTime deadlineTime;

    /** 备注 */
    private String remark;
}
