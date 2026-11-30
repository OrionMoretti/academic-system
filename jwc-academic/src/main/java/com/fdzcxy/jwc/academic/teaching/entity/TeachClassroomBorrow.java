package com.fdzcxy.jwc.academic.teaching.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * teach_classroom_borrow 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_classroom_borrow")
public class TeachClassroomBorrow extends BaseEntity {

    /** 申请单号 */
    private String applyNo;

    /** 申请人 */
    private Long applicantId;

    /** 申请人部门 */
    private Long deptId;

    /** 借用用途 */
    private String purpose;

    /** 预计人数 */
    private Integer expectedPeople;

    /** 联系电话 */
    private String contactPhone;

    /** PENDING / APPROVED / REJECTED / WITHDRAWN / FINISHED */
    private String status;

    /** 审批流实例 */
    private Long wfInstanceId;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 办结时间 */
    private LocalDateTime finishTime;

    /** 备注 */
    private String remark;
}
