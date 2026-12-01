package com.fdzcxy.jwc.academic.rag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.academic.rag.entity.RagFeedback;
import org.apache.ibatis.annotations.Mapper;

/**
 * RAG 回答反馈 Mapper。
 */
@Mapper
public interface RagFeedbackMapper extends BaseMapper<RagFeedback> {
}