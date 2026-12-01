package com.fdzcxy.jwc.academic.cms.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 教学管理人员联系方式实体，对应 cms_contact。
 * status：1 显示 / 0 隐藏。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("cms_contact")
public class CmsContact extends BaseEntity {

    private Long deptId;
    private String contactName;
    private String duty;
    private String phone;
    private String officeRoom;
    private String email;
    private Integer sortNo;
    private Integer status;
    private String remark;
}