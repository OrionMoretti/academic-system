-- 模块 6 演示数据：考试安排、考场、监考、考生、补缓考申请、统考成绩
-- 幂等：先清理 DEMO6 前缀数据，再插入。
USE jwc;
SET NAMES utf8mb4;

DELETE FROM exam_student WHERE exam_id IN (SELECT id FROM exam_arrangement WHERE exam_no LIKE 'DEMO6-%');
DELETE FROM exam_invigilator WHERE exam_id IN (SELECT id FROM exam_arrangement WHERE exam_no LIKE 'DEMO6-%');
DELETE FROM exam_room WHERE exam_id IN (SELECT id FROM exam_arrangement WHERE exam_no LIKE 'DEMO6-%');
DELETE FROM exam_special_apply WHERE apply_no LIKE 'DEMO6-%';
DELETE FROM exam_arrangement WHERE exam_no LIKE 'DEMO6-%';
DELETE FROM exam_unified_score WHERE remark = 'DEMO6';

-- 考试安排：term 7，class 23/25/27/29 的期末考试 + class27 缓考考试
INSERT INTO exam_arrangement
(exam_no, term_id, class_id, course_id, exam_type, exam_name, exam_date, start_time, end_time,
 duration_minutes, seat_count, status, publish_time, remark)
VALUES
('DEMO6-F1', 7, 23, 46, 'FINAL', '2025-2026-1 毕业实习期末考试', '2026-12-15', '09:00:00', '11:00:00', 120, 0, 'PUBLISHED', NOW(), 'DEMO6'),
('DEMO6-F2', 7, 25, 29, 'FINAL', '2025-2026-1 软件体系结构期末考试', '2026-12-16', '09:00:00', '11:00:00', 120, 0, 'PUBLISHED', NOW(), 'DEMO6'),
('DEMO6-F3', 7, 27, 30, 'FINAL', '2025-2026-1 科技论文分布式系统期末考试', '2026-12-17', '14:00:00', '16:00:00', 120, 0, 'PUBLISHED', NOW(), 'DEMO6'),
('DEMO6-F4', 7, 29, 32, 'FINAL', '2025-2026-1 大数据技术基础期末考试', '2026-12-18', '09:00:00', '11:00:00', 120, 0, 'PUBLISHED', NOW(), 'DEMO6'),
('DEMO6-D1', 7, 27, 30, 'DELAYED', '2025-2026-1 科技论文分布式系统缓考', '2026-12-20', '09:00:00', '11:00:00', 120, 0, 'PUBLISHED', NOW(), 'DEMO6');

-- 考场（每个考试一个考场）
INSERT INTO exam_room(exam_id, classroom_id, seat_count, room_order, remark)
SELECT e.id, 6, 100, 1, 'DEMO6' FROM exam_arrangement e WHERE e.exam_no = 'DEMO6-F1';
INSERT INTO exam_room(exam_id, classroom_id, seat_count, room_order, remark)
SELECT e.id, 1, 60, 1, 'DEMO6' FROM exam_arrangement e WHERE e.exam_no = 'DEMO6-F2';
INSERT INTO exam_room(exam_id, classroom_id, seat_count, room_order, remark)
SELECT e.id, 6, 100, 1, 'DEMO6' FROM exam_arrangement e WHERE e.exam_no = 'DEMO6-F3';
INSERT INTO exam_room(exam_id, classroom_id, seat_count, room_order, remark)
SELECT e.id, 2, 60, 1, 'DEMO6' FROM exam_arrangement e WHERE e.exam_no = 'DEMO6-F4';
INSERT INTO exam_room(exam_id, classroom_id, seat_count, room_order, remark)
SELECT e.id, 7, 100, 1, 'DEMO6' FROM exam_arrangement e WHERE e.exam_no = 'DEMO6-D1';

UPDATE exam_arrangement e
SET e.seat_count = (SELECT COALESCE(SUM(r.seat_count), 0) FROM exam_room r WHERE r.deleted = 0 AND r.exam_id = e.id)
WHERE e.exam_no LIKE 'DEMO6-%';

-- 监考（每考场 2 人，1 主监考 + 1 监考）
INSERT INTO exam_invigilator(exam_id, room_id, teacher_id, role, remark)
SELECT e.id, r.id, 1, 'CHIEF', 'DEMO6'
FROM exam_arrangement e JOIN exam_room r ON r.exam_id = e.id
WHERE e.exam_no IN ('DEMO6-F1','DEMO6-F4');
INSERT INTO exam_invigilator(exam_id, room_id, teacher_id, role, remark)
SELECT e.id, r.id, 2, 'INVIGILATOR', 'DEMO6'
FROM exam_arrangement e JOIN exam_room r ON r.exam_id = e.id
WHERE e.exam_no IN ('DEMO6-F1','DEMO6-F4');

