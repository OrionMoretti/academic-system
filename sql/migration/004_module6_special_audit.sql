-- 模块 6：补考/缓考申请增加审核人与审核意见（P6-02 方案 A）
-- 只加字段，不新增表；旧库升级执行本脚本，全新库直接用 sql/01_schema.sql。

ALTER TABLE exam_special_apply
    ADD COLUMN audit_by BIGINT NULL COMMENT '审核人' AFTER audit_time,
    ADD COLUMN audit_comment VARCHAR(500) NULL COMMENT '审核意见' AFTER audit_by;