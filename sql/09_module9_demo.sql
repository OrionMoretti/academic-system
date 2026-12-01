-- 模块 9 演示数据：10 条内置流程 + 10 类申请样例 + 2 条待办流程
-- 可重复执行：只清理 DEMO9 前缀数据
USE jwc;
SET NAMES utf8mb4;

DELETE FROM wf_record WHERE instance_id IN (SELECT id FROM wf_instance WHERE instance_no LIKE 'WF-DEMO9-%');
DELETE FROM wf_task WHERE instance_id IN (SELECT id FROM wf_instance WHERE instance_no LIKE 'WF-DEMO9-%');
DELETE FROM wf_urge WHERE instance_id IN (SELECT id FROM wf_instance WHERE instance_no LIKE 'WF-DEMO9-%');
DELETE FROM wf_instance WHERE instance_no LIKE 'WF-DEMO9-%';

DELETE FROM app_direction_split WHERE apply_no LIKE 'DEMO9-%';
DELETE FROM app_major_transfer WHERE apply_no LIKE 'DEMO9-%';
DELETE FROM app_innovation_credit WHERE apply_no LIKE 'DEMO9-%';
DELETE FROM app_certificate_print WHERE apply_no LIKE 'DEMO9-%';
DELETE FROM app_bank_account_change WHERE apply_no LIKE 'DEMO9-%';
DELETE FROM app_attendance_exemption WHERE apply_no LIKE 'DEMO9-%';
DELETE FROM app_veteran_exemption WHERE apply_no LIKE 'DEMO9-%';
DELETE FROM app_early_graduation WHERE apply_no LIKE 'DEMO9-%';
DELETE FROM app_credit_override WHERE apply_no LIKE 'DEMO9-%';
DELETE FROM app_extend_study WHERE apply_no LIKE 'DEMO9-%';

DELETE FROM wf_node_definition WHERE definition_id IN (SELECT id FROM wf_definition WHERE flow_code IN
  ('DIRECTION_SPLIT','MAJOR_TRANSFER','INNOVATION_CREDIT','CERTIFICATE_PRINT','BANK_ACCOUNT_CHANGE',
   'ATTENDANCE_EXEMPTION','VETERAN_EXEMPTION','EARLY_GRADUATION','CREDIT_OVERRIDE','EXTEND_STUDY'));
DELETE FROM wf_definition WHERE flow_code IN
  ('DIRECTION_SPLIT','MAJOR_TRANSFER','INNOVATION_CREDIT','CERTIFICATE_PRINT','BANK_ACCOUNT_CHANGE',
   'ATTENDANCE_EXEMPTION','VETERAN_EXEMPTION','EARLY_GRADUATION','CREDIT_OVERRIDE','EXTEND_STUDY');

INSERT INTO wf_definition(flow_code,flow_name,business_type,version_no,description,status) VALUES
('DIRECTION_SPLIT','专业方向分流申请','DIRECTION_SPLIT',1,'系部初审、教务复审',1),
('MAJOR_TRANSFER','转专业申请','MAJOR_TRANSFER',1,'系部初审、教务复审',1),
('INNOVATION_CREDIT','创新创业学分认定','INNOVATION_CREDIT',1,'系部初审、教务复审',1),
('CERTIFICATE_PRINT','证明打印申请','CERTIFICATE_PRINT',1,'系部初审、教务复审',1),
('BANK_ACCOUNT_CHANGE','银行账号变动申请','BANK_ACCOUNT_CHANGE',1,'系部初审、教务复审',1),
('ATTENDANCE_EXEMPTION','免听/间听申请','ATTENDANCE_EXEMPTION',1,'系部初审、教务复审',1),
('VETERAN_EXEMPTION','退伍学生课程免修','VETERAN_EXEMPTION',1,'系部初审、教务复审',1),
('EARLY_GRADUATION','提前毕业申请','EARLY_GRADUATION',1,'系部初审、教务复审',1),
('CREDIT_OVERRIDE','超限/低学分审批','CREDIT_OVERRIDE',1,'系部初审、教务复审',1),
('EXTEND_STUDY','延长修读申请','EXTEND_STUDY',1,'系部初审、教务复审',1);

