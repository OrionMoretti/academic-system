package com.fdzcxy.jwc.academic.exam.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * exam_arrangement 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("exam_arrangement")
public class ExamArrangement extends BaseEntity {

    /** 考试编号 */
    private String examNo;

    /** 学期 */
    private Long termId;

    /** 教学班；统考可为空 */
    private Long classId;

    /** 课程；统考可为空 */
    private Long courseId;

    /** FINAL 期末 / MAKEUP 补考 / DELAYED 缓考 / UNIFIED 统考 */
    private String examType;

    /** 考试名称 */
    private String examName;

    /** 考试日期 */
    private LocalDate examDate;

    /** 开始时刻 */
    private LocalTime startTime;

    /** 结束时刻 */
    private LocalTime endTime;

    /** 考试时长 */
    private Integer durationMinutes;

    /** 总座位数 */
    private Integer seatCount;

    /** DRAFT / PUBLISHED / FINISHED / CANCELED */
    private String status;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 备注 */
    private String remark;
}
