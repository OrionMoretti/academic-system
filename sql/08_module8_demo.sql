-- 模块 8（微专业与辅修）演示数据；可重复执行。
USE jwc;
SET NAMES utf8mb4;

-- 清理本模块演示数据（按演示编码/学号定位，不动真实数据）
DELETE FROM minor_program_course WHERE program_id IN (SELECT id FROM minor_program WHERE program_code LIKE 'DEMO8-%');
DELETE FROM minor_apply WHERE apply_no LIKE 'DEMO8-%';
DELETE FROM app_extend_study WHERE apply_no LIKE 'DEMO8-%';
DELETE FROM teach_class WHERE class_code LIKE 'DEMO8-%';
DELETE FROM minor_program WHERE program_code LIKE 'DEMO8-%';

-- 1. 微专业：人工智能应用（6 学分）
INSERT INTO minor_program
(id, program_code, program_name, program_type, dept_id, required_credits, gpa_threshold,
 apply_start_time, apply_end_time, study_duration_years, status, description)
VALUES
(1, 'DEMO8-MICRO-AI', '人工智能应用微专业', 'MICRO', 1, 6.0, 3.00,
 DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_ADD(NOW(), INTERVAL 20 DAY), 1.0, 'PUBLISHED',
 '面向软件工程专业的人工智能应用微专业，修完 6 学分颁发微专业证书。');

-- 2. 微专业：数据科学（7 学分）
INSERT INTO minor_program
(id, program_code, program_name, program_type, dept_id, required_credits, gpa_threshold,
 apply_start_time, apply_end_time, study_duration_years, status, description)
VALUES
(2, 'DEMO8-MICRO-DS', '数据科学微专业', 'MICRO', 1, 7.0, 3.00,
 DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_ADD(NOW(), INTERVAL 20 DAY), 1.0, 'PUBLISHED',
 '数据科学微专业，面向全校理工科学生开放。');

-- 3. 辅修专业：软件工程辅修（8 学分）
INSERT INTO minor_program
(id, program_code, program_name, program_type, dept_id, required_credits, gpa_threshold,
 apply_start_time, apply_end_time, study_duration_years, status, description)
VALUES
(3, 'DEMO8-MINOR-SE', '软件工程辅修专业', 'MINOR', 1, 8.0, 3.00,
 DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_ADD(NOW(), INTERVAL 20 DAY), 2.0, 'PUBLISHED',
 '软件工程辅修专业，主修专业与软件工程相近的学生可申请。');

-- 项目课程（人工智能微专业：课程 33/34/35，各 2 学分）
INSERT INTO minor_program_course (program_id, course_id, term_no, credit, assess_type, sort_no) VALUES
(1, 33, 1, 2.0, 'CHECK', 1),
(1, 34, 1, 2.0, 'CHECK', 2),
(1, 35, 2, 2.0, 'CHECK', 3);

-- 数据科学微专业：课程 30/31/32，合计 7 学分
INSERT INTO minor_program_course (program_id, course_id, term_no, credit, assess_type, sort_no) VALUES
(2, 30, 1, 3.0, 'CHECK', 1),
(2, 31, 1, 2.0, 'CHECK', 2),
(2, 32, 2, 2.0, 'CHECK', 3);

-- 软件工程辅修：课程 24/25，合计 8 学分
INSERT INTO minor_program_course (program_id, course_id, term_no, credit, assess_type, sort_no) VALUES
(3, 24, 1, 4.0, 'EXAM', 1),
(3, 25, 2, 4.0, 'EXAM', 2);

-- 项目教学班（当前学期 7，class_type 与项目类型一致）
INSERT INTO teach_class
(id, plan_id, class_code, class_name, course_id, term_id, dept_id, class_type, credit,
 total_hours, capacity, selected_count, main_teacher_id, campus, status, version, remark)
VALUES
(36, NULL, 'DEMO8-MICRO-AI-01', '人工智能应用（微专业班）', 33, 7, 1, 'MICRO', 2.0, 32, 30, 0, 1, '主校区', 'OPEN', 0, '模块8演示教学班'),
(37, NULL, 'DEMO8-MINOR-SE-01', '软件工程辅修（辅修班）', 24, 7, 1, 'MINOR', 4.0, 64, 30, 0, 1, '主校区', 'OPEN', 0, '模块8演示教学班'),
(38, NULL, 'DEMO8-MICRO-DS-01', '数据科学（微专业班）', 30, 7, 1, 'MICRO', 3.0, 48, 30, 0, 1, '主校区', 'OPEN', 0, '模块8演示教学班');

-- 学生申请：20220002 人工智能微专业已通过；20220007 待审核；20220003 辅修待审核
INSERT INTO minor_apply
(id, apply_no, student_id, program_id, apply_type, gpa_snapshot, status, apply_time, finish_time, remark)
VALUES
(1, 'DEMO8-APP-001', 2, 1, 'MICRO', 3.60, 'APPROVED', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY), '演示：已通过'),
(2, 'DEMO8-APP-002', 7, 1, 'MICRO', 3.26, 'PENDING', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL, '演示：待审核'),
(3, 'DEMO8-APP-003', 3, 3, 'MINOR', 3.10, 'PENDING', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, '演示：待审核');

-- 延长修读申请：20220002 辅修延长，待审核
INSERT INTO app_extend_study
(id, apply_no, student_id, extend_type, current_max_end_date, requested_end_date, reason,
 status, apply_time, finish_time, remark)
VALUES
(1, 'DEMO8-EXT-001', 2, 'MINOR', '2027-06-30', '2028-06-30', '辅修课程尚未修完，申请延长一年。',
 'PENDING', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, '演示：待审批');

-- 自增值后移，避免后续插入撞主键
ALTER TABLE minor_program AUTO_INCREMENT = 100;
ALTER TABLE minor_program_course AUTO_INCREMENT = 100;
ALTER TABLE minor_apply AUTO_INCREMENT = 100;
ALTER TABLE app_extend_study AUTO_INCREMENT = 100;
ALTER TABLE teach_class AUTO_INCREMENT = 100;