package com.fdzcxy.jwc.academic.student.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** stu_certificate entity. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_certificate")
public class StuCertificate extends BaseEntity {

    /** 学生 */
    private Long studentId;

    /** GRADUATION 毕业证 / COMPLETION 结业证 / DEGREE 学位证 / ENROLLMENT 在读证明 */
    private String certificateType;

    /** 证书编号 */
    private String certificateNo;

    /** 发证日期 */
    private LocalDate issueDate;

    /** 经办人 */
    private Long issueOperatorId;

    /** VALID / REPLACED / REVOKED */
    private String status;

    /** 换发时指向原证书（结业换毕业） */
    private Long replacedCertificateId;

    /** 辅修项目；辅修学位在主修证书注明时使用 */
    private Long minorProgramId;

    /** 备注 */
    private String remark;
}
