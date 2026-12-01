package com.fdzcxy.jwc.academic.student.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** stu_register entity. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_register")
public class StuRegister extends BaseEntity {

    /** 学生 */
    private Long studentId;

    /** 学期 */
    private Long termId;

    /** ENROLLMENT 入学注册 / TERM 学期注册 */
    private String registerType;

    /** REGISTERED 已注册 / UNREGISTERED 未注册 / DELAYED 缓注册 */
    private String registerStatus;

    /** 注册时间 */
    private LocalDateTime registerTime;

    /** 经办人 */
    private Long operatorId;

    /** 是否已缴清费用；0 时不允许注册 */
    private Integer feeCleared;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