INSERT INTO exam_invigilator(exam_id, room_id, teacher_id, role, remark)
SELECT e.id, r.id, 9, 'CHIEF', 'DEMO6'
FROM exam_arrangement e JOIN exam_room r ON r.exam_id = e.id
WHERE e.exam_no IN ('DEMO6-F2','DEMO6-F3');
INSERT INTO exam_invigilator(exam_id, room_id, teacher_id, role, remark)
SELECT e.id, r.id, 10, 'INVIGILATOR', 'DEMO6'
FROM exam_arrangement e JOIN exam_room r ON r.exam_id = e.id
WHERE e.exam_no IN ('DEMO6-F2','DEMO6-F3');

INSERT INTO exam_invigilator(exam_id, room_id, teacher_id, role, remark)
SELECT e.id, r.id, 3, 'CHIEF', 'DEMO6'
FROM exam_arrangement e JOIN exam_room r ON r.exam_id = e.id
WHERE e.exam_no = 'DEMO6-D1';
INSERT INTO exam_invigilator(exam_id, room_id, teacher_id, role, remark)
SELECT e.id, r.id, 4, 'INVIGILATOR', 'DEMO6'
FROM exam_arrangement e JOIN exam_room r ON r.exam_id = e.id
WHERE e.exam_no = 'DEMO6-D1';

-- 考生：按教学班已选名单生成
INSERT IGNORE INTO exam_student(exam_id, student_id, exam_status)
SELECT e.id, es.student_id, 'NORMAL'
FROM exam_arrangement e
JOIN enroll_selection es ON es.class_id = e.class_id AND es.status = 'SELECTED' AND es.deleted = 0
WHERE e.exam_no LIKE 'DEMO6-%' AND e.exam_no <> 'DEMO6-D1';

-- 缓考考试只给已申请缓考的学生生成名单
INSERT IGNORE INTO exam_student(exam_id, student_id, exam_status)
SELECT e.id, 1, 'DELAYED'
FROM exam_arrangement e WHERE e.exam_no = 'DEMO6-D1';

-- 排座：按学号分配到考场座位
UPDATE exam_student s
JOIN (
    SELECT es.id, CONCAT(er.room_order, '-', LPAD(ROW_NUMBER() OVER (PARTITION BY es.exam_id ORDER BY st.student_no), 2, '0')) AS seat_no
    FROM exam_student es
    JOIN base_student st ON st.id = es.student_id
    JOIN exam_arrangement e ON e.id = es.exam_id
    JOIN exam_room er ON er.exam_id = e.id
    WHERE es.deleted = 0 AND e.exam_no LIKE 'DEMO6-%'
) t ON t.id = s.id
SET s.seat_no = t.seat_no;

UPDATE exam_student s
JOIN exam_arrangement e ON e.id = s.exam_id
JOIN exam_room er ON er.exam_id = e.id
SET s.room_id = er.id, s.admission_no = CONCAT(e.exam_no, '-', s.student_id)
WHERE s.deleted = 0 AND e.exam_no LIKE 'DEMO6-%';

-- 缓考申请样例：学生 1 对 DEMO6-F3 申请缓考
INSERT INTO exam_special_apply
(apply_no, student_id, class_id, term_id, apply_type, reason, status, exam_id, apply_time, finish_time, remark)
VALUES
('DEMO6-SP-DELAY-01', 1, 27, 7, 'DELAY', '突发疾病，附医院证明', 'PENDING',
 (SELECT id FROM exam_arrangement WHERE exam_no = 'DEMO6-D1'), NOW(), NULL, 'DEMO6');

-- 补考申请样例（历史学期，仅用于列表/审批演示）
INSERT INTO exam_special_apply
(apply_no, student_id, class_id, term_id, apply_type, reason, status, apply_time, remark)
VALUES
('DEMO6-SP-MAKEUP-01', 1, 4, 1, 'MAKEUP', '不及格课程补考报名', 'PENDING', NOW(), 'DEMO6');

-- 统考成绩：计算机等级 / 英语等级
INSERT INTO exam_unified_score
(student_id, exam_type, exam_name, exam_date, score, level_result, certificate_no, source, status, remark)
VALUES
(1, 'COMPUTER_LEVEL', '全国计算机等级考试二级', '2025-09-20', 86.00, '合格', 'NCRE2025001', 'IMPORT', 'VALID', 'DEMO6'),
(2, 'COMPUTER_LEVEL', '全国计算机等级考试二级', '2025-09-20', 58.00, '不合格', 'NCRE2025002', 'IMPORT', 'VALID', 'DEMO6'),
(3, 'ENGLISH_LEVEL', '全国大学英语四级考试', '2025-12-13', 512.00, '通过', 'CET42025003', 'IMPORT', 'VALID', 'DEMO6');