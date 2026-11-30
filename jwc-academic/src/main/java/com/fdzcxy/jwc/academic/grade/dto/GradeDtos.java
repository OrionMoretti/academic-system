package com.fdzcxy.jwc.academic.grade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 模块 5 请求 DTO 集合。
 */
public final class GradeDtos {

    private GradeDtos() {
    }

    @Data
    public static class AssessConfigSaveDTO {
        private Long classId;
        private List<Component> components;
    }

    @Data
    public static class Component {
        private String componentType;
        private String componentName;
        private BigDecimal weight;
        private BigDecimal fullScore;
        private Integer sortNo;
    }

    @Data
    public static class ComponentSaveDTO {
        private Long classId;
        private String componentType;
        private List<Item> items;
    }

    @Data
    public static class Item {
        private Long studentId;
        private BigDecimal score;
    }

    @Data
    public static class RecordUpdateDTO {
        private String levelResult;
        private String examStatus;
        private Integer midtermAbsent;
        private String remark;
    }

    @Data
    public static class ExamStatusDTO {
        private String examStatus;
        private Integer midtermAbsent;
        private String reason;
    }

    @Data
    public static class AuditDTO {
        private String comment;
    }

    @Data
    public static class ChangeApplyDTO {
        private Long gradeId;
        private BigDecimal newTotalScore;
        private String newLevelResult;
        private String reason;
        private Long attachmentFileId;
    }

    @Data
    public static class ChangeAuditDTO {
        private String decision;
        private String comment;
    }

    @Data
    public static class EvalTaskSaveDTO {
        private Long termId;
        private String taskType;
        private String title;
        private String startTime;
        private String endTime;
        private Integer anonymous;
        private String description;
    }

    @Data
    public static class EvalQuestionSaveDTO {
        private List<Question> questions;
    }

    @Data
    public static class Question {
        private Integer questionNo;
        private String questionText;
        private String questionType;
        private BigDecimal maxScore;
        private Integer sortNo;
        private Integer required;
    }

    @Data
    public static class EvalClassSaveDTO {
        private List<Long> classIds;
    }

    @Data
    public static class EvalSubmitDTO {
        private List<Answer> answers;
        private String comment;
    }

    @Data
    public static class Answer {
        private Long questionId;
        private BigDecimal score;
        private String answerText;
    }
}