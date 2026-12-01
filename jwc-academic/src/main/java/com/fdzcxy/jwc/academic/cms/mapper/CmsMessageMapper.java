package com.fdzcxy.jwc.academic.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.academic.cms.entity.CmsMessage;
import org.apache.ibatis.annotations.Mapper;

/** 留言 Mapper。 */
@Mapper
public interface CmsMessageMapper extends BaseMapper<CmsMessage> {
}