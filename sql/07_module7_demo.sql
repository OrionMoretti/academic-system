-- ============================================================
-- 模块 7 竞赛与竞赛学分演示数据
-- 依赖：01_schema.sql、02_data.sql
-- 幂等：按 DEMO7 前缀清理后重建，不影响其它模块数据
-- ============================================================
USE jwc;
SET NAMES utf8mb4;

SET @term_id = (SELECT id FROM base_term WHERE deleted = 0 AND is_current = 1 ORDER BY id DESC LIMIT 1);

DELETE FROM stu_credit_recognition
WHERE source_type = 'COMPETITION'
  AND source_ref_type = 'COMP_AWARD'
  AND source_ref_id IN (SELECT id FROM comp_award WHERE competition_id IN
      (SELECT id FROM comp_competition WHERE competition_code LIKE 'DEMO7-%'));

DELETE FROM comp_award WHERE competition_id IN
    (SELECT id FROM comp_competition WHERE competition_code LIKE 'DEMO7-%');
DELETE FROM comp_registration WHERE competition_id IN
    (SELECT id FROM comp_competition WHERE competition_code LIKE 'DEMO7-%');
DELETE FROM comp_credit_rule WHERE remark LIKE 'DEMO7%';
DELETE FROM comp_competition WHERE competition_code LIKE 'DEMO7-%';

-- 1. 竞赛项目
INSERT INTO comp_competition
(id, competition_code, competition_name, competition_type, level, organizer,
 sign_start_time, sign_end_time, competition_date, status, description, remark, create_time, update_time, deleted)
VALUES
(1, 'DEMO7-2025-CS', '2025 年学院程序设计竞赛', 'COLLEGE', 'SCHOOL', '福州大学至诚学院',
 DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(NOW(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 30 DAY),
 'SIGNING', '面向全院学生的程序设计竞赛，个人或 3 人团队参赛。', 'DEMO7 学院竞赛', NOW(), NOW(), 0),
(2, 'DEMO7-2025-MCM', '2025 年全国大学生数学建模竞赛', 'MATH_MODEL', 'NATIONAL', '中国工业与应用数学学会',
 DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_ADD(NOW(), INTERVAL 15 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY),
 'SIGNING', '全国大学生数学建模竞赛校内报名。', 'DEMO7 数学建模', NOW(), NOW(), 0),
(3, 'DEMO7-2025-LQB', '2025 年蓝桥杯省赛', 'DISCIPLINE', 'PROVINCIAL', '工业和信息化部人才交流中心',
 DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 20 DAY),
 'CLOSED', '蓝桥杯软件类省赛，报名已截止。', 'DEMO7 学科竞赛', NOW(), NOW(), 0),
(4, 'DEMO7-2025-CX', '2025 年创新创业校赛', 'OTHER', 'SCHOOL', '创新创业学院',
 DATE_SUB(NOW(), INTERVAL 60 DAY), DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_SUB(CURDATE(), INTERVAL 10 DAY),
 'FINISHED', '创新创业校赛已结束。', 'DEMO7 创新创业', NOW(), NOW(), 0);

-- 2. 报名记录（8 条通过，2 条待审核）
INSERT INTO comp_registration
(id, competition_id, student_id, team_name, team_role, advisor_teacher_id, contact_phone,
 status, apply_time, audit_by, audit_time, remark, create_time, update_time, deleted)
VALUES
(1, 1, 1, '至诚一队', 'LEADER', 1, '13800000001', 'APPROVED', DATE_SUB(NOW(), INTERVAL 2 DAY), 1, DATE_SUB(NOW(), INTERVAL 1 DAY), '队长', NOW(), NOW(), 0),
(2, 1, 2, '至诚一队', 'MEMBER', 1, '13800000002', 'APPROVED', DATE_SUB(NOW(), INTERVAL 2 DAY), 1, DATE_SUB(NOW(), INTERVAL 1 DAY), '队员', NOW(), NOW(), 0),
(3, 1, 3, NULL, 'INDIVIDUAL', 1, '13800000003', 'PENDING', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, NULL, '个人报名', NOW(), NOW(), 0),
(4, 2, 4, '数模一队', 'LEADER', 2, '13800000004', 'APPROVED', DATE_SUB(NOW(), INTERVAL 2 DAY), 1, DATE_SUB(NOW(), INTERVAL 1 DAY), '队长', NOW(), NOW(), 0),
(5, 2, 5, '数模一队', 'MEMBER', 2, '13800000005', 'APPROVED', DATE_SUB(NOW(), INTERVAL 2 DAY), 1, DATE_SUB(NOW(), INTERVAL 1 DAY), '队员', NOW(), NOW(), 0),
(6, 2, 58, NULL, 'INDIVIDUAL', 2, '13800000058', 'PENDING', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, NULL, '个人报名', NOW(), NOW(), 0),
(7, 3, 7, NULL, 'INDIVIDUAL', 3, '13800000007', 'APPROVED', DATE_SUB(NOW(), INTERVAL 20 DAY), 1, DATE_SUB(NOW(), INTERVAL 19 DAY), '省赛报名', NOW(), NOW(), 0),
(8, 4, 9, '创新一队', 'LEADER', 4, '13800000009', 'APPROVED', DATE_SUB(NOW(), INTERVAL 45 DAY), 1, DATE_SUB(NOW(), INTERVAL 44 DAY), '校赛报名', NOW(), NOW(), 0),
(9, 1, 10, NULL, 'INDIVIDUAL', 1, '13800000010', 'APPROVED', DATE_SUB(NOW(), INTERVAL 1 DAY), 1, NOW(), '个人报名', NOW(), NOW(), 0),
(10, 4, 11, '创新一队', 'MEMBER', 4, '13800000011', 'APPROVED', DATE_SUB(NOW(), INTERVAL 45 DAY), 1, DATE_SUB(NOW(), INTERVAL 44 DAY), '队员', NOW(), NOW(), 0);

