package com.fdzcxy.jwc.academic.portal.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 模块 1 出参。全部为 VO，不直接透出数据库实体。
 * 数值字段统一 BigDecimal，序列化为字符串（见 JacksonConfig）。
 */
public final class PortalVos {

    private PortalVos() {
    }

    @Data
    public static class ProfileVO {
        private String userType;
        private Long userId;
        private String username;
        private String realName;
        private String avatar;
        private Integer gender;
        private StudentVO student;
        private TeacherVO teacher;
    }

    @Data
    public static class StudentVO {
        private String studentNo;
        private Long deptId;
        private String deptName;
        private Long majorId;
        private String majorName;
        private Long directionId;
        private String directionName;
        private Long classId;
        private String className;
        private Integer gradeYear;
        private String studyForm;
        private String enrollmentDate;
        private String expectedGraduationDate;
        private String maxStudyEndDate;
        private String studyStatus;
        private String politicalStatus;
        private String nationality;
        private String nativePlace;
        private String idCardMasked;
        private String phone;
        private String email;
        private String address;
        private String guardianName;
        private String guardianPhone;
        private String bankName;
        private String bankAccountMasked;
    }

    @Data
    public static class TeacherVO {
        private String teacherNo;
        private Long deptId;
        private String deptName;
        private String teacherName;
        private String title;
        private String degree;
        private String teacherType;
        private String hireDate;
        private String phone;
        private String email;
    }

    @Data
    public static class ProgramVO {
        private Long programId;
        private String programCode;
        private String programName;
        private Integer versionNo;
        private String majorName;
        private String directionName;
        private Integer gradeYear;
        private BigDecimal durationYears;
        private BigDecimal totalCredits;
        private Long currentTermId;
        private Integer currentTermNo;
        private List<ProgramTermVO> terms;
        private ProgramSummaryVO summary;
    }

    @Data
    public static class ProgramTermVO {
        private Integer termNo;
        private String termName;
        private BigDecimal requiredCredits;
        private List<ProgramCourseVO> courses;
    }

    @Data
    public static class ProgramCourseVO {
        private Long programCourseId;
        private Long courseId;
        private String courseCode;
        private String courseName;
        private Long categoryId;
        private String categoryName;
        private BigDecimal credit;
        private Integer totalHours;
        private String assessType;
        private String courseAttr;
        private Integer sortNo;
        private String studyStatus;
    }

    @Data
    public static class ProgramSummaryVO {
        private Integer courseCount;
        private BigDecimal totalCredits;
        private Integer passedCourseCount;
        private BigDecimal passedCredits;
    }

    @Data
    public static class RequirementVO {
        private Long programId;
        private String programName;
        private BigDecimal totalRequiredCredits;
        private BigDecimal categorySumCredits;
        private Boolean consistent;
        private List<CategoryRequirementVO> categories;
        private PublicElectiveRuleVO publicElective;
    }

    @Data
    public static class CategoryRequirementVO {
        private Long categoryId;
        private Long parentId;
        private String categoryCode;
        private String categoryName;
        private String categoryType;
        private Integer level;
        private BigDecimal requiredCredits;
        private BigDecimal electiveCredits;
        private Boolean isPublicElective;
    }

    @Data
    public static class PublicElectiveRuleVO {
        private Boolean configured;
        private BigDecimal requiredCredits;
    }

    @Data
    public static class CreditLedgerVO {
        private Long studentId;
        private Long programId;
        private String programName;
        private BigDecimal graduationRequiredCredits;
        private String lastCalcTime;
        private LedgerSummaryVO summary;
        private List<LedgerCategoryVO> categories;
    }

    @Data
    public static class LedgerSummaryVO {
        private BigDecimal requiredCredits;
        private BigDecimal earnedCredits;
        private BigDecimal studyingCredits;
        private BigDecimal recognizedCredits;
        private BigDecimal gapCredits;
        private BigDecimal projectedGapCredits;
        private BigDecimal completionRate;
    }

    @Data
    public static class LedgerCategoryVO {
        private Long categoryId;
        private String categoryCode;
        private String categoryName;
        private String categoryType;
        private BigDecimal requiredCredits;
        private BigDecimal earnedCredits;
        private BigDecimal studyingCredits;
        private BigDecimal recognizedCredits;
        private BigDecimal gapCredits;
        private BigDecimal projectedGapCredits;
        private BigDecimal completionRate;
    }

    @Data
    public static class CreditSummaryVO {
        private BigDecimal totalRequired;
        private BigDecimal totalEarned;
        private BigDecimal totalStudying;
        private BigDecimal totalRecognized;
        private BigDecimal totalCompleted;
        private BigDecimal totalGap;
        private BigDecimal projectedGap;
        private BigDecimal completionRate;
        private BigDecimal graduationRequired;
        private BigDecimal graduationGap;
        private String expectedGraduationDate;
        private String maxStudyEndDate;
        private String studyStatus;
    }

    @Data
    public static class PublicElectiveVO {
        private Long programId;
        private Boolean configured;
        private BigDecimal requiredCredits;
        private BigDecimal earnedCredits;
        private BigDecimal studyingCredits;
        private BigDecimal recognizedCredits;
        private BigDecimal substitutionCredits;
        private BigDecimal substitutionCap;
        private BigDecimal gapCredits;
        private List<ElectiveDetailVO> details;
    }

    @Data
    public static class ElectiveDetailVO {
        private Long courseId;
        private String courseCode;
        private String courseName;
        private String categoryName;
        private BigDecimal credit;
        private String scoreMode;
        private BigDecimal totalScore;
        private String levelResult;
        private Boolean isPass;
        private Long termId;
        private String termName;
        private String sourceType;
    }

    @Data
    public static class StudyProgressVO {
        private Long studentId;
        private String studyStatus;
        private Long currentTermId;
        private String currentTermName;
        private BigDecimal termGpa;
        private BigDecimal termCredits;
        private BigDecimal termGradePoints;
        private BigDecimal cumulativeGpa;
        private BigDecimal cumulativeCredits;
        private BigDecimal cumulativeGradePoints;
        private WarningVO warning;
        private List<TermGpaVO> termHistory;
    }

    @Data
    public static class WarningVO {
        private Boolean hasWarning;
        private String warnType;
        private String level;
        private Long termId;
        private String academicYear;
        private BigDecimal gpa;
        private BigDecimal failedCredits;
        private BigDecimal totalCredits;
        private BigDecimal ratio;
        private String status;
        private String thresholdSnapshot;
    }

    @Data
    public static class TermGpaVO {
        private Long termId;
        private String termName;
        private String academicYear;
        private BigDecimal gpa;
        private BigDecimal totalCredits;
        private String calcTime;
    }

    @Data
    public static class TeacherProfileVO {
        private TeacherVO teacher;
        private Long currentTermId;
        private String currentTermName;
        private List<TeachingClassVO> teachingClasses;
        private Integer totalClasses;
        private Integer totalStudents;
        private Integer totalHours;
    }

    @Data
    public static class TeachingClassVO {
        private Long classId;
        private String classCode;
        private String className;
        private Long courseId;
        private String courseCode;
        private String courseName;
        private Long termId;
        private String termName;
        private String classType;
        private BigDecimal credit;
        private Integer totalHours;
        private Integer capacity;
        private Integer selectedCount;
        private String teacherRole;
        private List<ScheduleVO> schedules;
    }

    @Data
    public static class ScheduleVO {
        private Integer dayOfWeek;
        private Integer sectionStart;
        private Integer sectionEnd;
        private Integer weekStart;
        private Integer weekEnd;
        private String weekPattern;
        private String classroomName;
        private String buildingName;
    }
}