package com.fdzcxy.jwc.academic.rag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.academic.rag.entity.RagDocument;
import org.apache.ibatis.annotations.Mapper;

/**
 * RAG 知识文档 Mapper。
 */
@Mapper
public interface RagDocumentMapper extends BaseMapper<RagDocument> {
}