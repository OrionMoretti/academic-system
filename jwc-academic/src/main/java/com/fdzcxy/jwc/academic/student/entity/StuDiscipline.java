package com.fdzcxy.jwc.academic.student.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** stu_discipline entity. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_discipline")
public class StuDiscipline extends BaseEntity {

    /** 学生 */
    private Long studentId;

    /** WARNING 警告 / SERIOUS_WARNING 严重警告 / DEMERIT 记过 / PROBATION 留校察看 / EXPELLED 开除 */
    private String disciplineType;

    /** 处分原因 */
    private String reason;

    /** 处分决定文号 */
    private String decisionNo;

    /** 处分日期 */
    private LocalDate decisionDate;

    /** ACTIVE 未解除 / REMOVED 已解除 */
    private String status;

    /** 解除日期 */
    private LocalDate removedDate;

    /** 备注 */
    private String remark;
}
