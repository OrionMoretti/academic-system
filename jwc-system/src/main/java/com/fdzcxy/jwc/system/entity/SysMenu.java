package com.fdzcxy.jwc.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 系统菜单，树形结构。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_menu")
public class SysMenu extends BaseEntity {

    /** 父菜单，0 为根 */
    private Long parentId;
    private String menuName;
    /** DIR/MENU/BUTTON */
    private String menuType;
    private String path;
    private String component;
    private String queryParam;
    private String perm;
    private String icon;
    private Integer sortNo;
    private Integer visible;
    private Integer keepAlive;
    private Integer status;
    private String remark;
}