-- 3. 获奖记录（3 条通过，1 条待审核）
INSERT INTO comp_award
(id, competition_id, student_id, registration_id, award_level, award_name, award_date,
 certificate_no, status, audit_by, audit_time, remark, create_time, update_time, deleted)
VALUES
(1, 2, 4, 4, 'FIRST', '全国大学生数学建模竞赛一等奖', DATE_SUB(CURDATE(), INTERVAL 1 DAY), 'MCM2025-001', 'APPROVED', 1, NOW(), 'DEMO7 数模一等奖', NOW(), NOW(), 0),
(2, 2, 5, 5, 'SECOND', '全国大学生数学建模竞赛二等奖', DATE_SUB(CURDATE(), INTERVAL 1 DAY), 'MCM2025-002', 'APPROVED', 1, NOW(), 'DEMO7 数模二等奖', NOW(), NOW(), 0),
(3, 1, 1, 1, 'FIRST', '学院程序设计竞赛一等奖', DATE_SUB(CURDATE(), INTERVAL 3 DAY), 'CS2025-001', 'APPROVED', 1, NOW(), 'DEMO7 校赛一等奖', NOW(), NOW(), 0),
(4, 3, 7, 7, 'SECOND', '蓝桥杯省赛二等奖', DATE_SUB(CURDATE(), INTERVAL 2 DAY), 'LQB2025-002', 'PENDING', NULL, NULL, '待审核', NOW(), NOW(), 0);

-- 4. 折算规则
INSERT INTO comp_credit_rule
(id, competition_type, competition_level, award_level, category_id, credit, effective_year, status, remark, create_time, update_time, deleted)
VALUES
(1, 'MATH_MODEL', 'NATIONAL', 'FIRST', 8, 4.0, 2025, 1, 'DEMO7 数模国家级一等奖', NOW(), NOW(), 0),
(2, 'MATH_MODEL', 'NATIONAL', 'SECOND', 8, 3.0, 2025, 1, 'DEMO7 数模国家级二等奖', NOW(), NOW(), 0),
(3, 'MATH_MODEL', 'NATIONAL', 'THIRD', 8, 2.0, 2025, 1, 'DEMO7 数模国家级三等奖', NOW(), NOW(), 0),
(4, 'COLLEGE', 'SCHOOL', 'FIRST', 8, 1.0, 2025, 1, 'DEMO7 校赛一等奖', NOW(), NOW(), 0),
(5, 'COLLEGE', 'SCHOOL', 'SECOND', 8, 0.8, 2025, 1, 'DEMO7 校赛二等奖', NOW(), NOW(), 0),
(6, 'DISCIPLINE', 'PROVINCIAL', 'SECOND', 8, 1.5, 2025, 1, 'DEMO7 省赛二等奖', NOW(), NOW(), 0);

-- 5. 已审核获奖对应的学分认定（与 awards 1/2/3 对应）
INSERT INTO stu_credit_recognition
(student_id, source_type, source_ref_type, source_ref_id, course_id, category_id, credits, title,
 recognition_term_id, status, wf_instance_id, remark, create_time, update_time, deleted)
VALUES
(4, 'COMPETITION', 'COMP_AWARD', 1, NULL, 8, 4.0, '2025 年全国大学生数学建模竞赛 - 全国大学生数学建模竞赛一等奖',
 @term_id, 'APPROVED', NULL, '竞赛获奖自动认定，RULE#1', NOW(), NOW(), 0),
(5, 'COMPETITION', 'COMP_AWARD', 2, NULL, 8, 3.0, '2025 年全国大学生数学建模竞赛 - 全国大学生数学建模竞赛二等奖',
 @term_id, 'APPROVED', NULL, '竞赛获奖自动认定，RULE#2', NOW(), NOW(), 0),
(1, 'COMPETITION', 'COMP_AWARD', 3, NULL, 8, 1.0, '2025 年学院程序设计竞赛 - 学院程序设计竞赛一等奖',
 @term_id, 'APPROVED', NULL, '竞赛获奖自动认定，RULE#4', NOW(), NOW(), 0);

-- 修正自增值，避免后续插入撞号
ALTER TABLE comp_competition AUTO_INCREMENT = 100;
ALTER TABLE comp_registration AUTO_INCREMENT = 100;
ALTER TABLE comp_award AUTO_INCREMENT = 100;
ALTER TABLE comp_credit_rule AUTO_INCREMENT = 100;