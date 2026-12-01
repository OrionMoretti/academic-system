package com.fdzcxy.jwc.academic.student.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** base_student entity. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_student")
public class BaseStudent extends BaseEntity {

    /** 学号 */
    private String studentNo;

    /** 关联登录账号 */
    private Long userId;

    /** 姓名 */
    private String studentName;

    /** 0 未知 / 1 男 / 2 女 */
    private Integer gender;

    /** 出生日期 */
    private LocalDate birthDate;

    /** 身份证号，应用层 AES 加密存储；查询用脱敏字段/哈希另存可扩展 */
    private String idCardNo;

    /** 手机 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 院系 */
    private Long deptId;

    /** 专业 */
    private Long majorId;

    /** 专业方向 */
    private Long directionId;

    /** 行政班 */
    private Long classId;

    /** 年级 */
    private Integer gradeYear;

    /** 学习形式 */
    private String studyForm;

    /** 入学日期 */
    private LocalDate enrollmentDate;

    /** 预计毕业日期 */
    private LocalDate expectedGraduationDate;

    /** 最长学习年限截止日，由学制参数计算并随休学/入伍调整 */
    private LocalDate maxStudyEndDate;

    /** ENROLLED 在籍 / SUSPENDED 休学 / RETAINED 保留学籍 / ENLISTED 入伍 / WITHDRAWN 退学 / GRADUATED 毕业 / COMPLETED 结业 */
    private String studyStatus;

    /** 政治面貌 */
    private String politicalStatus;

    /** 国籍/民族 */
    private String nationality;

    /** 籍贯 */
    private String nativePlace;

    /** 家庭住址 */
    private String address;

    /** 家长姓名 */
    private String guardianName;

    /** 家长电话，预警通知记录用 */
    private String guardianPhone;

    /** 开户行 */
    private String bankName;

    /** 银行卡号，AES 加密 */
    private String bankAccount;

    /** 1 正常 / 0 停用（账号级） */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
