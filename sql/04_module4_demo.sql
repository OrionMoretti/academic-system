-- ============================================================
-- 模块 4 选课管理演示数据（幂等，可重复执行）
-- 依赖：sql/01_schema.sql、sql/02_data.sql、sql/03_demo_business.sql
-- 内容：R4 先到先得轮次、R5 抽签轮次、学费账单、教材、重修申请样例
-- ============================================================
USE jwc;
SET NAMES utf8mb4;

-- 清理上一轮演示轮次（只清理演示轮次，不动历史数据）
DELETE e FROM enroll_selection e
JOIN enroll_round r ON r.id = e.round_id
WHERE r.round_code IN ('R4-DEMO', 'R5-DEMO');

DELETE lr FROM enroll_lottery_result lr
JOIN enroll_round r ON r.id = lr.round_id
WHERE r.round_code IN ('R4-DEMO', 'R5-DEMO');

DELETE rc FROM enroll_round_class rc
JOIN enroll_round r ON r.id = rc.round_id
WHERE r.round_code IN ('R4-DEMO', 'R5-DEMO');

DELETE rs FROM enroll_round_scope rs
JOIN enroll_round r ON r.id = rs.round_id
WHERE r.round_code IN ('R4-DEMO', 'R5-DEMO');

DELETE FROM enroll_round WHERE term_id = 7 AND round_code IN ('R4-DEMO', 'R5-DEMO');

-- R4：先到先得（演示窗口按执行当天动态生成，答辩当天也处于开放状态）
INSERT INTO enroll_round
(term_id, round_code, round_name, round_type, mode, scope_desc,
 start_time, end_time, lottery_time, withdraw_start_time, withdraw_end_time,
 max_credits, min_credits, allow_withdraw, status, sort_no, remark,
 create_time, update_time)
VALUES
(7, 'R4-DEMO', '第4轮：专业选修补选（先到先得）', 'ELECTIVE', 'FIRST_COME', '2022级软件工程专业',
 DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 21 DAY), NULL,
 DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 21 DAY),
 30.0, 15.0, 1, 'PUBLISHED', 4, '模块4演示轮次：先到先得',
 NOW(), NOW());

-- R5：抽签（窗口结束后由管理员执行开奖；答辩时可手动关闭后开奖）
INSERT INTO enroll_round
(term_id, round_code, round_name, round_type, mode, scope_desc,
 start_time, end_time, lottery_time, withdraw_start_time, withdraw_end_time,
 max_credits, min_credits, allow_withdraw, status, sort_no, remark,
 create_time, update_time)
VALUES
(7, 'R5-DEMO', '第5轮：专业拓展选修（抽签）', 'ELECTIVE', 'LOTTERY', '2022级软件工程专业',
 DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 3 DAY), DATE_ADD(NOW(), INTERVAL 3 DAY),
 DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 3 DAY),
 30.0, 15.0, 1, 'PUBLISHED', 5, '模块4演示轮次：抽签',
 NOW(), NOW());

-- 轮次范围：按专业。EnrollmentService#applies 支持 MAJOR/GRADE/CLASS/STUDENT 等。
INSERT INTO enroll_round_scope (round_id, scope_type, ref_id, remark, create_time, update_time)
SELECT r.id, 'MAJOR', 1, '软件工程专业', NOW(), NOW()
FROM enroll_round r
WHERE r.term_id = 7 AND r.round_code IN ('R4-DEMO', 'R5-DEMO');

-- 开放教学班（容量取教学班容量；reserved_seats 为重修/特殊预留）
INSERT INTO enroll_round_class (round_id, class_id, capacity_limit, reserved_seats, sort_no, remark, create_time, update_time)
SELECT r.id, c.id, NULL, 0,
       CASE r.round_code WHEN 'R4-DEMO' THEN c.id - 20 ELSE c.id - 30 END,
       '模块4演示开放班', NOW(), NOW()
