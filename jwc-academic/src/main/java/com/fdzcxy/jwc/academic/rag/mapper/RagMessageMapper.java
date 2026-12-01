package com.fdzcxy.jwc.academic.rag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.academic.rag.entity.RagMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * RAG 会话消息 Mapper。
 */
@Mapper
public interface RagMessageMapper extends BaseMapper<RagMessage> {
}