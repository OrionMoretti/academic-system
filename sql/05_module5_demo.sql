-- 模块 5 演示数据：成绩考核方案、分项成绩、评教任务
-- 幂等：先清理固定演示数据，再重建；不依赖固定主键
USE jwc;
SET NAMES utf8mb4;

-- 1. 2025-2026-1 软件工程专业 class 27（T2010 百分制班）考核方案
DELETE FROM grade_assess_config WHERE class_id = 27;
INSERT INTO grade_assess_config
(class_id, component_type, component_name, weight, full_score, sort_no, status, create_by, update_by)
VALUES
(27, 'USUAL', '平时成绩', 30.00, 100.00, 1, 1, 1, 1),
(27, 'MIDTERM', '半期成绩', 20.00, 100.00, 2, 1, 1, 1),
(27, 'EXPERIMENT', '实验成绩', 0.00, 100.00, 3, 1, 1, 1),
(27, 'FINAL', '期末成绩', 50.00, 100.00, 4, 1, 1, 1);

-- 2. 分项成绩：按学号生成稳定的演示分数（无需逐生手写）
DELETE FROM grade_component_score WHERE class_id = 27;
INSERT INTO grade_component_score
(class_id, student_id, component_type, score, recorded_by, recorded_time)
SELECT 27, es.student_id, 'USUAL', 72 + MOD(es.student_id * 3, 24), 13, NOW()
FROM enroll_selection es
WHERE es.deleted = 0 AND es.class_id = 27 AND es.status = 'SELECTED';

INSERT INTO grade_component_score
(class_id, student_id, component_type, score, recorded_by, recorded_time)
SELECT 27, es.student_id, 'MIDTERM', 60 + MOD(es.student_id * 5, 36), 13, NOW()
FROM enroll_selection es
WHERE es.deleted = 0 AND es.class_id = 27 AND es.status = 'SELECTED';

INSERT INTO grade_component_score
(class_id, student_id, component_type, score, recorded_by, recorded_time)
SELECT 27, es.student_id, 'FINAL', 55 + MOD(es.student_id * 7, 41), 13, NOW()
FROM enroll_selection es
WHERE es.deleted = 0 AND es.class_id = 27 AND es.status = 'SELECTED';

-- 3. 评教任务：期中评教（覆盖 class 27 与 class 29）
DELETE FROM eval_answer WHERE record_id IN (SELECT id FROM eval_record WHERE task_id IN (SELECT id FROM eval_task WHERE title = '2025-2026-1 课程期中评议'));
DELETE FROM eval_record WHERE task_id IN (SELECT id FROM eval_task WHERE title = '2025-2026-1 课程期中评议');
DELETE FROM eval_task_class WHERE task_id IN (SELECT id FROM eval_task WHERE title = '2025-2026-1 课程期中评议');
DELETE FROM eval_question WHERE task_id IN (SELECT id FROM eval_task WHERE title = '2025-2026-1 课程期中评议');
DELETE FROM eval_task WHERE title = '2025-2026-1 课程期中评议';

INSERT INTO eval_task
(term_id, task_type, title, start_time, end_time, status, anonymous, description, create_by, update_by)
VALUES
(7, 'MIDTERM', '2025-2026-1 课程期中评议', DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 'RUNNING', 1, '模块 5 演示评教任务', 1, 1);

SET @eval_task_id = (SELECT id FROM eval_task WHERE title = '2025-2026-1 课程期中评议' LIMIT 1);

INSERT INTO eval_question
(task_id, question_no, question_text, question_type, max_score, sort_no, required, create_by, update_by)
VALUES
(@eval_task_id, 1, '教师教学态度认真，备课充分', 'RATING', 5.00, 1, 1, 1, 1),
(@eval_task_id, 2, '讲解清晰，重点难点突出', 'RATING', 5.00, 2, 1, 1, 1),
(@eval_task_id, 3, '课堂互动充分，能关注学生反馈', 'RATING', 5.00, 3, 1, 1, 1),
(@eval_task_id, 4, '作业布置与批改及时、有针对性', 'RATING', 5.00, 4, 1, 1, 1),
(@eval_task_id, 5, '对本课程教学的其他建议', 'TEXT', 5.00, 5, 0, 1, 1);

INSERT INTO eval_task_class (task_id, class_id, teacher_id, status, create_by, update_by)
SELECT @eval_task_id, c.id, c.main_teacher_id, 'PENDING', 1, 1
FROM teach_class c WHERE c.deleted = 0 AND c.id IN (27, 29);

-- 4. 成绩修改申请演示：不以固定记录主键写死，交付时由接口演示更直观
--    （保留手工演示，避免 SQL 绑死某条成绩记录）