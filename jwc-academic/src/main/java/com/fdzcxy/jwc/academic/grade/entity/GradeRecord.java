package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * grade_record 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("grade_record")
public class GradeRecord extends BaseEntity {

    /** 学生 */
    private Long studentId;

    /** 教学班 */
    private Long classId;

    /** 课程（快照） */
    private Long courseId;

    /** 学期（快照） */
    private Long termId;

    /** 平时成绩 */
    private BigDecimal usualScore;

    /** 半期成绩 */
    private BigDecimal midtermScore;

    /** 实验成绩 */
    private BigDecimal experimentScore;

    /** 期末成绩 */
    private BigDecimal finalScore;

    /** 总评，按大纲权重合成 */
    private BigDecimal totalScore;

    /** 课程绩点，按成绩记录方式计算 */
    private BigDecimal gradePoint;

    /** 学分快照 */
    private BigDecimal credit;

    /** HUNDRED / FIVE_LEVEL / TWO_LEVEL（快照） */
    private String scoreMode;

    /** 五级制/两级制等级：EXCELLENT/GOOD/MEDIUM/PASS/FAIL 或 QUALIFIED/UNQUALIFIED */
    private String levelResult;

    /** 是否取得学分：1 是 / 0 否 */
    private Integer isPass;

    /** NORMAL 正常 / ABSENT 旷考 / DELAYED 缓考 / CHEAT 作弊 */
    private String examStatus;

    /** 期中/阶段考是否旷考：1 是 / 0 否；置 1 后不得参加期末，按补考处理（见 04 规则 6） */
    private Integer midtermAbsent;

    /** NORMAL / MAKEUP 补考 / DELAYED 缓考 / RETAKE 重修 / SCORE_RETAKE 刷分 */
    private String recordType;

    /** 第几次修读：初修=1，首次重修=2，再次=3；用于重修收费与档案取最高 */
    private Integer attemptNo;

    /** 档案记载成绩；空表示等于 total_score；补考按折算公式写入 */
    private BigDecimal archiveScore;

    /** 档案备注，如“补考及格，绩点记 1” */
    private String archiveRemark;

    /** DRAFT / SUBMITTED / DEPT_AUDITED / ACADEMIC_AUDITED / PUBLISHED / REJECTED */
    private String status;

    /** 提交批次 */
    private Long submitBatchId;

    /** 录入教师 */
    private Long teacherId;

    /** 提交时间 */
    private LocalDateTime submittedTime;

    /** 最终审核时间 */
    private LocalDateTime auditTime;

    /** 是否当前有效成绩（GPA/学分统计取有效记录；补考/重修通过后置换） */
    private Integer isEffective;

    /** 乐观锁版本号，防并发覆盖 */
    private Integer version;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
