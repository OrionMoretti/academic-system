package com.fdzcxy.jwc.academic.rag.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 模块 15 RAG 出参。实体不直接透出，均转换为 VO 返回。
 */
public final class RagVos {

    private RagVos() {
    }

    @Data
    public static class DocumentVO {
        private Long id;
        private String title;
        private String docType;
        private String sourceType;
        private Long sourceId;
        private String visibility;
        private Long deptId;
        private String summary;
        private String status;
        private Integer chunkCount;
        private Integer version;
        private LocalDateTime updateTime;
    }

    @Data
    public static class DocumentDetailVO extends DocumentVO {
        private String content;
    }

    @Data
    public static class ChunkVO {
        private Long id;
        private Integer chunkNo;
        private String content;
        private Integer charCount;
    }

    @Data
    public static class CitationVO {
        private Long documentId;
        private String title;
        private Long chunkId;
        private Integer chunkNo;
        private BigDecimal score;
        private String snippet;
    }

    @Data
    public static class ChatVO {
        private Long conversationId;
        private Long messageId;
        private String answer;
        private List<CitationVO> citations = new ArrayList<>();
        private String model;
        private Integer latencyMs;
        /** true 表示未调用大模型，返回的是原文抽取。 */
        private boolean fallback;
        private String status;
    }

    @Data
    public static class ConversationVO {
        private Long id;
        private String title;
        private Integer messageCount;
        private LocalDateTime lastMessageTime;
        private LocalDateTime createTime;
    }

    @Data
    public static class MessageVO {
        private Long id;
        private String role;
        private String content;
        private List<CitationVO> citations = new ArrayList<>();
        private String model;
        private Integer latencyMs;
        private String status;
        private LocalDateTime createTime;
    }

    @Data
    public static class StatusVO {
        private boolean ragEnabled;
        private boolean llmEnabled;
        private String model;
        private long documentCount;
        private long chunkCount;
        private int topK;
    }
}