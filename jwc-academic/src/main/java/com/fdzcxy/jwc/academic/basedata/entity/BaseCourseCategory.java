package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_course_category 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_course_category")
public class BaseCourseCategory extends BaseEntity {

    /** parent_id */
    private Long parentId;
    /** category_code */
    private String categoryCode;
    /** category_name */
    private String categoryName;
    /** level */
    private Integer level;
    /** category_type */
    private String categoryType;
    /** is_public_elective */
    private Integer isPublicElective;
    /** is_special */
    private Integer isSpecial;
    /** is_major_extension */
    private Integer isMajorExtension;
    /** sort_no */
    private Integer sortNo;
    /** status */
    private Integer status;
    /** remark */
    private String remark;
}
