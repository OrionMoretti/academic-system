package com.fdzcxy.jwc.academic.rag.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * RAG 会话，对应 rag_conversation。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("rag_conversation")
public class RagConversation extends BaseEntity {

    private Long userId;
    private String title;
    private Integer messageCount;
    private LocalDateTime lastMessageTime;
    private String status;
}