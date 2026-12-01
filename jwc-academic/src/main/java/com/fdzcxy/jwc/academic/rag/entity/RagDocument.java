package com.fdzcxy.jwc.academic.rag.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * RAG 知识文档，对应 rag_document。
 *
 * <p>原始正文保存在 content 中，切片后写入 rag_chunk；全文检索只查切片，
 * 这样单篇长文档不会因为一次 MATCH 扫描整篇而变慢。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("rag_document")
public class RagDocument extends BaseEntity {

    private String title;
    private String docType;
    private String sourceType;
    private Long sourceId;
    private String visibility;
    private Long deptId;
    private String summary;
    private String content;
    private String status;
    private Integer chunkCount;
    private Integer version;
}