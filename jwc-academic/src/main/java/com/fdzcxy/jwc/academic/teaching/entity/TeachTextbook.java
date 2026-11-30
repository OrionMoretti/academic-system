package com.fdzcxy.jwc.academic.teaching.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * teach_textbook 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_textbook")
public class TeachTextbook extends BaseEntity {

    /** 教学班 */
    private Long classId;

    /** 教材 */
    private Long textbookId;

    /** 是否要求订购；1 是 / 0 自愿 */
    private Integer orderRequired;

    /** 折扣价；空按定价 */
    private BigDecimal discountPrice;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
