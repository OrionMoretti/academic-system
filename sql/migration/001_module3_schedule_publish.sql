-- 模块 3：排课发布状态（在 116 表口径内增加字段，不新增表）
-- 仅用于已按旧版 01_schema.sql 建库的环境；全新导入请直接使用新版 01_schema.sql。
-- 执行：mysql -uroot -p jwc < sql/migration/001_module3_schedule_publish.sql
ALTER TABLE `teach_schedule`
  ADD COLUMN `publish_status` VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT 草稿 / PUBLISHED 已发布（学生可见）' AFTER `status`,
  ADD COLUMN `publish_time` DATETIME NULL COMMENT '发布时间' AFTER `publish_status`;

-- 与新版 01_schema.sql 保持一致（一次性迁移，重复执行会报索引已存在）
ALTER TABLE `teach_schedule` ADD INDEX `idx_schedule_class` (`class_id`);
ALTER TABLE `teach_schedule` ADD INDEX `idx_schedule_room` (`term_id`, `classroom_id`, `time_slot_id`);
ALTER TABLE `teach_schedule` ADD INDEX `idx_schedule_slot` (`term_id`, `time_slot_id`);
ALTER TABLE `teach_schedule` ADD INDEX `idx_schedule_publish` (`term_id`, `publish_status`);