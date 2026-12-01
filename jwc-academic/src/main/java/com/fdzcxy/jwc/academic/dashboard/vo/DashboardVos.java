package com.fdzcxy.jwc.academic.dashboard.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 模块 13 数据看板出参。
 *
 * <p>所有比例字段均为 0~100 的百分数，保留 1~2 位小数；
 * 前端 ECharts 直接使用，不再二次换算。</p>
 */
public final class DashboardVos {

    private DashboardVos() {
    }

    /** 管理端顶部统计卡片。 */
    @Data
    public static class StatVO {
        private Long totalStudents = 0L;
        private Long totalTeachers = 0L;
        private Long totalCourses = 0L;
        private Long totalClasses = 0L;
        private Long pendingApplications = 0L;
        private Long activeWarnings = 0L;
    }

    /** 选课热度：一个教学班的报名情况。 */
    @Data
    public static class HeatVO {
        private Long classId;
        private String classCode;
        private String className;
        private String courseName;
        private Long capacity = 0L;
        private Long selectedCount = 0L;
        private BigDecimal rate = BigDecimal.ZERO;
    }

    /** 通用分布桶：label + 数量 + 占比。 */
    @Data
    public static class BucketVO {
        private String label;
        private Long count = 0L;
        private BigDecimal ratio = BigDecimal.ZERO;

        public BucketVO() {
        }

        public BucketVO(String label, Long count, BigDecimal ratio) {
            this.label = label;
            this.count = count;
            this.ratio = ratio;
        }
    }

    /** 趋势点：学期 + 数量。 */
    @Data
    public static class TrendVO {
        private String termName;
        private Long count = 0L;

        public TrendVO() {
        }

        public TrendVO(String termName, Long count) {
            this.termName = termName;
            this.count = count;
        }
    }

    /** 预警汇总：总数 + 按级别 + 按类型。 */
    @Data
    public static class WarningSummaryVO {
        private Long total = 0L;
        private List<BucketVO> byLevel = new ArrayList<>();
        private List<BucketVO> byType = new ArrayList<>();
        private List<WarningItemVO> recent = new ArrayList<>();
    }

    /** 单条预警，用于看板下方明细。 */
    @Data
    public static class WarningItemVO {
        private Long id;
        private String studentNo;
        private String studentName;
        private String warnType;
        private String level;
        private String status;
        private String academicYear;
        private String termName;
        private BigDecimal gpa;
        private BigDecimal failedCredits;
        private BigDecimal ratio;
        private LocalDateTime createTime;
    }

    /** 及格率。 */
    @Data
    public static class PassRateVO {
        private Long total = 0L;
        private Long passed = 0L;
        private BigDecimal rate = BigDecimal.ZERO;
    }

    /** 学分结构：课程类别 + 已修学分。 */
    @Data
    public static class CreditCategoryVO {
        private Long categoryId;
        private String categoryName;
        private BigDecimal earnedCredits = BigDecimal.ZERO;
        private BigDecimal requiredCredits = BigDecimal.ZERO;
    }

    /** 师生端顶部概览：学生显示 GPA/学分/预警，教师显示班级/学生/学时。 */
    @Data
    public static class PortalOverviewVO {
        private String userType;
        private BigDecimal gpa;
        private BigDecimal earnedCredits = BigDecimal.ZERO;
        private BigDecimal studyingCredits = BigDecimal.ZERO;
        private BigDecimal recognizedCredits = BigDecimal.ZERO;
        private BigDecimal gapCredits = BigDecimal.ZERO;
        private Long activeWarnings = 0L;
        private Long classCount = 0L;
        private Long studentCount = 0L;
        private BigDecimal totalHours = BigDecimal.ZERO;
        private String currentTermName;
    }

    /** 学生 GPA 趋势点。 */
    @Data
    public static class GpaPointVO {
        private String termName;
        private BigDecimal gpa;

        public GpaPointVO() {
        }

        public GpaPointVO(String termName, BigDecimal gpa) {
            this.termName = termName;
            this.gpa = gpa;
        }
    }
}