FROM enroll_round r
JOIN teach_class c ON c.term_id = 7 AND c.status = 'OPEN' AND c.deleted = 0
WHERE r.term_id = 7
  AND r.round_code = 'R4-DEMO'
  AND c.id IN (26, 30, 31, 33);

INSERT INTO enroll_round_class (round_id, class_id, capacity_limit, reserved_seats, sort_no, remark, create_time, update_time)
SELECT r.id, c.id, NULL, 0,
       CASE r.round_code WHEN 'R5-DEMO' THEN c.id - 20 ELSE c.id - 30 END,
       '模块4演示开放班', NOW(), NOW()
FROM enroll_round r
JOIN teach_class c ON c.term_id = 7 AND c.status = 'OPEN' AND c.deleted = 0
WHERE r.term_id = 7
  AND r.round_code = 'R5-DEMO'
  AND c.id IN (26, 28, 29, 32, 33);

-- 学费账单：演示“未缴费不能选课”。20220002 故意保留欠费，其余学生已缴。
INSERT INTO fee_bill
(bill_no, student_id, term_id, bill_type, total_amount, paid_amount, discount_amount,
 status, due_date, paid_time, remark, create_time, update_time)
SELECT CONCAT('TUIT-2025-2026-1-', s.student_no), s.id, 7, 'TUITION', 20000.00,
       CASE WHEN s.student_no = '20220002' THEN 0.00 ELSE 20000.00 END, 0.00,
       CASE WHEN s.student_no = '20220002' THEN 'UNPAID' ELSE 'PAID' END,
       '2025-09-30',
       CASE WHEN s.student_no = '20220002' THEN NULL ELSE NOW() END,
       '2025-2026学年学费（演示）', NOW(), NOW()
FROM base_student s
WHERE s.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM fee_bill b
      WHERE b.bill_no = CONCAT('TUIT-2025-2026-1-', s.student_no) AND b.deleted = 0
  );

INSERT INTO fee_bill_item
(bill_id, fee_type, course_id, class_id, credits, unit_price, multiplier, amount,
 retake_attempt_no, remark, create_time, update_time)
SELECT b.id, 'TUITION', NULL, NULL, NULL, b.total_amount, 1.00, b.total_amount,
       NULL, '学年学费', NOW(), NOW()
FROM fee_bill b
WHERE b.bill_no LIKE 'TUIT-2025-2026-1-%'
  AND b.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM fee_bill_item i WHERE i.bill_id = b.id AND i.deleted = 0);

-- 教材：基础教材 + 教学班指定教材，便于演示“订购课程教材”
INSERT INTO base_textbook
(isbn, title, author, publisher, edition, price, status, remark, create_time, update_time)
VALUES
('9787115428028', '软件工程导论（第6版）', '张海藩、牟永敏', '清华大学出版社', '第6版', 59.00, 1, '演示教材', NOW(), NOW()),
('9787111672432', '软件架构设计：大型网站技术架构与业务架构融合之道', '余春龙', '机械工业出版社', '第1版', 89.00, 1, '演示教材', NOW(), NOW())
ON DUPLICATE KEY UPDATE
 title = VALUES(title), author = VALUES(author), publisher = VALUES(publisher),
 edition = VALUES(edition), price = VALUES(price), status = 1, deleted = 0,
 update_time = VALUES(update_time);

INSERT INTO teach_textbook (class_id, textbook_id, order_required, discount_price, remark, create_time, update_time)
SELECT 25, t.id, 1, ROUND(t.price * 0.85, 2), '软件架构设计课程指定教材', NOW(), NOW()
FROM base_textbook t
WHERE t.isbn = '9787111672432' AND t.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM teach_textbook tt WHERE tt.class_id = 25 AND tt.textbook_id = t.id AND tt.deleted = 0);

