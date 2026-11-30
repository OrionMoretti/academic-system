package com.fdzcxy.jwc.academic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.academic.entity.StuGpaSnapshot;
import org.apache.ibatis.annotations.Mapper;

/** GPA 快照 CRUD。 */
@Mapper
public interface StuGpaSnapshotMapper extends BaseMapper<StuGpaSnapshot> {
}