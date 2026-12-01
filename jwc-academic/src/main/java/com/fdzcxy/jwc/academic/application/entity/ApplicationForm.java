package com.fdzcxy.jwc.academic.application.entity;

import java.time.LocalDateTime;

/**
 * 十类申请单共有的最小字段契约。
 *
 * <p>实体由代码生成器生成，统一实现该接口后，审批引擎与通用申请服务可以用同一套逻辑
 * 读取申请单号、状态、流程实例和办结时间，而不需要为 10 张表重复写反射代码。</p>
 */
public interface ApplicationForm {

    Long getId();

    void setId(Long id);

    String getApplyNo();

    void setApplyNo(String applyNo);

    Long getStudentId();

    void setStudentId(Long studentId);

    String getStatus();

    void setStatus(String status);

    Long getWfInstanceId();

    void setWfInstanceId(Long wfInstanceId);

    LocalDateTime getApplyTime();

    void setApplyTime(LocalDateTime applyTime);

    LocalDateTime getFinishTime();

    void setFinishTime(LocalDateTime finishTime);
}