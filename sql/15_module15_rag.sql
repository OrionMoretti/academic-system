-- =====================================================================
-- 模块 15：智能教务问答 RAG
-- 说明：本模块是毕业设计扩展模块，新增 5 张 rag_* 表，不改变原 116 表口径。
-- 执行：mysql -uroot -p jwc < sql/15_module15_rag.sql
-- 可重复执行：先 DROP 新表再建；示例文档按 source_type='SEED' 清理后重建。
-- =====================================================================

USE jwc;
SET NAMES utf8mb4;

DROP TABLE IF EXISTS rag_feedback;
DROP TABLE IF EXISTS rag_message;
DROP TABLE IF EXISTS rag_conversation;
DROP TABLE IF EXISTS rag_chunk;
DROP TABLE IF EXISTS rag_document;

-- 1. 知识文档
CREATE TABLE rag_document (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    title VARCHAR(200) NOT NULL COMMENT '文档标题',
    doc_type VARCHAR(32) NOT NULL DEFAULT 'REGULATION' COMMENT 'REGULATION/GUIDE/NOTICE/PROGRAM/FAQ/OTHER',
    source_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/CMS_GUIDE/CMS_NOTICE/SEED',
    source_id BIGINT NULL COMMENT '来源业务表主键',
    visibility VARCHAR(32) NOT NULL DEFAULT 'PUBLIC' COMMENT 'PUBLIC/STUDENT/TEACHER/ADMIN',
    dept_id BIGINT NULL COMMENT '限定院系，空为全院',
    summary VARCHAR(500) NULL COMMENT '摘要',
    content MEDIUMTEXT NOT NULL COMMENT '原始正文',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PUBLISHED/OFFLINE',
    chunk_count INT NOT NULL DEFAULT 0 COMMENT '切片数',
    version INT NOT NULL DEFAULT 0 COMMENT '版本号',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by BIGINT NULL COMMENT '创建人',
    update_by BIGINT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    active_flag TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '有效行标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_rag_document_source (source_type, source_id, active_flag),
    KEY idx_rag_document_status (status, visibility, deleted),
    KEY idx_rag_document_type (doc_type, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'RAG 知识文档';

-- 2. 文档切片（全文索引为中文 ngram）
CREATE TABLE rag_chunk (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    document_id BIGINT NOT NULL COMMENT '文档ID',
    chunk_no INT NOT NULL COMMENT '文档内序号',
    content TEXT NOT NULL COMMENT '切片正文',
    content_hash CHAR(64) NOT NULL COMMENT 'SHA-256',
    char_count INT NOT NULL DEFAULT 0 COMMENT '字符数',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by BIGINT NULL COMMENT '创建人',
    update_by BIGINT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_rag_chunk_document (document_id, chunk_no),
    KEY idx_rag_chunk_hash (content_hash),
    FULLTEXT KEY ft_rag_chunk_content (content) WITH PARSER ngram
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'RAG 文档切片';

-- 3. 会话
CREATE TABLE rag_conversation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '所属用户',
    title VARCHAR(100) NOT NULL COMMENT '会话标题',
    message_count INT NOT NULL DEFAULT 0 COMMENT '消息数',
    last_message_time DATETIME NULL COMMENT '最后消息时间',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/CLOSED',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by BIGINT NULL COMMENT '创建人',
    update_by BIGINT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_rag_conversation_user (user_id, last_message_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'RAG 会话';

-- 4. 会话消息
CREATE TABLE rag_message (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    conversation_id BIGINT NOT NULL COMMENT '会话ID',
    role VARCHAR(16) NOT NULL COMMENT 'USER/ASSISTANT',
    content TEXT NOT NULL COMMENT '内容',
    citations JSON NULL COMMENT '引用数组',
    model VARCHAR(64) NULL COMMENT '模型名',
    prompt_tokens INT NULL COMMENT '输入token',
    completion_tokens INT NULL COMMENT '输出token',
    latency_ms INT NULL COMMENT '耗时毫秒',
    status VARCHAR(32) NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS/FALLBACK/FAILED',
    error_msg VARCHAR(500) NULL COMMENT '失败原因',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by BIGINT NULL COMMENT '创建人',
    update_by BIGINT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_rag_message_conversation (conversation_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'RAG 会话消息';

-- 5. 回答反馈
CREATE TABLE rag_feedback (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    message_id BIGINT NOT NULL COMMENT '消息ID',
    user_id BIGINT NOT NULL COMMENT '评价人',
    rating VARCHAR(16) NOT NULL COMMENT 'USEFUL/NOT_USEFUL',
    comment VARCHAR(500) NULL COMMENT '意见',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by BIGINT NULL COMMENT '创建人',
    update_by BIGINT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    active_flag TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '有效行标记',
    PRIMARY KEY (id),
    UNIQUE KEY uk_rag_feedback_message_user (message_id, user_id, active_flag)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'RAG 回答反馈';

-- =====================================================================
-- 示例制度文档（切片由后端 POST /api/rag/admin/reindex-all 生成）
-- =====================================================================
DELETE FROM rag_document WHERE source_type = 'SEED';

INSERT INTO rag_document
(id, title, doc_type, source_type, source_id, visibility, dept_id, summary, content, status, chunk_count, version, create_by)
VALUES
(9101, '福州大学至诚学院选课管理办法（摘录）', 'REGULATION', 'SEED', 1, 'PUBLIC', NULL,
 '选课学分、轮次、退选、重修与先修要求',
 '学生每学期修读理论课学分原则上不低于 15 学分、不超过 30 学分，含重修课程。超过 30 学分或低于 15 学分的，须提交超/低学分修读申请，经系部初审、教务部审批后方可生效，毕业学期可按规则申请豁免。选课分轮次进行，轮次分为院选课、先到先得、抽签等模式。学生必须在规定选课窗口内完成选课，逾期不予补选。已审批开课的课程，开学两周内可以申请退选，逾期不再受理；退选须经教务审批。未缴纳学费的学生不能选课，已预选的课程自动取消。有先修后续关系的课程，必须先取得先修课程学分；理论课与配套实验课须同时选择。已取得学分的课程可以申请重修刷分，刷分成绩按最高成绩记载。',
 'PUBLISHED', 0, 1, 1),
(9102, '福州大学至诚学院成绩与绩点管理办法（摘录）', 'REGULATION', 'SEED', 2, 'PUBLIC', NULL,
 '总评构成、绩点公式、补考、缓考、旷考与重修',
 '课程总评成绩由平时成绩、半期考、实验成绩、期末考按教学大纲比例合成，各部分权重合计必须为 100%。百分制成绩绩点 = 课程成绩 ÷ 10 − 5，绩点小于 1 时按 0 计；五级制优秀 4.5、良好 3.5、中等 2.5、及格 1.5、不及格 0；两级制合格/不合格不计算绩点。GPA = Σ（课程学分绩点）÷ Σ课程学分。理论课不及格可参加次学期开学初补考，补考仅限前一学期课程；实践环节不安排补考，直接重修。补考及格及以上绩点记 1，档案成绩 =（补考成绩 − 60）÷ 2 + 60。缓考须在考前 3 天申请（突发疾病除外），每学期一般不超过 3 门，缓考与补考同场，按正常成绩记载；补考不得再申请缓考。缺考或迟到 30 分钟以上记旷考，旷考不得补考。重修不及格课程首次按学分单价 50% 收费，再次按全额收费。',
 'PUBLISHED', 0, 1, 1),
(9103, '福州大学至诚学院学籍管理规定（摘录）', 'REGULATION', 'SEED', 3, 'PUBLIC', NULL,
 '入学注册、休学复学、学习年限与退学',
 '普通本科标准学制为 4 年或 5 年，专升本标准学制 2 年，实行弹性学习年限。学生应在每学期规定时间办理注册手续，未按学校规定缴纳学费或者不符合注册条件的，不予注册。休学或保留学籍每次以 1 学年为限，累计不超过 2 年（专升本不超过 1 年），休学时间计入学习年限。应征入伍的学生，学籍保留至退役后 2 年，服役期不计入学习年限。学生因学业困难无法达到毕业要求，本科可延长 2 年、专升本可延长 1 年，特殊情况经批准可再延 1 年，最长学习年限自入学起连续计算。退学、转专业、专业分流等学籍异动须按学校流程申请审批，并在教务系统留痕。',
 'PUBLISHED', 0, 1, 1),
(9104, '福州大学至诚学院毕业审核与结业换证规定（摘录）', 'REGULATION', 'SEED', 4, 'PUBLIC', NULL,
 '毕业学分、处分与结业换证',
 '学生在规定学习年限内修满培养方案规定的全部学分，且处分已解除，准予毕业。四年制理工类毕业最低学分一般为 165 学分，经管文艺术类一般为 160 学分，五年制为 200 学分，专升本为 80 学分。未达到毕业要求的学生可以申请结业，结业后 1 年内可回校重修未通过课程，达到毕业要求后换发毕业证书。提前修满培养方案学分且 GPA 达到 3.5 以上的学生，可申请提前 1 年毕业。毕业审核以教务系统成绩、学分认定和处分记录为准，学生应在毕业审核前核对个人学分账本。',
 'PUBLISHED', 0, 1, 1),
(9105, '福州大学至诚学院辅修与微专业管理办法（摘录）', 'REGULATION', 'SEED', 5, 'PUBLIC', NULL,
 '辅修申请条件、学分与延长修读',
 '申请辅修学位或辅修专业，已修课程 GPA 应达到 3.0 以上；申请辅修应用课程，GPA 应达到 2.5 以上。辅修培养计划由开设院系制定，辅修课程学分未修完的，可以申请延长修读，延长修读期限不超过 1 年。辅修学位在主修学位证书中注明，不单独发放辅修学位证书。微专业按项目制管理，学生须在项目申请窗口内提交申请，经系部初审、教务部复审后录取；已录取学生按微专业培养计划选课。辅修、微专业申请和延长修读申请均在教务系统统一审批流中办理。',
 'PUBLISHED', 0, 1, 1),
(9106, '福州大学至诚学院学业预警与奖学金学分成绩办法（摘录）', 'REGULATION', 'SEED', 6, 'PUBLIC', NULL,
 '预警阈值、家长通知与奖学金学分成绩',
 '学期 GPA 低于 1.5 的，给予成绩警告。学年不及格学分（经补考后）大于该学年修读总学分 1/2 的，给予学业危机警告，并书面通知本人与家长。第二学年结束时，累计不及格学分大于等于两学年修读总学分 1/4 的，给予学业危机警告。学院按学期和学年自动跑批生成预警名单，系部应做好跟进帮扶并记录。奖学金学分成绩 = Σ（课程成绩 × 课程学分）÷ Σ课程学分，不含院公共选修课与重修课；等级成绩折算为优秀 95、良好 85、中等 75、合格 65。特等、一等、二等、三等奖学金比例分别为 1%、3%、7%、11%，单科最低分要求分别为 75、70、65、60 分。',
 'PUBLISHED', 0, 1, 1);

SELECT 'rag_document' AS table_name, COUNT(*) AS row_count FROM rag_document
UNION ALL SELECT 'rag_chunk', COUNT(*) FROM rag_chunk
UNION ALL SELECT 'rag_conversation', COUNT(*) FROM rag_conversation
UNION ALL SELECT 'rag_message', COUNT(*) FROM rag_message
UNION ALL SELECT 'rag_feedback', COUNT(*) FROM rag_feedback;