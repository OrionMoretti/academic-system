package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/**
 * wf_instance 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_instance")
public class WfInstance extends BaseEntity {

    /** 实例编号 */
    private String instanceNo;

    /** 流程定义 */
    private Long definitionId;

    /** 业务类型 */
    private String businessType;

    /** 业务主键（申请单 ID） */
    private Long businessId;

    /** 待办标题 */
    private String title;

    /** 申请人 */
    private Long applicantId;

    /** 申请人部门 */
    private Long applicantDeptId;

    /** 当前节点；办结后为 END */
    private String currentNodeCode;

    /** PENDING / APPROVED / REJECTED / WITHDRAWN / CANCELED */
    private String status;

    /** 提交时间 */
    private LocalDateTime submitTime;

    /** 办结时间 */
    private LocalDateTime finishTime;

    /** 最后催办时间 */
    private LocalDateTime lastUrgeTime;

    /** 备注 */
    private String remark;
}