INSERT INTO teach_textbook (class_id, textbook_id, order_required, discount_price, remark, create_time, update_time)
SELECT 23, t.id, 1, ROUND(t.price * 0.85, 2), '毕业实习参考教材', NOW(), NOW()
FROM base_textbook t
WHERE t.isbn = '9787115428028' AND t.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM teach_textbook tt WHERE tt.class_id = 23 AND tt.textbook_id = t.id AND tt.deleted = 0);

-- 重修教学班：为“重修/刷分”演示单独开一个教学班（离散数学，3 学分）
INSERT INTO teach_class
(plan_id, class_code, class_name, course_id, term_id, dept_id, class_type, credit,
 total_hours, capacity, selected_count, main_teacher_id, campus, status, version,
 remark, create_time, update_time)
SELECT NULL, '2025-2026-1-RT-DM-01', '离散数学重修班', 15, 7, 1, 'RETAKE', 3.0,
       48, 30, 0, 1, '旗山', 'OPEN', 0,
       '模块4演示重修教学班', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM teach_class WHERE class_code = '2025-2026-1-RT-DM-01' AND deleted = 0);

-- 重修申请样例 1：20220001 的大学物理（课程 8，4 学分，公共基础课）不及格，首次重修 50%
-- 学分单价 = 20000 × 4 ÷ 165 = 484.85（高于公共基础课 282 下限），484.85 × 4 × 0.5 = 969.70
INSERT INTO enroll_retake_apply
(apply_no, student_id, course_id, term_id, retake_type, original_grade_id, attempt_no,
 reason, fee_amount, fee_status, status, linked_selection_id, audit_by, audit_time,
 apply_time, remark, create_time, update_time)
SELECT 'RT-DEMO-2025-1-0001', 1, 8, 7, 'RETAKE', 6, 2,
       '大学物理不及格，申请重修', 969.70, 'UNPAID', 'PENDING', NULL, NULL, NULL,
       NOW(), '模块4演示重修申请（484.85元/学分 × 4学分 × 0.5）', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM enroll_retake_apply WHERE apply_no = 'RT-DEMO-2025-1-0001');

-- 重修申请样例 2：20220058 的离散数学（课程 15，3 学分）不及格，首次重修 50%
-- 484.85 × 3 × 0.5 = 727.28
INSERT INTO enroll_retake_apply
(apply_no, student_id, course_id, term_id, retake_type, original_grade_id, attempt_no,
 reason, fee_amount, fee_status, status, linked_selection_id, audit_by, audit_time,
 apply_time, remark, create_time, update_time)
SELECT 'RT-DEMO-2025-1-0002', 58, 15, 7, 'RETAKE', NULL, 2,
       '离散数学不及格，申请重修', 727.28, 'UNPAID', 'PENDING', NULL, NULL, NULL,
       NOW(), '模块4演示重修申请（484.85元/学分 × 3学分 × 0.5）', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM enroll_retake_apply WHERE apply_no = 'RT-DEMO-2025-1-0002');

-- 重修教学班排课：保证模块 3 的“发布课表”校验不会因重修班未排课而失败
INSERT INTO teach_schedule
(class_id, term_id, classroom_id, time_slot_id, week_start, week_end, week_pattern,
 schedule_type, status, publish_status, publish_time, remark, create_time, update_time)
SELECT c.id, 7, 1, 2, 1, 18, 'ALL', 'THEORY', 1, 'PUBLISHED', NOW(),
       '重修班演示排课（周一第3-4节）', NOW(), NOW()
FROM teach_class c
WHERE c.class_code = '2025-2026-1-RT-DM-01' AND c.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM teach_schedule s
      WHERE s.class_id = c.id AND s.term_id = 7 AND s.deleted = 0 AND s.status = 1
  );

-- 便于演示：输出本轮演示轮次 ID
SELECT id, round_code, round_name, mode, status, start_time, end_time
FROM enroll_round WHERE term_id = 7 AND round_code IN ('R4-DEMO', 'R5-DEMO')
ORDER BY sort_no;