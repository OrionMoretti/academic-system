package com.fdzcxy.jwc.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.system.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {

    /** 按用户角色查询可见目录/菜单，供动态路由使用。 */
    @Select("""
            SELECT DISTINCT m.* FROM sys_menu m
            JOIN sys_role_menu rm ON rm.menu_id = m.id AND rm.deleted = 0
            JOIN sys_user_role ur ON ur.role_id = rm.role_id AND ur.deleted = 0
            WHERE ur.user_id = #{userId} AND m.deleted = 0 AND m.status = 1
              AND m.visible = 1 AND m.menu_type IN ('DIR','MENU')
            ORDER BY m.sort_no, m.id
            """)
    List<SysMenu> selectMenusByUserId(@Param("userId") Long userId);
}