INSERT INTO wf_node_definition(definition_id,node_code,node_name,node_order,node_type,approver_type,approver_value,allow_withdraw,timeout_hours)
SELECT id,'DEPT_REVIEW','系部初审',1,'APPROVE','DEPT_ROLE','DEPT_SECRETARY',1,48 FROM wf_definition WHERE flow_code IN
('DIRECTION_SPLIT','MAJOR_TRANSFER','INNOVATION_CREDIT','CERTIFICATE_PRINT','BANK_ACCOUNT_CHANGE',
 'ATTENDANCE_EXEMPTION','VETERAN_EXEMPTION','EARLY_GRADUATION','CREDIT_OVERRIDE','EXTEND_STUDY');
INSERT INTO wf_node_definition(definition_id,node_code,node_name,node_order,node_type,approver_type,approver_value,allow_withdraw,timeout_hours)
SELECT id,'ACADEMIC_REVIEW','教务复审',2,'APPROVE','ROLE','ACADEMIC_ADMIN',1,48 FROM wf_definition WHERE flow_code IN
('DIRECTION_SPLIT','MAJOR_TRANSFER','INNOVATION_CREDIT','CERTIFICATE_PRINT','BANK_ACCOUNT_CHANGE',
 'ATTENDANCE_EXEMPTION','VETERAN_EXEMPTION','EARLY_GRADUATION','CREDIT_OVERRIDE','EXTEND_STUDY');

INSERT INTO app_direction_split(apply_no,student_id,major_id,target_direction_id,study_term_id,reason,status,apply_time,remark)
VALUES('DEMO9-DIR-001',1,1,2,7,'希望转入软件工程方向（演示）','APPROVED',NOW(),'演示数据');
INSERT INTO app_major_transfer(apply_no,student_id,from_major_id,to_major_id,effective_term_id,reason,status,apply_time,remark)
VALUES('DEMO9-TRA-001',1,1,2,7,'对数据科学方向更感兴趣（演示）','REJECTED',NOW(),'演示数据');
INSERT INTO app_innovation_credit(apply_no,student_id,source_type,title,credits,category_id,status,apply_time,remark)
VALUES('DEMO9-INN-001',1,'COMPETITION','全国大学生数学建模竞赛校赛一等奖',2.0,8,'APPROVED',NOW(),'演示数据');
INSERT INTO app_certificate_print(apply_no,student_id,certificate_type,language,purpose,copies,status,apply_time,remark)
VALUES('DEMO9-CER-001',1,'ENROLLMENT','ZH','实习单位要求',2,'APPROVED',NOW(),'演示数据');
INSERT INTO app_bank_account_change(apply_no,student_id,new_bank_name,new_account_no,reason,status,apply_time,remark)
VALUES('DEMO9-BAN-001',1,'中国建设银行','6217000000000000001','银行卡更换（演示）','PENDING',NOW(),'演示数据');
INSERT INTO app_attendance_exemption(apply_no,student_id,term_id,class_id,apply_type,reason,gpa_snapshot,conflict_desc,status,apply_time,remark)
VALUES('DEMO9-ATT-001',1,7,27,'免听','课程冲突申请免听（演示）','2.39','与数据结构课程时间冲突','REJECTED',NOW(),'演示数据');
INSERT INTO app_veteran_exemption(apply_no,student_id,course_id,enlistment_date,discharge_date,reason,status,apply_time,remark)
VALUES('DEMO9-VET-001',1,8,'2020-09-01','2022-09-01','退伍复学课程免修（演示）','APPROVED',NOW(),'演示数据');
INSERT INTO app_early_graduation(apply_no,student_id,program_id,expected_graduation_term_id,gpa_snapshot,earned_credits,reason,status,apply_time,remark)
VALUES('DEMO9-EAR-001',1,1,8,'3.60',165.0,'已修满培养方案学分申请提前毕业（演示）','PENDING',NOW(),'演示数据');
INSERT INTO app_credit_override(apply_no,student_id,term_id,current_credits,requested_credits,override_type,reason,status,apply_time,remark)
VALUES('DEMO9-CRE-001',1,7,31.0,31.0,'OVERLOAD','本学期修读 31 学分申请超限审批（演示）','APPROVED',NOW(),'演示数据');
INSERT INTO app_extend_study(apply_no,student_id,extend_type,requested_end_date,reason,status,apply_time,remark)
VALUES('DEMO9-EXT-001',1,'MAJOR','2027-07-01','主修专业延长一年（演示）','PENDING',NOW(),'演示数据');

