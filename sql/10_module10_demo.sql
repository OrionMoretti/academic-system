-- 模块 10 学籍管理演示数据（幂等，可重复执行）
USE jwc;
SET NAMES utf8mb4;

SET @term_id := (SELECT id FROM base_term WHERE is_current = 1 AND deleted = 0 ORDER BY id DESC LIMIT 1);

-- 1. 当前学期注册：60 名学生全部注册，缴费状态为已缴清（演示数据中 20220002 有欠费记录，注册会被拦截）
INSERT INTO stu_register (student_id, term_id, register_type, register_status, register_time, operator_id, fee_cleared, remark)
SELECT s.id, @term_id, 'NORMAL', 'REGISTERED', NOW(), 1, 1, '模块10演示注册'
FROM base_student s
WHERE s.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM stu_register r WHERE r.deleted = 0 AND r.student_id = s.id AND r.term_id = @term_id);

-- 2. 专业历史：为每名学生建立当前专业/班级历史
INSERT INTO stu_major_history (student_id, major_id, direction_id, class_id, start_term_id, change_type, status, remark)
SELECT s.id, s.major_id, s.direction_id, s.class_id, @term_id, 'INITIAL', 1, '入学专业'
FROM base_student s
WHERE s.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM stu_major_history h WHERE h.deleted = 0 AND h.student_id = s.id);

-- 3. 学籍异动：1 条已通过休学（20020003），1 条待系部审核转专业（20220006）
INSERT INTO stu_status_change (change_no, student_id, change_type, from_status, to_status, effective_date, expected_end_date,
                               target_major_id, target_direction_id, target_class_id, reason, status, apply_time, finish_time, operator_id)
SELECT 'XJ-DEMO-SUSPEND-001', s.id, 'SUSPEND', 'ENROLLED', 'SUSPENDED', '2025-09-01', '2026-08-31',
       NULL, NULL, NULL, '因病休学一年（演示）', 'APPROVED', '2025-08-20 10:00:00', '2025-08-22 15:00:00', 1
FROM base_student s WHERE s.student_no = '20220003'
  AND NOT EXISTS (SELECT 1 FROM stu_status_change c WHERE c.change_no = 'XJ-DEMO-SUSPEND-001');

INSERT INTO stu_status_change (change_no, student_id, change_type, from_status, to_status, effective_date, expected_end_date,
                               target_major_id, target_direction_id, target_class_id, reason, status, apply_time, operator_id)
SELECT 'XJ-DEMO-TRANSFER-001', s.id, 'CHANGE_MAJOR', 'ENROLLED', 'ENROLLED', '2025-09-01', NULL,
       (SELECT id FROM base_major WHERE major_code = 'SE' AND deleted = 0 LIMIT 1),
       NULL,
       (SELECT id FROM base_class WHERE class_code = 'SE2022-2' AND deleted = 0 LIMIT 1),
       '专业兴趣调整，申请转入软件工程专业（演示）', 'PENDING', NOW(), 1
FROM base_student s WHERE s.student_no = '20220006'
  AND NOT EXISTS (SELECT 1 FROM stu_status_change c WHERE c.change_no = 'XJ-DEMO-TRANSFER-001');

-- 4. 处分：1 条有效警告（20220008）
INSERT INTO stu_discipline (student_id, discipline_type, reason, decision_no, decision_date, status, remark)
SELECT s.id, 'WARNING', '考试违纪警告（演示）', 'XJ-CF-2025-001', '2025-06-20', 'ACTIVE', '演示数据'
FROM base_student s WHERE s.student_no = '20220008'
  AND NOT EXISTS (SELECT 1 FROM stu_discipline d WHERE d.decision_no = 'XJ-CF-2025-001');

-- 5. 学分认定：1 条待审核的创新学分（20220010）
INSERT INTO stu_credit_recognition (student_id, source_type, course_id, category_id, credits, title,
                                    recognition_term_id, status, remark)
SELECT s.id, 'INNOVATION',
       (SELECT id FROM base_course WHERE course_code = 'GE999' AND deleted = 0 LIMIT 1),
       (SELECT id FROM base_course_category WHERE category_code = 'ELECTIVE' AND deleted = 0 LIMIT 1),
       2.0, '全国大学生数学建模竞赛省级二等奖（演示）', @term_id, 'PENDING', '模块10演示认定'
FROM base_student s WHERE s.student_no = '20220010'
  AND NOT EXISTS (SELECT 1 FROM stu_credit_recognition r WHERE r.student_id = s.id AND r.title LIKE '%数学建模%');