package com.fdzcxy.jwc.academic.application.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 审批流相关 DTO。
 */
public final class WorkflowDtos {

    private WorkflowDtos() {
    }

    @Data
    public static class DefinitionSaveDTO {
        private String flowCode;
        private String flowName;
        private String businessType;
        private Integer versionNo;
        private String description;
        private Integer status;
        private List<NodeDTO> nodes = new ArrayList<>();
    }

    @Data
    public static class NodeDTO {
        private String nodeCode;
        private String nodeName;
        private Integer nodeOrder;
        private String nodeType;
        private String approverType;
        private String approverValue;
        private Integer allowWithdraw;
        private Integer timeoutHours;
    }

    @Data
    public static class ApproveDTO {
        private String comment;
        private Map<String, Object> businessData;
    }

    @Data
    public static class RejectDTO {
        private String comment;
    }

    @Data
    public static class TransferDTO {
        private Long targetUserId;
        private String comment;
    }

    @Data
    public static class UrgeDTO {
        private String content;
    }

    @Data
    public static class WithdrawDTO {
        private String reason;
    }
}