-- 为两条 PENDING 申请创建真实待办：银行账号（系部初审）+ 延长修读（系部初审）
INSERT INTO wf_instance(instance_no,definition_id,business_type,business_id,title,applicant_id,applicant_dept_id,current_node_code,status,submit_time)
SELECT 'WF-DEMO9-BANK-001',d.id,'BANK_ACCOUNT_CHANGE',a.id,'银行账号变动申请',a.student_id,1,'DEPT_REVIEW','PENDING',NOW()
FROM wf_definition d JOIN app_bank_account_change a ON a.apply_no='DEMO9-BAN-001'
WHERE d.flow_code='BANK_ACCOUNT_CHANGE' AND d.status=1;
SET @wf1 = LAST_INSERT_ID();
UPDATE app_bank_account_change SET wf_instance_id=@wf1 WHERE apply_no='DEMO9-BAN-001';
INSERT INTO wf_task(instance_id,node_code,node_order,assignee_id,assignee_role,assignee_dept_id,status,deadline_time)
VALUES(@wf1,'DEPT_REVIEW',1,3,'DEPT_SECRETARY',1,'PENDING',DATE_ADD(NOW(), INTERVAL 48 HOUR));
INSERT INTO wf_record(instance_id,task_id,node_code,operator_id,action,comment,snapshot_json,operate_time)
VALUES(@wf1,NULL,'SUBMIT',1,'SUBMIT','提交银行账号变动申请',NULL,NOW());

INSERT INTO wf_instance(instance_no,definition_id,business_type,business_id,title,applicant_id,applicant_dept_id,current_node_code,status,submit_time)
SELECT 'WF-DEMO9-EXT-001',d.id,'EXTEND_STUDY',a.id,'延长修读申请',a.student_id,1,'DEPT_REVIEW','PENDING',NOW()
FROM wf_definition d JOIN app_extend_study a ON a.apply_no='DEMO9-EXT-001'
WHERE d.flow_code='EXTEND_STUDY' AND d.status=1;
SET @wf2 = LAST_INSERT_ID();
UPDATE app_extend_study SET wf_instance_id=@wf2 WHERE apply_no='DEMO9-EXT-001';
INSERT INTO wf_task(instance_id,node_code,node_order,assignee_id,assignee_role,assignee_dept_id,status,deadline_time)
VALUES(@wf2,'DEPT_REVIEW',1,3,'DEPT_SECRETARY',1,'PENDING',DATE_ADD(NOW(), INTERVAL 48 HOUR));
INSERT INTO wf_record(instance_id,task_id,node_code,operator_id,action,comment,snapshot_json,operate_time)
VALUES(@wf2,NULL,'SUBMIT',1,'SUBMIT','提交延长修读申请',NULL,NOW());

SELECT COUNT(*) AS definitions FROM wf_definition;
SELECT COUNT(*) AS nodes FROM wf_node_definition;
SELECT COUNT(*) AS instances FROM wf_instance WHERE instance_no LIKE 'WF-DEMO9-%';
SELECT COUNT(*) AS tasks FROM wf_task WHERE instance_id IN (SELECT id FROM wf_instance WHERE instance_no LIKE 'WF-DEMO9-%');