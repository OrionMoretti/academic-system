-- 模块 5：成绩修改申请由“教务单级审核”升级为“系部初审 + 教务复审”
-- 适用于已按旧版 01_schema.sql 建库的环境；全新库直接用新版 01_schema.sql。
ALTER TABLE grade_change_apply
  ADD COLUMN new_level_result VARCHAR(20) NULL COMMENT '修改后等级成绩（五级/两级制）' AFTER new_total_score,
  ADD COLUMN dept_audit_by BIGINT NULL COMMENT '系部初审人' AFTER attachment_file_id,
  ADD COLUMN dept_audit_time DATETIME NULL COMMENT '系部初审时间' AFTER dept_audit_by,
  ADD COLUMN dept_audit_comment VARCHAR(500) NULL COMMENT '系部初审意见' AFTER dept_audit_time,
  ADD COLUMN academic_audit_by BIGINT NULL COMMENT '教务复审人' AFTER dept_audit_comment,
  ADD COLUMN academic_audit_time DATETIME NULL COMMENT '教务复审时间' AFTER academic_audit_by,
  ADD COLUMN academic_audit_comment VARCHAR(500) NULL COMMENT '教务复审意见' AFTER academic_audit_time,
  MODIFY COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
    COMMENT 'PENDING / DEPT_APPROVED / APPROVED / REJECTED / WITHDRAWN';
