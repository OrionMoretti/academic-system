package com.fdzcxy.jwc.academic.application.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.academic.application.entity.AppExtendStudy;
import org.apache.ibatis.annotations.Mapper;

/**
 * 模块 9 延长修读申请的 Mapper。
 *
 * <p>模块 8 也有一个 app_extend_study 的 Mapper；两者实体包不同，为避免
 * Spring 默认 bean 名冲突，本接口使用独立名称。</p>
 */
@Mapper
public interface AppExtendStudyApplyMapper extends BaseMapper<AppExtendStudy> {
}