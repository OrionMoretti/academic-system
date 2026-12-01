package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/**
 * wf_urge 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wf_urge")
public class WfUrge extends BaseEntity {

    /** 流程实例 */
    private Long instanceId;

    /** 催办任务 */
    private Long taskId;

    /** 催办人 */
    private Long urgerId;

    /** 被催办人 */
    private Long targetUserId;

    /** 催办内容 */
    private String content;

    /** 催办时间 */
    private LocalDateTime urgeTime;

    /** 备注 */
    private String remark;
}
