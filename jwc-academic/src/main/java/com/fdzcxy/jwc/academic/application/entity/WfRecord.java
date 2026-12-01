package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/**
 * wf_record 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_record")
public class WfRecord extends BaseEntity {

    /** 流程实例 */
    private Long instanceId;

    /** 审批任务 */
    private Long taskId;

    /** 节点编码 */
    private String nodeCode;

    /** 操作人 */
    private Long operatorId;

    /** SUBMIT / APPROVE / REJECT / WITHDRAW / URGE / CANCEL */
    private String action;

    /** 意见 */
    private String comment;

    /** 节点快照（审批人、时间、业务状态） */
    private String snapshotJson;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** 备注 */
    private String remark;
}
