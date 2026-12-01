package com.fdzcxy.jwc.academic.rag.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * RAG 回答反馈，对应 rag_feedback。
 * 同一用户对同一条消息只能保留一条有效反馈，修改时直接覆盖。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("rag_feedback")
public class RagFeedback extends BaseEntity {

    private Long messageId;
    private Long userId;
    private String rating;
    private String comment;
}