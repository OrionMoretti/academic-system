package com.fdzcxy.jwc.academic.rag.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * RAG 会话消息，对应 rag_message。
 *
 * <p>citations 存 JSON 字符串，内容为 [{documentId,title,chunkId,chunkNo,score,snippet}]，
 * 便于前端渲染引用卡片，也便于论文统计引用准确率。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("rag_message")
public class RagMessage extends BaseEntity {

    private Long conversationId;
    private String role;
    private String content;
    private String citations;
    private String model;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer latencyMs;
    private String status;
    private String errorMsg;
}