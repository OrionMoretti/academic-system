package com.fdzcxy.jwc.academic.rag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.academic.rag.entity.RagChunk;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * RAG 文档切片 Mapper。
 *
 * <p>重建切片时使用物理删除：逻辑删除会让 ngram 全文索引仍保留旧词条，
 * 造成“文档已改但仍能检索到旧内容”的假命中。</p>
 */
@Mapper
public interface RagChunkMapper extends BaseMapper<RagChunk> {

    @Delete("DELETE FROM rag_chunk WHERE document_id = #{documentId}")
    int physicalDeleteByDocumentId(@Param("documentId") Long documentId);
}