package com.fdzcxy.jwc.academic.rag.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * RAG 文档切片，对应 rag_chunk。
 *
 * <p>content 上有 MySQL ngram 全文索引，是检索的主入口；
 * content_hash 用于编辑文档后判断切片是否真的发生变化，避免无意义重建。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("rag_chunk")
public class RagChunk extends BaseEntity {

    private Long documentId;
    private Integer chunkNo;
    private String content;
    private String contentHash;
    private Integer charCount;
}