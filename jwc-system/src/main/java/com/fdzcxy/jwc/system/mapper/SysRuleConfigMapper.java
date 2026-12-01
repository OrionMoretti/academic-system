package com.fdzcxy.jwc.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.system.entity.SysRuleConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysRuleConfigMapper extends BaseMapper<SysRuleConfig> {

    @Select("SELECT DISTINCT rule_group FROM sys_rule_config WHERE deleted = 0 ORDER BY rule_group")
    List<String> selectGroups();
}
