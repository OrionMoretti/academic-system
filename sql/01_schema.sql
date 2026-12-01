-- ============================================================
-- 福州大学至诚学院教务管理系统 建表脚本
-- 目标数据库：MySQL 8.0.36（本地 26.x 兼容验证）
-- 字符集：utf8mb4 / utf8mb4_general_ci
-- 说明：外键关系由应用层维护，本脚本不建物理外键。
-- 执行：mysql -uroot -p < sql/01_schema.sql
-- ============================================================
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
CREATE DATABASE IF NOT EXISTS `jwc` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `jwc`;
DROP TABLE IF EXISTS `sys_dept`;
CREATE TABLE `sys_dept` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父部门 ID，0 为根',
  `ancestors` VARCHAR(500) NOT NULL DEFAULT '' COMMENT '祖级路径，如 `0,1,3`，用于子树数据权限查询',
  `dept_code` VARCHAR(32) NOT NULL COMMENT '部门编码，如 `CS`、`JWC`',
  `dept_name` VARCHAR(100) NOT NULL COMMENT '部门名称',
  `dept_type` VARCHAR(32) NOT NULL COMMENT 'COLLEGE 学院 / DEPARTMENT 系部 / ADMIN 行政 / OTHER',
  `leader_name` VARCHAR(50) COMMENT '负责人',
  `phone` VARCHAR(20) COMMENT '联系电话',
  `email` VARCHAR(100) COMMENT '邮箱',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_sys_dept_dept_code_active_flag` (`dept_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='院系/部门';

DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `username` VARCHAR(50) NOT NULL COMMENT '登录名；学生用学号、教师用工号',
  `password` VARCHAR(100) NOT NULL COMMENT 'BCrypt 密文；禁止明文/MD5',
  `real_name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `user_type` VARCHAR(20) NOT NULL COMMENT 'ADMIN / TEACHER / STUDENT / OTHER',
  `dept_id` BIGINT COMMENT '所属部门',
  `phone` VARCHAR(20) COMMENT '手机号，可用于登录/找回',
  `email` VARCHAR(100) COMMENT '邮箱',
  `gender` TINYINT NOT NULL DEFAULT 0 COMMENT '0 未知 / 1 男 / 2 女',
  `avatar` VARCHAR(255) COMMENT '头像地址',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 正常 / 0 停用',
  `login_fail_count` INT NOT NULL DEFAULT 0 COMMENT '连续登录失败次数，达阈值锁定',
  `lock_until` DATETIME COMMENT '锁定截止时间，空表示未锁',
  `last_login_time` DATETIME COMMENT '最后登录时间',
  `pwd_update_time` DATETIME COMMENT '密码最后修改时间，用于强制定期改密',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_sys_user_username_active_flag` (`username`, `active_flag`),
  UNIQUE KEY `uk_sys_user_phone_active_flag` (`phone`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户';

DROP TABLE IF EXISTS `sys_role`;
CREATE TABLE `sys_role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `role_code` VARCHAR(50) NOT NULL COMMENT '角色编码，如 `SUPER_ADMIN`、`ACADEMIC_ADMIN`、`DEPT_SECRETARY`、`TEACHER`、`STUDENT`',
  `role_name` VARCHAR(50) NOT NULL COMMENT '角色名称',
  `data_scope` VARCHAR(20) NOT NULL DEFAULT 'SELF' COMMENT '数据范围：ALL / DEPT / DEPT_AND_CHILD / SELF / CUSTOM',
  `is_builtin` TINYINT NOT NULL DEFAULT 0 COMMENT '内置角色不可删除',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_sys_role_role_code_active_flag` (`role_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色';

DROP TABLE IF EXISTS `sys_user_role`;
CREATE TABLE `sys_user_role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `user_id` BIGINT NOT NULL COMMENT '用户 ID',
  `role_id` BIGINT NOT NULL COMMENT '角色 ID',
  UNIQUE KEY `uk_sys_user_role_user_id_role_id` (`user_id`, `role_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户角色';

DROP TABLE IF EXISTS `sys_role_menu`;
CREATE TABLE `sys_role_menu` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `role_id` BIGINT NOT NULL COMMENT '角色 ID',
  `menu_id` BIGINT NOT NULL COMMENT '菜单/按钮 ID',
  UNIQUE KEY `uk_sys_role_menu_role_id_menu_id` (`role_id`, `menu_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色菜单';

DROP TABLE IF EXISTS `sys_role_dept`;
CREATE TABLE `sys_role_dept` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `role_id` BIGINT NOT NULL COMMENT '角色 ID',
  `dept_id` BIGINT NOT NULL COMMENT '部门 ID，仅 data_scope=CUSTOM 时生效',
  UNIQUE KEY `uk_sys_role_dept_role_id_dept_id` (`role_id`, `dept_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色自定义部门';

DROP TABLE IF EXISTS `sys_menu`;
CREATE TABLE `sys_menu` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父菜单 ID',
  `menu_name` VARCHAR(50) NOT NULL COMMENT '菜单名称',
  `menu_type` VARCHAR(10) NOT NULL COMMENT 'DIR 目录 / MENU 页面 / BUTTON 按钮',
  `path` VARCHAR(200) COMMENT '前端路由路径',
  `component` VARCHAR(255) COMMENT '前端组件路径，如 `system/user/index`',
  `query_param` VARCHAR(255) COMMENT '路由默认参数 JSON',
  `perm` VARCHAR(100) COMMENT '权限标识，如 `system:user:add`',
  `icon` VARCHAR(100) COMMENT '图标',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `visible` TINYINT NOT NULL DEFAULT 1 COMMENT '是否在菜单显示：1 是 / 0 否',
  `keep_alive` TINYINT NOT NULL DEFAULT 0 COMMENT '是否缓存页面',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='菜单';

DROP TABLE IF EXISTS `sys_dict_type`;
CREATE TABLE `sys_dict_type` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `dict_code` VARCHAR(64) NOT NULL COMMENT '字典编码，如 `student_status`',
  `dict_name` VARCHAR(100) NOT NULL COMMENT '字典名称',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_sys_dict_type_dict_code_active_flag` (`dict_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='字典类型';

DROP TABLE IF EXISTS `sys_dict_data`;
CREATE TABLE `sys_dict_data` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `dict_type_id` BIGINT NOT NULL COMMENT '字典类型 ID',
  `dict_label` VARCHAR(100) NOT NULL COMMENT '显示标签',
  `dict_value` VARCHAR(100) NOT NULL COMMENT '存储值，与 Java 枚举 code 对齐',
  `dict_sort` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `css_class` VARCHAR(100) COMMENT '前端标签样式',
  `is_default` TINYINT NOT NULL DEFAULT 0 COMMENT '是否默认选中',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_sys_dict_data_dict_type_id_dict_value_active_flag` (`dict_type_id`, `dict_value`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='字典数据';

DROP TABLE IF EXISTS `sys_rule_config`;
CREATE TABLE `sys_rule_config` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `rule_group` VARCHAR(50) NOT NULL COMMENT '分组：STUDY / CREDIT / FEE / SELECTION / GRADE / GPA / EXAM / WARNING / MINOR / SCHOLARSHIP',
  `config_key` VARCHAR(100) NOT NULL COMMENT '参数键，如 `gpa.formula.divisor`',
  `config_name` VARCHAR(100) NOT NULL COMMENT '参数中文名',
  `config_value` TEXT NOT NULL COMMENT '参数值，统一按字符串存储，由 value_type 解析',
  `value_type` VARCHAR(20) NOT NULL COMMENT 'INT / DECIMAL / BOOLEAN / STRING / JSON',
  `unit` VARCHAR(20) COMMENT '单位：年/学分/元/天/门/分钟',
  `effective_term_id` BIGINT NOT NULL DEFAULT 0 COMMENT '生效学期；0 表示全局默认，指定学期优先',
  `effective_date` DATE COMMENT '生效日期，空表示立即',
  `version` INT NOT NULL DEFAULT 1 COMMENT '参数版本，每次修改 +1',
  `editable` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许页面修改；1 是 / 0 否（算法结构参数可锁）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '取值说明、制度依据',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_sys_rule_config_config_key_effective_term_id_active_flag` (`config_key`, `effective_term_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='规则参数';

DROP TABLE IF EXISTS `sys_rule_config_log`;
CREATE TABLE `sys_rule_config_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `config_id` BIGINT NOT NULL COMMENT '规则参数 ID',
  `config_key` VARCHAR(100) NOT NULL COMMENT '冗余参数键，便于日志检索',
  `old_value` TEXT COMMENT '修改前值',
  `new_value` TEXT COMMENT '修改后值',
  `change_reason` VARCHAR(500) COMMENT '变更原因/制度依据',
  `effective_term_id` BIGINT COMMENT '生效学期',
  `operator_id` BIGINT NOT NULL COMMENT '操作人',
  `operate_time` DATETIME NOT NULL COMMENT '操作时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='规则变更日志';

DROP TABLE IF EXISTS `sys_oper_log`;
CREATE TABLE `sys_oper_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `title` VARCHAR(100) COMMENT '操作模块/标题',
  `business_type` VARCHAR(32) COMMENT 'INSERT / UPDATE / DELETE / APPROVE / EXPORT / IMPORT / OTHER',
  `method` VARCHAR(255) COMMENT '目标方法全限定名',
  `request_method` VARCHAR(10) COMMENT 'GET / POST / PUT / DELETE',
  `oper_user_id` BIGINT COMMENT '操作人 ID',
  `oper_name` VARCHAR(50) COMMENT '操作人姓名',
  `dept_name` VARCHAR(100) COMMENT '操作人部门',
  `oper_url` VARCHAR(255) COMMENT '请求 URL',
  `oper_ip` VARCHAR(64) COMMENT '请求 IP',
  `oper_location` VARCHAR(100) COMMENT 'IP 归属地（离线库/IP 库，缺失可空）',
  `oper_param` TEXT COMMENT '请求参数，敏感字段脱敏后记录',
  `json_result` TEXT COMMENT '响应摘要，避免记录大字段',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 成功 / 0 失败',
  `error_msg` TEXT COMMENT '异常信息',
  `cost_time` BIGINT COMMENT '耗时（毫秒）',
  `oper_time` DATETIME NOT NULL COMMENT '操作时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='操作日志';

DROP TABLE IF EXISTS `sys_login_log`;
CREATE TABLE `sys_login_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `username` VARCHAR(50) NOT NULL COMMENT '登录名',
  `ip` VARCHAR(64) COMMENT '登录 IP',
  `location` VARCHAR(100) COMMENT '归属地',
  `browser` VARCHAR(100) COMMENT '浏览器',
  `os` VARCHAR(100) COMMENT '操作系统',
  `status` TINYINT NOT NULL COMMENT '1 成功 / 0 失败',
  `msg` VARCHAR(255) COMMENT '结果说明（密码错误/账号锁定/验证码错误）',
  `login_time` DATETIME NOT NULL COMMENT '登录时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='登录日志';

DROP TABLE IF EXISTS `sys_file`;
CREATE TABLE `sys_file` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `file_name` VARCHAR(255) NOT NULL COMMENT '存储文件名（UUID + 扩展名）',
  `original_name` VARCHAR(255) NOT NULL COMMENT '上传原始文件名',
  `file_path` VARCHAR(500) NOT NULL COMMENT '本地相对路径，如 `2025/11/uuid.pdf`',
  `file_url` VARCHAR(500) NOT NULL COMMENT '访问 URL（经权限校验的下载接口）',
  `file_size` BIGINT NOT NULL COMMENT '字节数',
  `content_type` VARCHAR(100) COMMENT 'MIME 类型',
  `storage_type` VARCHAR(20) NOT NULL DEFAULT 'LOCAL' COMMENT 'LOCAL（当前唯一实现）',
  `biz_type` VARCHAR(50) COMMENT '业务类型：CERTIFICATE / DELAY_EXAM / AWARD / NOTICE…',
  `biz_id` BIGINT COMMENT '业务主键',
  `uploader_id` BIGINT NOT NULL COMMENT '上传人',
  `upload_time` DATETIME NOT NULL COMMENT '上传时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='文件';

DROP TABLE IF EXISTS `cms_notice`;
CREATE TABLE `cms_notice` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `title` VARCHAR(200) NOT NULL COMMENT '标题',
  `notice_type` VARCHAR(32) NOT NULL COMMENT 'NORMAL 普通 / IMPORTANT 重要',
  `summary` VARCHAR(500) COMMENT '摘要',
  `content` LONGTEXT NOT NULL COMMENT '富文本正文，输出前 XSS 白名单过滤',
  `publisher_id` BIGINT NOT NULL COMMENT '发布人',
  `publish_time` DATETIME COMMENT '发布时间；草稿为空',
  `expire_time` DATETIME COMMENT '过期时间',
  `target_type` VARCHAR(20) NOT NULL DEFAULT 'ALL' COMMENT 'ALL / DEPT / ROLE / USER',
  `target_id` BIGINT COMMENT '目标部门/角色/用户 ID，ALL 时为空',
  `top_flag` TINYINT NOT NULL DEFAULT 0 COMMENT '是否置顶',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / CLOSED',
  `attachment_file_id` BIGINT COMMENT '附件',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='通知';

DROP TABLE IF EXISTS `cms_notice_read`;
CREATE TABLE `cms_notice_read` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `notice_id` BIGINT NOT NULL COMMENT '通知 ID',
  `user_id` BIGINT NOT NULL COMMENT '用户 ID',
  `read_time` DATETIME NOT NULL COMMENT '阅读时间',
  UNIQUE KEY `uk_cms_notice_read_notice_id_user_id` (`notice_id`, `user_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='通知已读';

DROP TABLE IF EXISTS `cms_message`;
CREATE TABLE `cms_message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `root_id` BIGINT NOT NULL DEFAULT 0 COMMENT '根留言 ID；根留言为 0',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '直接父留言 ID',
  `sender_id` BIGINT NOT NULL COMMENT '发送人',
  `receiver_id` BIGINT NOT NULL COMMENT '接收人（教师/教务人员）',
  `title` VARCHAR(200) COMMENT '标题，回复可为空',
  `content` TEXT NOT NULL COMMENT '内容',
  `message_type` VARCHAR(20) NOT NULL COMMENT 'QUESTION / REPLY',
  `attachment_file_id` BIGINT COMMENT '附件',
  `is_read` TINYINT NOT NULL DEFAULT 0 COMMENT '接收方是否已读',
  `read_time` DATETIME COMMENT '阅读时间',
  `status` VARCHAR(20) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL / CLOSED',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='留言';

DROP TABLE IF EXISTS `cms_guide`;
CREATE TABLE `cms_guide` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `title` VARCHAR(200) NOT NULL COMMENT '标题',
  `category` VARCHAR(50) COMMENT '分类：学籍/选课/成绩/证明…',
  `content` LONGTEXT NOT NULL COMMENT '正文',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 发布 / 0 下架',
  `publisher_id` BIGINT COMMENT '发布人',
  `publish_time` DATETIME COMMENT '发布时间',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='办事指南';

DROP TABLE IF EXISTS `cms_contact`;
CREATE TABLE `cms_contact` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `dept_id` BIGINT COMMENT '所属部门',
  `contact_name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `duty` VARCHAR(100) COMMENT '职责/分管事项',
  `phone` VARCHAR(20) COMMENT '办公电话',
  `office_room` VARCHAR(100) COMMENT '办公地点',
  `email` VARCHAR(100) COMMENT '邮箱',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 显示 / 0 隐藏',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教学管理人员联系方式';

DROP TABLE IF EXISTS `base_major`;
CREATE TABLE `base_major` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `major_code` VARCHAR(32) NOT NULL COMMENT '专业代码',
  `major_name` VARCHAR(100) NOT NULL COMMENT '专业名称',
  `dept_id` BIGINT NOT NULL COMMENT '所属院系',
  `discipline_type` VARCHAR(32) NOT NULL COMMENT '学科门类：ENGINEERING / ECONOMICS / ARTS / MANAGEMENT / SCIENCE / OTHER；决定 165/160 毕业学分',
  `degree_type` VARCHAR(32) COMMENT '授予学位：工学学士/管理学学士…',
  `study_form` VARCHAR(20) NOT NULL DEFAULT 'FULL_TIME' COMMENT '学习形式：FULL_TIME / PART_TIME',
  `standard_duration` DECIMAL(3,1) NOT NULL COMMENT '标准学制：4.0 / 5.0 / 2.0',
  `graduation_credits` DECIMAL(5,1) NOT NULL COMMENT '毕业最低学分',
  `annual_tuition` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '学年学费标准，用于学分单价公式',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_major_major_code_active_flag` (`major_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='专业';

DROP TABLE IF EXISTS `base_major_direction`;
CREATE TABLE `base_major_direction` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `major_id` BIGINT NOT NULL COMMENT '专业 ID',
  `direction_code` VARCHAR(32) NOT NULL COMMENT '方向代码',
  `direction_name` VARCHAR(100) NOT NULL COMMENT '方向名称',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_major_direction_major_id_direction_code_active_flag` (`major_id`, `direction_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='专业方向';

DROP TABLE IF EXISTS `base_class`;
CREATE TABLE `base_class` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `class_code` VARCHAR(32) NOT NULL COMMENT '班级代码，如 `SE2022-1`',
  `class_name` VARCHAR(100) NOT NULL COMMENT '班级名称',
  `major_id` BIGINT NOT NULL COMMENT '专业 ID',
  `direction_id` BIGINT COMMENT '专业方向 ID',
  `grade_year` INT NOT NULL COMMENT '年级（入学年份）',
  `dept_id` BIGINT NOT NULL COMMENT '所属院系',
  `counselor_teacher_id` BIGINT COMMENT '辅导员教师 ID',
  `expected_graduate_year` INT COMMENT '预计毕业年份',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_class_class_code_active_flag` (`class_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='行政班';

DROP TABLE IF EXISTS `base_grade`;
CREATE TABLE `base_grade` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `grade_year` INT NOT NULL COMMENT '年级（入学年份），如 2022',
  `grade_name` VARCHAR(50) NOT NULL COMMENT '显示名称，如 `2022级`',
  `enrollment_year` INT NOT NULL COMMENT '入学年份',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  UNIQUE KEY `uk_base_grade_grade_year` (`grade_year`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='年级';

DROP TABLE IF EXISTS `base_term`;
CREATE TABLE `base_term` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `term_code` VARCHAR(32) NOT NULL COMMENT '学期代码，如 `2025-2026-1`',
  `academic_year` VARCHAR(9) NOT NULL COMMENT '学年，如 `2025-2026`',
  `term_no` TINYINT NOT NULL COMMENT '1 第一学期 / 2 第二学期 / 3 短学期',
  `start_date` DATE NOT NULL COMMENT '开学日期',
  `end_date` DATE NOT NULL COMMENT '结束日期',
  `teaching_weeks` INT NOT NULL DEFAULT 18 COMMENT '教学周数，退选/教学安排按此计算',
  `is_current` TINYINT NOT NULL DEFAULT 0 COMMENT '是否当前学期；全库仅一个 1',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_base_term_term_code` (`term_code`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学期';

DROP TABLE IF EXISTS `base_calendar`;
CREATE TABLE `base_calendar` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `term_id` BIGINT NOT NULL COMMENT '学期 ID',
  `calendar_date` DATE NOT NULL COMMENT '日期',
  `week_no` INT NOT NULL COMMENT '教学周序号，1–20',
  `weekday` TINYINT NOT NULL COMMENT '星期 1–7',
  `day_type` VARCHAR(20) NOT NULL COMMENT 'TEACHING 教学 / HOLIDAY 假期 / EXAM 考试 / ADJUST 调休',
  `remark` VARCHAR(500) COMMENT '说明，如“国庆节”“补周三课”',
  UNIQUE KEY `uk_base_calendar_term_id_calendar_date` (`term_id`, `calendar_date`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='校历';

DROP TABLE IF EXISTS `base_course_category`;
CREATE TABLE `base_course_category` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父类别；六大类为根，院选/专项等为子类',
  `category_code` VARCHAR(32) NOT NULL COMMENT '类别代码',
  `category_name` VARCHAR(100) NOT NULL COMMENT '类别名称',
  `level` TINYINT NOT NULL DEFAULT 1 COMMENT '层级：1 一级大类 / 2 子类',
  `category_type` VARCHAR(32) NOT NULL COMMENT '一级大类类型：GENERAL_REQUIRED / DISCIPLINE_REQUIRED / MAJOR_REQUIRED / ELECTIVE / PRACTICE / THESIS',
  `is_public_elective` TINYINT NOT NULL DEFAULT 0 COMMENT '是否院公共选修（奖学金学分成绩剔除、院选学分统计）',
  `is_special` TINYINT NOT NULL DEFAULT 0 COMMENT '是否专项课',
  `is_major_extension` TINYINT NOT NULL DEFAULT 0 COMMENT '是否专业拓展选修（可替代院选）',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_course_category_category_code_active_flag` (`category_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='课程类别';

DROP TABLE IF EXISTS `base_course`;
CREATE TABLE `base_course` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `course_code` VARCHAR(32) NOT NULL COMMENT '课程号',
  `course_name` VARCHAR(100) NOT NULL COMMENT '课程名称',
  `category_id` BIGINT NOT NULL COMMENT '课程类别（叶子类别）',
  `dept_id` BIGINT NOT NULL COMMENT '开课院系',
  `course_type` VARCHAR(32) NOT NULL COMMENT 'THEORY 理论 / EXPERIMENT 实验 / PRACTICE 实践 / THESIS 毕业设计',
  `credit` DECIMAL(5,1) NOT NULL COMMENT '学分，必须为 0.5 的倍数',
  `total_hours` INT NOT NULL DEFAULT 0 COMMENT '总学时',
  `theory_hours` INT NOT NULL DEFAULT 0 COMMENT '理论学时',
  `experiment_hours` INT NOT NULL DEFAULT 0 COMMENT '实验学时',
  `practice_hours` INT NOT NULL DEFAULT 0 COMMENT '实践学时',
  `practice_weeks` DECIMAL(4,1) NOT NULL DEFAULT 0 COMMENT '集中实践周数',
  `assess_type` VARCHAR(20) NOT NULL COMMENT 'EXAM 考试 / CHECK 考查',
  `score_mode` VARCHAR(20) NOT NULL COMMENT 'HUNDRED 百分制 / FIVE_LEVEL 五级制 / TWO_LEVEL 两级制',
  `makeup_allowed` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许补考；实践环节置 0',
  `is_public_basic` TINYINT NOT NULL DEFAULT 0 COMMENT '是否公共基础课（重修收费取 282 元/学分基准）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `intro` TEXT COMMENT '课程简介',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_course_course_code_active_flag` (`course_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='课程';

DROP TABLE IF EXISTS `base_course_prerequisite`;
CREATE TABLE `base_course_prerequisite` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `course_id` BIGINT NOT NULL COMMENT '后续课程',
  `pre_course_id` BIGINT NOT NULL COMMENT '先修课程',
  `min_score` DECIMAL(5,2) NOT NULL DEFAULT 60.00 COMMENT '先修课最低成绩；默认及格',
  `allow_concurrent` TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许同学期并修',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_course_prerequisite_course_id_pre_course_id_active_flag` (`course_id`, `pre_course_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='课程先修关系';

DROP TABLE IF EXISTS `base_course_link`;
CREATE TABLE `base_course_link` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `course_id` BIGINT NOT NULL COMMENT '主课程（通常理论课）',
  `linked_course_id` BIGINT NOT NULL COMMENT '关联课程（配套实验/设计）',
  `link_type` VARCHAR(20) NOT NULL COMMENT 'THEORY_LAB 理论+实验 / CHAIN 连贯课程',
  `must_together` TINYINT NOT NULL DEFAULT 1 COMMENT '是否必须同选；1 是 / 0 建议',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_course_link_course_id_linked_course_id_link_type__63cc61` (`course_id`, `linked_course_id`, `link_type`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='课程捆绑关系';

DROP TABLE IF EXISTS `base_building`;
CREATE TABLE `base_building` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `building_code` VARCHAR(32) NOT NULL COMMENT '教学楼代码',
  `building_name` VARCHAR(100) NOT NULL COMMENT '名称',
  `campus` VARCHAR(50) COMMENT '校区',
  `address` VARCHAR(200) COMMENT '地址',
  `floors` INT COMMENT '楼层数',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_building_building_code_active_flag` (`building_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教学楼';

DROP TABLE IF EXISTS `base_classroom`;
CREATE TABLE `base_classroom` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `building_id` BIGINT NOT NULL COMMENT '教学楼 ID',
  `room_no` VARCHAR(32) NOT NULL COMMENT '房间号',
  `room_name` VARCHAR(100) COMMENT '显示名称',
  `floor_no` INT COMMENT '楼层',
  `capacity` INT NOT NULL COMMENT '上课容量',
  `exam_capacity` INT NOT NULL COMMENT '考试容量（排考座位数，可小于上课容量）',
  `room_type` VARCHAR(20) NOT NULL COMMENT 'NORMAL 普通 / MULTIMEDIA 多媒体 / LAB 实验室 / COMPUTER 机房',
  `equipment` VARCHAR(255) COMMENT '设备说明',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_classroom_building_id_room_no_active_flag` (`building_id`, `room_no`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教室';

DROP TABLE IF EXISTS `base_teacher`;
CREATE TABLE `base_teacher` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `teacher_no` VARCHAR(32) NOT NULL COMMENT '工号',
  `user_id` BIGINT NOT NULL COMMENT '关联登录账号',
  `teacher_name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `gender` TINYINT NOT NULL DEFAULT 0 COMMENT '0 未知 / 1 男 / 2 女',
  `dept_id` BIGINT NOT NULL COMMENT '所属院系',
  `title` VARCHAR(50) COMMENT '职称：教授/副教授/讲师/助教',
  `degree` VARCHAR(50) COMMENT '学位',
  `phone` VARCHAR(20) COMMENT '手机',
  `email` VARCHAR(100) COMMENT '邮箱',
  `teacher_type` VARCHAR(20) NOT NULL DEFAULT 'FULL_TIME' COMMENT 'FULL_TIME 专任 / PART_TIME 兼职 / EXTERNAL 外聘',
  `hire_date` DATE COMMENT '入职日期',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 在职 / 0 离职',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_teacher_teacher_no_active_flag` (`teacher_no`, `active_flag`),
  UNIQUE KEY `uk_base_teacher_user_id` (`user_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教师';

DROP TABLE IF EXISTS `base_teacher_course`;
CREATE TABLE `base_teacher_course` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `teacher_id` BIGINT NOT NULL COMMENT '教师 ID',
  `course_id` BIGINT NOT NULL COMMENT '课程 ID',
  `can_teach` TINYINT NOT NULL DEFAULT 1 COMMENT '是否可授',
  `priority` INT NOT NULL DEFAULT 0 COMMENT '排课推荐优先级，数值越小越优先',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_teacher_course_teacher_id_course_id_active_flag` (`teacher_id`, `course_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教师任课资格';

DROP TABLE IF EXISTS `base_time_slot`;
CREATE TABLE `base_time_slot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `slot_code` VARCHAR(32) NOT NULL COMMENT '时间片编码，如 `MON-01-02`',
  `day_of_week` TINYINT NOT NULL COMMENT '星期 1–7',
  `section_start` TINYINT NOT NULL COMMENT '开始节次',
  `section_end` TINYINT NOT NULL COMMENT '结束节次',
  `start_time` TIME NOT NULL COMMENT '开始时刻',
  `end_time` TIME NOT NULL COMMENT '结束时刻',
  `slot_type` VARCHAR(20) NOT NULL DEFAULT 'THEORY' COMMENT 'THEORY / EXPERIMENT / EVENING',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  UNIQUE KEY `uk_base_time_slot_slot_code` (`slot_code`),
  UNIQUE KEY `uk_base_time_slot_day_of_week_section_start_section_end` (`day_of_week`, `section_start`, `section_end`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='时间片';

DROP TABLE IF EXISTS `base_student`;
CREATE TABLE `base_student` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_no` VARCHAR(32) NOT NULL COMMENT '学号',
  `user_id` BIGINT NOT NULL COMMENT '关联登录账号',
  `student_name` VARCHAR(50) NOT NULL COMMENT '姓名',
  `gender` TINYINT NOT NULL DEFAULT 0 COMMENT '0 未知 / 1 男 / 2 女',
  `birth_date` DATE COMMENT '出生日期',
  `id_card_no` VARCHAR(128) COMMENT '身份证号，应用层 AES 加密存储；查询用脱敏字段/哈希另存可扩展',
  `phone` VARCHAR(20) COMMENT '手机',
  `email` VARCHAR(100) COMMENT '邮箱',
  `dept_id` BIGINT NOT NULL COMMENT '院系',
  `major_id` BIGINT NOT NULL COMMENT '专业',
  `direction_id` BIGINT COMMENT '专业方向',
  `class_id` BIGINT NOT NULL COMMENT '行政班',
  `grade_year` INT NOT NULL COMMENT '年级',
  `study_form` VARCHAR(20) NOT NULL DEFAULT 'FULL_TIME' COMMENT '学习形式',
  `enrollment_date` DATE NOT NULL COMMENT '入学日期',
  `expected_graduation_date` DATE COMMENT '预计毕业日期',
  `max_study_end_date` DATE COMMENT '最长学习年限截止日，由学制参数计算并随休学/入伍调整',
  `study_status` VARCHAR(32) NOT NULL COMMENT 'ENROLLED 在籍 / SUSPENDED 休学 / RETAINED 保留学籍 / ENLISTED 入伍 / WITHDRAWN 退学 / GRADUATED 毕业 / COMPLETED 结业',
  `political_status` VARCHAR(32) COMMENT '政治面貌',
  `nationality` VARCHAR(50) COMMENT '国籍/民族',
  `native_place` VARCHAR(100) COMMENT '籍贯',
  `address` VARCHAR(255) COMMENT '家庭住址',
  `guardian_name` VARCHAR(50) COMMENT '家长姓名',
  `guardian_phone` VARCHAR(20) COMMENT '家长电话，预警通知记录用',
  `bank_name` VARCHAR(100) COMMENT '开户行',
  `bank_account` VARCHAR(128) COMMENT '银行卡号，AES 加密',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 正常 / 0 停用（账号级）',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_student_student_no_active_flag` (`student_no`, `active_flag`),
  UNIQUE KEY `uk_base_student_user_id` (`user_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生';

DROP TABLE IF EXISTS `base_textbook`;
CREATE TABLE `base_textbook` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `isbn` VARCHAR(32) NOT NULL COMMENT 'ISBN',
  `title` VARCHAR(200) NOT NULL COMMENT '书名',
  `author` VARCHAR(200) COMMENT '作者',
  `publisher` VARCHAR(200) COMMENT '出版社',
  `edition` VARCHAR(50) COMMENT '版次',
  `price` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '定价',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_base_textbook_isbn_active_flag` (`isbn`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教材';

DROP TABLE IF EXISTS `plan_program`;
CREATE TABLE `plan_program` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `program_code` VARCHAR(32) NOT NULL COMMENT '方案代码，同一专业多年级可复用，靠 version_no 区分',
  `program_name` VARCHAR(200) NOT NULL COMMENT '方案名称',
  `major_id` BIGINT NOT NULL COMMENT '专业',
  `direction_id` BIGINT COMMENT '专业方向；空表示专业通用',
  `grade_year` INT NOT NULL COMMENT '适用年级',
  `study_form` VARCHAR(20) NOT NULL DEFAULT 'FULL_TIME' COMMENT '学习形式',
  `version_no` INT NOT NULL DEFAULT 1 COMMENT '版本号',
  `total_credits` DECIMAL(5,1) NOT NULL COMMENT '方案总学分',
  `duration_years` DECIMAL(3,1) NOT NULL COMMENT '标准修读年限',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT 草稿 / PUBLISHED 已发布 / ARCHIVED 归档',
  `effective_term_id` BIGINT COMMENT '生效学期',
  `published_by` BIGINT COMMENT '发布人',
  `published_time` DATETIME COMMENT '发布时间',
  `dept_id` BIGINT NOT NULL COMMENT '制定院系',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_plan_program_program_code_version_no_active_flag` (`program_code`, `version_no`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='培养方案';

DROP TABLE IF EXISTS `plan_program_course`;
CREATE TABLE `plan_program_course` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `program_id` BIGINT NOT NULL COMMENT '培养方案 ID',
  `course_id` BIGINT NOT NULL COMMENT '课程 ID',
  `term_no` TINYINT NOT NULL COMMENT '建议修读学期 1–10',
  `category_id` BIGINT NOT NULL COMMENT '课程类别快照（方案内可调整类别归属）',
  `credit` DECIMAL(5,1) NOT NULL COMMENT '方案学分',
  `total_hours` INT NOT NULL DEFAULT 0 COMMENT '总学时',
  `theory_hours` INT NOT NULL DEFAULT 0 COMMENT '理论学时',
  `experiment_hours` INT NOT NULL DEFAULT 0 COMMENT '实验学时',
  `practice_hours` INT NOT NULL DEFAULT 0 COMMENT '实践学时',
  `assess_type` VARCHAR(20) NOT NULL COMMENT '考核方式',
  `course_attr` VARCHAR(20) NOT NULL COMMENT 'REQUIRED 必修 / ELECTIVE 选修',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_plan_program_course_program_id_course_id_active_flag` (`program_id`, `course_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='方案课程';

DROP TABLE IF EXISTS `plan_course_prerequisite`;
CREATE TABLE `plan_course_prerequisite` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `program_course_id` BIGINT NOT NULL COMMENT '后续课程（方案课程 ID）',
  `pre_program_course_id` BIGINT NOT NULL COMMENT '先修课程（方案课程 ID）',
  `min_score` DECIMAL(5,2) NOT NULL DEFAULT 60.00 COMMENT '先修最低成绩',
  `allow_concurrent` TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许同学期并修',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_plan_course_prerequisite_program_course_id_pre_program_9b26dd` (`program_course_id`, `pre_program_course_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='方案内先修关系';

DROP TABLE IF EXISTS `plan_credit_requirement`;
CREATE TABLE `plan_credit_requirement` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `program_id` BIGINT NOT NULL COMMENT '培养方案 ID',
  `category_id` BIGINT NOT NULL COMMENT '课程类别（六大类或子类）',
  `required_credits` DECIMAL(5,1) NOT NULL DEFAULT 0 COMMENT '要求总学分',
  `elective_credits` DECIMAL(5,1) NOT NULL DEFAULT 0 COMMENT '其中选修最低学分',
  `remark` VARCHAR(500) COMMENT '备注，如“院选课要求 8 学分”',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_plan_credit_requirement_program_id_category_id_active_flag` (`program_id`, `category_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='分类学分要求';

DROP TABLE IF EXISTS `plan_credit_substitution`;
CREATE TABLE `plan_credit_substitution` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `program_id` BIGINT NOT NULL COMMENT '培养方案 ID',
  `source_category_id` BIGINT NOT NULL COMMENT '来源类别（如专业拓展选修）',
  `target_category_id` BIGINT NOT NULL COMMENT '被替代类别（如院公共选修）',
  `max_credits` DECIMAL(5,1) NOT NULL DEFAULT 0 COMMENT '最多可替代学分',
  `effective_term_id` BIGINT COMMENT '生效学期',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_plan_credit_substitution_program_id_source_category_id_391737` (`program_id`, `source_category_id`, `target_category_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学分替代规则';

DROP TABLE IF EXISTS `teach_course_plan`;
CREATE TABLE `teach_course_plan` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `plan_code` VARCHAR(32) NOT NULL COMMENT '开课计划编号',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `course_id` BIGINT NOT NULL COMMENT '课程',
  `dept_id` BIGINT NOT NULL COMMENT '开课院系',
  `program_id` BIGINT COMMENT '面向培养方案',
  `grade_year` INT COMMENT '面向年级',
  `major_id` BIGINT COMMENT '面向专业',
  `direction_id` BIGINT COMMENT '面向方向',
  `expected_class_count` INT NOT NULL DEFAULT 1 COMMENT '预计教学班数',
  `expected_students` INT NOT NULL DEFAULT 0 COMMENT '预计人数',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / SUBMITTED / APPROVED / CANCELED',
  `submit_by` BIGINT COMMENT '提交人',
  `submit_time` DATETIME COMMENT '提交时间',
  `approve_by` BIGINT COMMENT '审核人',
  `approve_time` DATETIME COMMENT '审核时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_teach_course_plan_plan_code` (`plan_code`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='开课计划';

DROP TABLE IF EXISTS `teach_class`;
CREATE TABLE `teach_class` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `plan_id` BIGINT COMMENT '开课计划 ID',
  `class_code` VARCHAR(32) NOT NULL COMMENT '教学班编号，如 `2025-2026-1-SE301-01`',
  `class_name` VARCHAR(200) NOT NULL COMMENT '教学班名称',
  `course_id` BIGINT NOT NULL COMMENT '课程',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `dept_id` BIGINT NOT NULL COMMENT '开课院系',
  `class_type` VARCHAR(20) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL 正常 / RETAKE 重修 / MINOR 辅修 / MICRO 微专业 / ENGLISH_REPLACE 英语替换',
  `credit` DECIMAL(5,1) NOT NULL COMMENT '学分快照',
  `total_hours` INT NOT NULL DEFAULT 0 COMMENT '总学时',
  `capacity` INT NOT NULL COMMENT '容量',
  `selected_count` INT NOT NULL DEFAULT 0 COMMENT '已选人数（受控冗余，选课/退选同事务维护）',
  `main_teacher_id` BIGINT COMMENT '主讲教师',
  `campus` VARCHAR(50) COMMENT '校区',
  `status` VARCHAR(20) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN 可选 / CLOSED 关闭 / CANCELED 停开',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_teach_class_class_code` (`class_code`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教学班';

DROP TABLE IF EXISTS `teach_class_teacher`;
CREATE TABLE `teach_class_teacher` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `teacher_id` BIGINT NOT NULL COMMENT '教师',
  `teacher_role` VARCHAR(20) NOT NULL DEFAULT 'MAIN' COMMENT 'MAIN 主讲 / ASSISTANT 助教 / LAB 实验',
  `teach_hours` INT NOT NULL DEFAULT 0 COMMENT '授课学时',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_teach_class_teacher_class_id_teacher_id_teacher_role_a_3ad096` (`class_id`, `teacher_id`, `teacher_role`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教学班教师';

DROP TABLE IF EXISTS `teach_class_scope`;
CREATE TABLE `teach_class_scope` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `scope_type` VARCHAR(20) NOT NULL COMMENT 'CLASS 行政班 / MAJOR 专业 / DIRECTION 方向 / GRADE 年级 / STUDENT 指定学生',
  `ref_id` BIGINT NOT NULL COMMENT '范围对象 ID',
  `is_required` TINYINT NOT NULL DEFAULT 0 COMMENT '该范围是否必修（用于“必修优先”判断）',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='授课范围';

DROP TABLE IF EXISTS `teach_schedule`;
CREATE TABLE `teach_schedule` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `term_id` BIGINT NOT NULL COMMENT '学期（冗余，便于冲突查询）',
  `classroom_id` BIGINT NOT NULL COMMENT '教室',
  `time_slot_id` BIGINT NOT NULL COMMENT '时间片',
  `week_start` TINYINT NOT NULL DEFAULT 1 COMMENT '起始周',
  `week_end` TINYINT NOT NULL DEFAULT 18 COMMENT '结束周',
  `week_pattern` VARCHAR(50) NOT NULL DEFAULT 'ALL' COMMENT 'ALL 全周 / ODD 单周 / EVEN 双周 / `1-8,10-16` 自定义',
  `schedule_type` VARCHAR(20) NOT NULL DEFAULT 'THEORY' COMMENT 'THEORY / LAB / EXAM',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 有效 / 0 已调停',
  `publish_status` VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT 草稿 / PUBLISHED 已发布（学生可见）',
  `publish_time` DATETIME NULL COMMENT '发布时间',
  `adjust_apply_id` BIGINT COMMENT '产生/修改该安排的调课申请',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`),
  KEY `idx_schedule_class` (`class_id`),
  KEY `idx_schedule_room` (`term_id`, `classroom_id`, `time_slot_id`),
  KEY `idx_schedule_slot` (`term_id`, `time_slot_id`),
  KEY `idx_schedule_publish` (`term_id`, `publish_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='排课结果';

DROP TABLE IF EXISTS `teach_adjust_apply`;
CREATE TABLE `teach_adjust_apply` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `schedule_id` BIGINT COMMENT '原排课记录；新排课时为空',
  `adjust_type` VARCHAR(20) NOT NULL COMMENT 'CHANGE_TIME 调时间 / CHANGE_ROOM 调教室 / CHANGE_TEACHER 换教师 / SUSPEND 停课',
  `reason` VARCHAR(500) NOT NULL COMMENT '原因',
  `old_snapshot` JSON COMMENT '调整前排课快照，审计用',
  `new_classroom_id` BIGINT COMMENT '新教室',
  `new_time_slot_id` BIGINT COMMENT '新时间片',
  `new_week_start` TINYINT COMMENT '新起始周',
  `new_week_end` TINYINT COMMENT '新结束周',
  `new_week_pattern` VARCHAR(50) COMMENT '新周次模式',
  `new_teacher_id` BIGINT COMMENT '新教师',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_teach_adjust_apply_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='调课/停课申请';

DROP TABLE IF EXISTS `teach_classroom_borrow`;
CREATE TABLE `teach_classroom_borrow` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人',
  `dept_id` BIGINT NOT NULL COMMENT '申请人部门',
  `purpose` VARCHAR(500) NOT NULL COMMENT '借用用途',
  `expected_people` INT COMMENT '预计人数',
  `contact_phone` VARCHAR(20) COMMENT '联系电话',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN / FINISHED',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_teach_classroom_borrow_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教室借用申请';

DROP TABLE IF EXISTS `teach_classroom_borrow_item`;
CREATE TABLE `teach_classroom_borrow_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `borrow_id` BIGINT NOT NULL COMMENT '借用申请 ID',
  `classroom_id` BIGINT NOT NULL COMMENT '教室',
  `borrow_date` DATE NOT NULL COMMENT '借用日期',
  `start_section` TINYINT NOT NULL COMMENT '开始节次',
  `end_section` TINYINT NOT NULL COMMENT '结束节次',
  `start_time` TIME COMMENT '开始时刻',
  `end_time` TIME COMMENT '结束时刻',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_teach_classroom_borrow_item_borrow_id_classroom_id_bor_73c335` (`borrow_id`, `classroom_id`, `borrow_date`, `start_section`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='借用时间段';

DROP TABLE IF EXISTS `teach_textbook`;
CREATE TABLE `teach_textbook` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `textbook_id` BIGINT NOT NULL COMMENT '教材',
  `order_required` TINYINT NOT NULL DEFAULT 0 COMMENT '是否要求订购；1 是 / 0 自愿',
  `discount_price` DECIMAL(10,2) COMMENT '折扣价；空按定价',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_teach_textbook_class_id_textbook_id_active_flag` (`class_id`, `textbook_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教学班教材指定';

DROP TABLE IF EXISTS `enroll_round`;
CREATE TABLE `enroll_round` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `round_code` VARCHAR(32) NOT NULL COMMENT '轮次编码，如 `R1-REQUIRED`',
  `round_name` VARCHAR(100) NOT NULL COMMENT '轮次名称',
  `round_type` VARCHAR(20) NOT NULL COMMENT 'REQUIRED 必修 / ELECTIVE 院选 / RETAKE 重修 / MINOR 辅修',
  `mode` VARCHAR(20) NOT NULL COMMENT 'FIRST_COME 先到先得 / LOTTERY 抽签',
  `scope_desc` VARCHAR(500) COMMENT '适用范围说明（展示用）',
  `start_time` DATETIME NOT NULL COMMENT '开始时间',
  `end_time` DATETIME NOT NULL COMMENT '结束时间',
  `lottery_time` DATETIME COMMENT '抽签执行时间，LOTTERY 必填',
  `withdraw_start_time` DATETIME COMMENT '退选开始时间',
  `withdraw_end_time` DATETIME COMMENT '退选结束时间',
  `max_credits` DECIMAL(5,1) COMMENT '本轮最多选入学分；空取全局参数',
  `min_credits` DECIMAL(5,1) COMMENT '本轮最低学分；空取全局参数',
  `allow_withdraw` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许退选',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / RUNNING / LOTTERY / CLOSED',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '轮次顺序',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_enroll_round_term_id_round_code` (`term_id`, `round_code`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='选课轮次';

DROP TABLE IF EXISTS `enroll_round_scope`;
CREATE TABLE `enroll_round_scope` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `round_id` BIGINT NOT NULL COMMENT '轮次',
  `scope_type` VARCHAR(20) NOT NULL COMMENT 'GRADE / MAJOR / DIRECTION / CLASS / STUDENT',
  `ref_id` BIGINT NOT NULL COMMENT '范围对象 ID',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_enroll_round_scope_round_id_scope_type_ref_id_active_flag` (`round_id`, `scope_type`, `ref_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='轮次适用范围';

DROP TABLE IF EXISTS `enroll_round_class`;
CREATE TABLE `enroll_round_class` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `round_id` BIGINT NOT NULL COMMENT '轮次',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `capacity_limit` INT COMMENT '本轮容量上限；空取教学班容量',
  `reserved_seats` INT NOT NULL DEFAULT 0 COMMENT '预留座位（重修/特殊通道）',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_enroll_round_class_round_id_class_id` (`round_id`, `class_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='轮次开放教学班';

DROP TABLE IF EXISTS `enroll_selection`;
CREATE TABLE `enroll_selection` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `term_id` BIGINT NOT NULL COMMENT '学期（快照）',
  `round_id` BIGINT COMMENT '选课轮次',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `course_id` BIGINT NOT NULL COMMENT '课程（快照）',
  `apply_type` VARCHAR(20) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL / RETAKE / SCORE_RETAKE / SUPPLEMENT / ENGLISH_REPLACE / MINOR',
  `status` VARCHAR(20) NOT NULL DEFAULT 'SELECTED' COMMENT 'SUBMITTED 抽签志愿 / SELECTED 已选中 / WAITLIST 候补 / WITHDRAWN 退选 / INVALID 未中签或失效',
  `credits` DECIMAL(5,1) NOT NULL COMMENT '学分快照',
  `priority_no` INT NOT NULL DEFAULT 0 COMMENT '优先级序号，越小越优先（重修/必修）',
  `choice_no` TINYINT COMMENT '抽签志愿顺序，1 为第一志愿；先到先得轮次为空',
  `wait_no` INT COMMENT '候补序号，仅 WAITLIST 有值；退选释放名额时按序号补位',
  `selected_time` DATETIME COMMENT '选中时间',
  `withdrawn_time` DATETIME COMMENT '退选时间',
  `lottery_no` DECIMAL(20,10) COMMENT '抽签随机号，落库可审计',
  `fee_status` VARCHAR(20) NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID / PAID / EXEMPT',
  `source_apply_id` BIGINT COMMENT '来源申请（重修/退选/学分超限等）',
  `credit_override_id` BIGINT COMMENT '超/低学分审批单 ID（app_credit_override），普通选课为空',
  `recognition_id` BIGINT COMMENT '学分认定单 ID（stu_credit_recognition），替代修读时使用',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0 AND status IN ('SUBMITTED','SELECTED','WAITLIST'), 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  `selected_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0 AND status = 'SELECTED', 1, NULL)) STORED COMMENT '选课生成列：仅已选中状态占唯一键',
  UNIQUE KEY `uk_enroll_selection_student_id_class_id_active_flag` (`student_id`, `class_id`, `active_flag`),
  UNIQUE KEY `uk_enroll_selection_student_id_course_id_term_id_selected_flag` (`student_id`, `course_id`, `term_id`, `selected_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='选课记录';

DROP TABLE IF EXISTS `enroll_lottery_result`;
CREATE TABLE `enroll_lottery_result` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `round_id` BIGINT NOT NULL COMMENT '轮次',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `selection_id` BIGINT COMMENT '对应选课记录',
  `choice_no` TINYINT COMMENT '志愿顺序快照（1 为第一志愿）',
  `random_no` DECIMAL(20,10) NOT NULL COMMENT '随机号，SecureRandom 生成，落库审计',
  `priority_score` DECIMAL(10,4) NOT NULL DEFAULT 0 COMMENT '优先级得分：重修/必修/年级等加权',
  `result` VARCHAR(20) NOT NULL COMMENT 'WIN / LOSE / WAIT',
  `draw_batch_no` VARCHAR(32) NOT NULL COMMENT '开奖批次号',
  `draw_time` DATETIME NOT NULL COMMENT '开奖时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_enroll_lottery_result_round_id_class_id_student_id` (`round_id`, `class_id`, `student_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='抽签结果';

DROP TABLE IF EXISTS `enroll_retake_apply`;
CREATE TABLE `enroll_retake_apply` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `course_id` BIGINT NOT NULL COMMENT '课程',
  `term_id` BIGINT NOT NULL COMMENT '申请学期',
  `retake_type` VARCHAR(20) NOT NULL COMMENT 'RETAKE 重修 / SCORE_RETAKE 刷分 / SUPPLEMENT 补修 / ENGLISH_REPLACE 英语替换',
  `original_grade_id` BIGINT COMMENT '原成绩记录（重修/刷分必填）',
  `attempt_no` INT NOT NULL DEFAULT 1 COMMENT '本次申请对应的修读序号：初修=1，首次重修=2，再次=3；收费按“首次 50%、再次全额”判定',
  `reason` VARCHAR(500) COMMENT '原因/说明',
  `fee_amount` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '应缴金额',
  `fee_status` VARCHAR(20) NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID / PAID / EXEMPT',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / CANCELED',
  `linked_selection_id` BIGINT COMMENT '审核通过后生成的选课记录',
  `audit_by` BIGINT COMMENT '审核人',
  `audit_time` DATETIME COMMENT '审核时间',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_enroll_retake_apply_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='重修/刷分/补修/英语替换申请';

DROP TABLE IF EXISTS `enroll_withdraw_apply`;
CREATE TABLE `enroll_withdraw_apply` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `selection_id` BIGINT NOT NULL COMMENT '选课记录',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `reason` VARCHAR(500) NOT NULL COMMENT '退选原因',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_enroll_withdraw_apply_apply_no` (`apply_no`),
  UNIQUE KEY `uk_enroll_withdraw_apply_selection_id_active_flag` (`selection_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='退选申请';

DROP TABLE IF EXISTS `fee_bill`;
CREATE TABLE `fee_bill` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `bill_no` VARCHAR(32) NOT NULL COMMENT '账单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `bill_type` VARCHAR(20) NOT NULL COMMENT 'TUITION 学费 / RETAKE 重修费 / TEXTBOOK 教材费 / OTHER',
  `total_amount` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '应缴总额',
  `paid_amount` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '已缴金额',
  `discount_amount` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '减免金额',
  `status` VARCHAR(20) NOT NULL DEFAULT 'UNPAID' COMMENT 'UNPAID / PARTIAL / PAID / REFUNDED',
  `due_date` DATE COMMENT '缴费截止日',
  `paid_time` DATETIME COMMENT '缴清时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_fee_bill_bill_no` (`bill_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='账单';

DROP TABLE IF EXISTS `fee_bill_item`;
CREATE TABLE `fee_bill_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `bill_id` BIGINT NOT NULL COMMENT '账单',
  `fee_type` VARCHAR(20) NOT NULL COMMENT 'TUITION / RETAKE / TEXTBOOK / OTHER',
  `course_id` BIGINT COMMENT '课程',
  `class_id` BIGINT COMMENT '教学班',
  `credits` DECIMAL(5,1) COMMENT '计费学分',
  `unit_price` DECIMAL(10,2) NOT NULL COMMENT '学分单价',
  `multiplier` DECIMAL(5,2) NOT NULL DEFAULT 1.00 COMMENT '收费倍数：首次重修 0.50，再次 1.00',
  `amount` DECIMAL(10,2) NOT NULL COMMENT '明细金额 = 学分 × 单价 × 倍数',
  `retake_attempt_no` INT COMMENT '第几次重修',
  `remark` VARCHAR(500) COMMENT '计价说明，如“公共基础课按 282 元/学分”',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='账单明细';

DROP TABLE IF EXISTS `fee_payment_record`;
CREATE TABLE `fee_payment_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `bill_id` BIGINT NOT NULL COMMENT '账单',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `amount` DECIMAL(12,2) NOT NULL COMMENT '缴费金额',
  `payment_method` VARCHAR(20) NOT NULL COMMENT 'CASH / BANK / ONLINE / OTHER',
  `transaction_no` VARCHAR(64) COMMENT '流水号',
  `paid_time` DATETIME NOT NULL COMMENT '缴费时间',
  `operator_id` BIGINT COMMENT '登记人（学生自助为空）',
  `status` VARCHAR(20) NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS / FAILED / REFUNDED',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='缴费记录';

DROP TABLE IF EXISTS `enroll_textbook_order`;
CREATE TABLE `enroll_textbook_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `order_no` VARCHAR(32) NOT NULL COMMENT '订购单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `total_amount` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '总金额',
  `status` VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED' COMMENT 'SUBMITTED / CONFIRMED / PICKED / CANCELED',
  `order_time` DATETIME NOT NULL COMMENT '下单时间',
  `pickup_time` DATETIME COMMENT '领取时间',
  `operator_id` BIGINT COMMENT '经办人',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_enroll_textbook_order_order_no` (`order_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教材订购单';

DROP TABLE IF EXISTS `enroll_textbook_order_item`;
CREATE TABLE `enroll_textbook_order_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `order_id` BIGINT NOT NULL COMMENT '订购单',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `textbook_id` BIGINT NOT NULL COMMENT '教材',
  `quantity` INT NOT NULL DEFAULT 1 COMMENT '数量',
  `unit_price` DECIMAL(10,2) NOT NULL COMMENT '单价',
  `amount` DECIMAL(10,2) NOT NULL COMMENT '金额',
  `status` VARCHAR(20) NOT NULL DEFAULT 'ORDERED' COMMENT 'ORDERED / PICKED / CANCELED',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_enroll_textbook_order_item_order_id_textbook_id_active_flag` (`order_id`, `textbook_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='教材订购明细';

DROP TABLE IF EXISTS `grade_assess_config`;
CREATE TABLE `grade_assess_config` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `component_type` VARCHAR(20) NOT NULL COMMENT 'USUAL 平时 / MIDTERM 半期 / EXPERIMENT 实验 / FINAL 期末',
  `component_name` VARCHAR(50) NOT NULL COMMENT '显示名称，如“平时成绩”',
  `weight` DECIMAL(5,2) NOT NULL COMMENT '占总评比例，同一教学班四项合计必须 = 100.00',
  `full_score` DECIMAL(6,2) NOT NULL DEFAULT 100.00 COMMENT '分项满分',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_grade_assess_config_class_id_component_type_active_flag` (`class_id`, `component_type`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='考核方案';

DROP TABLE IF EXISTS `grade_component_score`;
CREATE TABLE `grade_component_score` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `component_type` VARCHAR(20) NOT NULL COMMENT 'USUAL / MIDTERM / EXPERIMENT / FINAL',
  `score` DECIMAL(6,2) COMMENT '分项成绩；空表示未录',
  `recorded_by` BIGINT COMMENT '录入教师',
  `recorded_time` DATETIME COMMENT '录入时间',
  `remark` VARCHAR(500) COMMENT '备注，如缓考/旷考标记',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_grade_component_score_class_id_student_id_component_ty_fbc328` (`class_id`, `student_id`, `component_type`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='分项成绩';

DROP TABLE IF EXISTS `grade_record`;
CREATE TABLE `grade_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `course_id` BIGINT NOT NULL COMMENT '课程（快照）',
  `term_id` BIGINT NOT NULL COMMENT '学期（快照）',
  `usual_score` DECIMAL(6,2) COMMENT '平时成绩',
  `midterm_score` DECIMAL(6,2) COMMENT '半期成绩',
  `experiment_score` DECIMAL(6,2) COMMENT '实验成绩',
  `final_score` DECIMAL(6,2) COMMENT '期末成绩',
  `total_score` DECIMAL(6,2) COMMENT '总评，按大纲权重合成',
  `grade_point` DECIMAL(4,2) NOT NULL DEFAULT 0.00 COMMENT '课程绩点，按成绩记录方式计算',
  `credit` DECIMAL(5,1) NOT NULL COMMENT '学分快照',
  `score_mode` VARCHAR(20) NOT NULL COMMENT 'HUNDRED / FIVE_LEVEL / TWO_LEVEL（快照）',
  `level_result` VARCHAR(20) COMMENT '五级制/两级制等级：EXCELLENT/GOOD/MEDIUM/PASS/FAIL 或 QUALIFIED/UNQUALIFIED',
  `is_pass` TINYINT NOT NULL DEFAULT 0 COMMENT '是否取得学分：1 是 / 0 否',
  `exam_status` VARCHAR(20) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL 正常 / ABSENT 旷考 / DELAYED 缓考 / CHEAT 作弊',
  `midterm_absent` TINYINT NOT NULL DEFAULT 0 COMMENT '期中/阶段考是否旷考：1 是 / 0 否；置 1 后不得参加期末，按补考处理（见 04 规则 6）',
  `record_type` VARCHAR(20) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL / MAKEUP 补考 / DELAYED 缓考 / RETAKE 重修 / SCORE_RETAKE 刷分',
  `attempt_no` INT NOT NULL DEFAULT 1 COMMENT '第几次修读：初修=1，首次重修=2，再次=3；用于重修收费与档案取最高',
  `archive_score` DECIMAL(6,2) COMMENT '档案记载成绩；空表示等于 total_score；补考按折算公式写入',
  `archive_remark` VARCHAR(200) COMMENT '档案备注，如“补考及格，绩点记 1”',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / SUBMITTED / DEPT_AUDITED / ACADEMIC_AUDITED / PUBLISHED / REJECTED',
  `submit_batch_id` BIGINT COMMENT '提交批次',
  `teacher_id` BIGINT COMMENT '录入教师',
  `submitted_time` DATETIME COMMENT '提交时间',
  `audit_time` DATETIME COMMENT '最终审核时间',
  `is_effective` TINYINT NOT NULL DEFAULT 0 COMMENT '是否当前有效成绩（GPA/学分统计取有效记录；补考/重修通过后置换）',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号，防并发覆盖',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_grade_record_student_id_class_id_record_type_attempt_n_27e78e` (`student_id`, `class_id`, `record_type`, `attempt_no`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='成绩主表';

DROP TABLE IF EXISTS `grade_record_log`;
CREATE TABLE `grade_record_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `grade_id` BIGINT NOT NULL COMMENT '成绩记录',
  `action` VARCHAR(20) NOT NULL COMMENT 'CREATE / UPDATE / SUBMIT / DEPT_AUDIT / ACADEMIC_AUDIT / REJECT / PUBLISH / CHANGE',
  `before_json` JSON COMMENT '操作前快照',
  `after_json` JSON COMMENT '操作后快照',
  `operator_id` BIGINT NOT NULL COMMENT '操作人',
  `operate_time` DATETIME NOT NULL COMMENT '操作时间',
  `remark` VARCHAR(500) COMMENT '备注/审核意见',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='成绩操作日志';

DROP TABLE IF EXISTS `grade_submit_batch`;
CREATE TABLE `grade_submit_batch` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `batch_no` VARCHAR(32) NOT NULL COMMENT '批次号',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `teacher_id` BIGINT NOT NULL COMMENT '提交教师',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `student_count` INT NOT NULL DEFAULT 0 COMMENT '提交人数',
  `status` VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED' COMMENT 'SUBMITTED / DEPT_APPROVED / ACADEMIC_APPROVED / REJECTED',
  `submit_time` DATETIME NOT NULL COMMENT '提交时间',
  `dept_audit_by` BIGINT COMMENT '系部审核人',
  `dept_audit_time` DATETIME COMMENT '系部审核时间',
  `dept_comment` VARCHAR(500) COMMENT '系部意见',
  `academic_audit_by` BIGINT COMMENT '教务审核人',
  `academic_audit_time` DATETIME COMMENT '教务审核时间',
  `academic_comment` VARCHAR(500) COMMENT '教务意见',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  UNIQUE KEY `uk_grade_submit_batch_batch_no` (`batch_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='成绩提交批次';

DROP TABLE IF EXISTS `grade_change_apply`;
CREATE TABLE `grade_change_apply` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `grade_id` BIGINT NOT NULL COMMENT '成绩记录',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `old_total_score` DECIMAL(6,2) COMMENT '修改前总评',
  `new_total_score` DECIMAL(6,2) COMMENT '修改后总评',
  `new_level_result` VARCHAR(20) COMMENT '修改后等级成绩（五级/两级制）',
  `old_grade_point` DECIMAL(4,2) COMMENT '修改前绩点',
  `new_grade_point` DECIMAL(4,2) COMMENT '修改后绩点',
  `reason` VARCHAR(500) NOT NULL COMMENT '修改原因',
  `attachment_file_id` BIGINT COMMENT '佐证附件',
  `dept_audit_by` BIGINT COMMENT '系部初审人',
  `dept_audit_time` DATETIME COMMENT '系部初审时间',
  `dept_audit_comment` VARCHAR(500) COMMENT '系部初审意见',
  `academic_audit_by` BIGINT COMMENT '教务复审人',
  `academic_audit_time` DATETIME COMMENT '教务复审时间',
  `academic_audit_comment` VARCHAR(500) COMMENT '教务复审意见',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / DEPT_APPROVED / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_grade_change_apply_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='成绩修改申请';

DROP TABLE IF EXISTS `eval_task`;
CREATE TABLE `eval_task` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `task_type` VARCHAR(32) NOT NULL COMMENT 'MIDTERM 课程期中评议 / TEACHING_AWARD 课堂教学优秀奖学生评议',
  `title` VARCHAR(200) NOT NULL COMMENT '任务标题',
  `start_time` DATETIME NOT NULL COMMENT '开始时间',
  `end_time` DATETIME NOT NULL COMMENT '结束时间',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / RUNNING / CLOSED',
  `anonymous` TINYINT NOT NULL DEFAULT 1 COMMENT '是否匿名；1 是 / 0 否',
  `description` VARCHAR(500) COMMENT '说明',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评教任务';

DROP TABLE IF EXISTS `eval_task_class`;
CREATE TABLE `eval_task_class` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `task_id` BIGINT NOT NULL COMMENT '评教任务',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `teacher_id` BIGINT NOT NULL COMMENT '被评教师',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / FINISHED / CLOSED',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_eval_task_class_task_id_class_id` (`task_id`, `class_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评教任务-教学班';

DROP TABLE IF EXISTS `eval_question`;
CREATE TABLE `eval_question` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `task_id` BIGINT NOT NULL COMMENT '评教任务',
  `question_no` INT NOT NULL COMMENT '题号',
  `question_text` VARCHAR(500) NOT NULL COMMENT '题干',
  `question_type` VARCHAR(20) NOT NULL COMMENT 'SCORE 评分 / SINGLE 单选 / TEXT 主观',
  `max_score` DECIMAL(5,2) NOT NULL DEFAULT 5.00 COMMENT '满分（评分题）',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `required` TINYINT NOT NULL DEFAULT 1 COMMENT '是否必答',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_eval_question_task_id_question_no` (`task_id`, `question_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评教题目';

DROP TABLE IF EXISTS `eval_record`;
CREATE TABLE `eval_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `task_id` BIGINT NOT NULL COMMENT '评教任务',
  `task_class_id` BIGINT NOT NULL COMMENT '任务-教学班',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `teacher_id` BIGINT NOT NULL COMMENT '被评教师',
  `total_score` DECIMAL(6,2) COMMENT '评分合计',
  `comment` VARCHAR(1000) COMMENT '主观意见',
  `anonymous` TINYINT NOT NULL DEFAULT 1 COMMENT '是否匿名',
  `submit_time` DATETIME COMMENT '提交时间',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / SUBMITTED',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_eval_record_task_class_id_student_id` (`task_class_id`, `student_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评教记录';

DROP TABLE IF EXISTS `eval_answer`;
CREATE TABLE `eval_answer` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `record_id` BIGINT NOT NULL COMMENT '评教记录',
  `question_id` BIGINT NOT NULL COMMENT '题目',
  `score` DECIMAL(5,2) COMMENT '评分',
  `answer_text` VARCHAR(1000) COMMENT '主观/选项答案',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_eval_answer_record_id_question_id` (`record_id`, `question_id`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评教答案';

DROP TABLE IF EXISTS `exam_arrangement`;
CREATE TABLE `exam_arrangement` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `exam_no` VARCHAR(32) NOT NULL COMMENT '考试编号',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `class_id` BIGINT COMMENT '教学班；统考可为空',
  `course_id` BIGINT COMMENT '课程；统考可为空',
  `exam_type` VARCHAR(20) NOT NULL COMMENT 'FINAL 期末 / MAKEUP 补考 / DELAYED 缓考 / UNIFIED 统考',
  `exam_name` VARCHAR(200) NOT NULL COMMENT '考试名称',
  `exam_date` DATE NOT NULL COMMENT '考试日期',
  `start_time` TIME NOT NULL COMMENT '开始时刻',
  `end_time` TIME NOT NULL COMMENT '结束时刻',
  `duration_minutes` INT NOT NULL COMMENT '考试时长',
  `seat_count` INT NOT NULL DEFAULT 0 COMMENT '总座位数',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / FINISHED / CANCELED',
  `publish_time` DATETIME COMMENT '发布时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_exam_arrangement_exam_no` (`exam_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='考试安排';

DROP TABLE IF EXISTS `exam_room`;
CREATE TABLE `exam_room` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `exam_id` BIGINT NOT NULL COMMENT '考试安排',
  `classroom_id` BIGINT NOT NULL COMMENT '教室',
  `seat_count` INT NOT NULL COMMENT '本考场座位数',
  `room_order` INT NOT NULL DEFAULT 0 COMMENT '考场顺序',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_exam_room_exam_id_classroom_id_active_flag` (`exam_id`, `classroom_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='考场';

DROP TABLE IF EXISTS `exam_invigilator`;
CREATE TABLE `exam_invigilator` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `exam_id` BIGINT NOT NULL COMMENT '考试安排',
  `room_id` BIGINT NOT NULL COMMENT '考场',
  `teacher_id` BIGINT NOT NULL COMMENT '监考教师',
  `role` VARCHAR(20) NOT NULL DEFAULT 'INVIGILATOR' COMMENT 'CHIEF 主监考 / INVIGILATOR 监考',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_exam_invigilator_exam_id_room_id_teacher_id_active_flag` (`exam_id`, `room_id`, `teacher_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='监考安排';

DROP TABLE IF EXISTS `exam_student`;
CREATE TABLE `exam_student` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `exam_id` BIGINT NOT NULL COMMENT '考试安排',
  `room_id` BIGINT COMMENT '考场',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `seat_no` VARCHAR(20) COMMENT '座位号',
  `admission_no` VARCHAR(32) COMMENT '准考证号',
  `exam_status` VARCHAR(20) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL / ABSENT / DELAYED / CHEAT',
  `score` DECIMAL(6,2) COMMENT '考试卷面成绩（统考/补考用）',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_exam_student_exam_id_student_id_active_flag` (`exam_id`, `student_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='考试学生';

DROP TABLE IF EXISTS `exam_special_apply`;
CREATE TABLE `exam_special_apply` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `class_id` BIGINT NOT NULL COMMENT '原教学班',
  `term_id` BIGINT NOT NULL COMMENT '原课程学期',
  `apply_type` VARCHAR(20) NOT NULL COMMENT 'MAKEUP 补考报名 / DELAY 缓考申请',
  `reason` VARCHAR(500) COMMENT '原因；缓考必填',
  `attachment_file_id` BIGINT COMMENT '证明材料',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `exam_id` BIGINT COMMENT '安排后的考试',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `audit_time` DATETIME COMMENT '审核时间',
  `audit_by` BIGINT NULL COMMENT '审核人',
  `audit_comment` VARCHAR(500) NULL COMMENT '审核意见',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_exam_special_apply_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='补考/缓考申请';

DROP TABLE IF EXISTS `exam_unified_score`;
CREATE TABLE `exam_unified_score` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `exam_type` VARCHAR(32) NOT NULL COMMENT 'COMPUTER_LEVEL 计算机等级 / ENGLISH_LEVEL 英语等级 / OTHER',
  `exam_name` VARCHAR(100) NOT NULL COMMENT '考试名称',
  `exam_date` DATE COMMENT '考试日期',
  `score` DECIMAL(6,2) COMMENT '分数',
  `level_result` VARCHAR(20) COMMENT '等级结果',
  `certificate_no` VARCHAR(64) COMMENT '证书编号',
  `source` VARCHAR(50) COMMENT '数据来源：IMPORT / MANUAL',
  `status` VARCHAR(20) NOT NULL DEFAULT 'VALID' COMMENT 'VALID / INVALID',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='统考成绩';

DROP TABLE IF EXISTS `comp_competition`;
CREATE TABLE `comp_competition` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `competition_code` VARCHAR(32) NOT NULL COMMENT '竞赛代码',
  `competition_name` VARCHAR(200) NOT NULL COMMENT '竞赛名称',
  `competition_type` VARCHAR(32) NOT NULL COMMENT 'COLLEGE 学院竞赛 / MATH_MODEL 数学建模 / DISCIPLINE 学科竞赛 / OTHER',
  `level` VARCHAR(20) NOT NULL COMMENT 'SCHOOL 校级 / PROVINCIAL 省级 / NATIONAL 国家级',
  `organizer` VARCHAR(200) COMMENT '主办方',
  `sign_start_time` DATETIME COMMENT '报名开始',
  `sign_end_time` DATETIME COMMENT '报名结束',
  `competition_date` DATE COMMENT '比赛日期',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / SIGNING / CLOSED / FINISHED',
  `description` TEXT COMMENT '竞赛说明',
  `attachment_file_id` BIGINT COMMENT '通知附件',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_comp_competition_competition_code` (`competition_code`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='竞赛';

DROP TABLE IF EXISTS `comp_registration`;
CREATE TABLE `comp_registration` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `competition_id` BIGINT NOT NULL COMMENT '竞赛',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `team_name` VARCHAR(100) COMMENT '团队名称；个人赛为空',
  `team_role` VARCHAR(20) COMMENT 'LEADER 队长 / MEMBER 队员 / INDIVIDUAL 个人',
  `advisor_teacher_id` BIGINT COMMENT '指导教师',
  `contact_phone` VARCHAR(20) COMMENT '联系电话',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / CANCELED',
  `apply_time` DATETIME NOT NULL COMMENT '报名时间',
  `audit_by` BIGINT COMMENT '审核人',
  `audit_time` DATETIME COMMENT '审核时间',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_comp_registration_competition_id_student_id_active_flag` (`competition_id`, `student_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='竞赛报名';

DROP TABLE IF EXISTS `comp_award`;
CREATE TABLE `comp_award` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `competition_id` BIGINT NOT NULL COMMENT '竞赛',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `registration_id` BIGINT COMMENT '报名记录',
  `award_level` VARCHAR(20) NOT NULL COMMENT 'FIRST 一等奖 / SECOND 二等奖 / THIRD 三等奖 / EXCELLENT 优秀奖',
  `award_name` VARCHAR(200) COMMENT '奖项名称',
  `award_date` DATE COMMENT '获奖日期',
  `certificate_no` VARCHAR(64) COMMENT '证书编号',
  `certificate_file_id` BIGINT COMMENT '证书扫描件',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
  `audit_by` BIGINT COMMENT '审核人',
  `audit_time` DATETIME COMMENT '审核时间',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='获奖登记';

DROP TABLE IF EXISTS `comp_credit_rule`;
CREATE TABLE `comp_credit_rule` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `competition_type` VARCHAR(32) NOT NULL COMMENT '竞赛类型',
  `competition_level` VARCHAR(20) NOT NULL COMMENT '竞赛级别',
  `award_level` VARCHAR(20) NOT NULL COMMENT '奖项级别',
  `category_id` BIGINT NOT NULL COMMENT '折算后的课程类别（通常创新创业/院选/专项）',
  `credit` DECIMAL(5,1) NOT NULL COMMENT '折算学分',
  `effective_year` INT NOT NULL COMMENT '生效年份',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '制度依据',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_comp_credit_rule_competition_type_competition_level_aw_7f1a14` (`competition_type`, `competition_level`, `award_level`, `effective_year`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='竞赛学分折算规则';

DROP TABLE IF EXISTS `minor_program`;
CREATE TABLE `minor_program` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `program_code` VARCHAR(32) NOT NULL COMMENT '项目代码',
  `program_name` VARCHAR(200) NOT NULL COMMENT '项目名称',
  `program_type` VARCHAR(20) NOT NULL COMMENT 'MINOR_DEGREE 辅修学位 / MINOR_MAJOR 辅修专业 / MICRO 微专业',
  `dept_id` BIGINT NOT NULL COMMENT '开设院系',
  `required_credits` DECIMAL(5,1) NOT NULL COMMENT '要求学分',
  `gpa_threshold` DECIMAL(4,2) NOT NULL COMMENT '申请 GPA 门槛；辅修学位 3.0，辅修应用课程 2.5',
  `apply_start_time` DATETIME COMMENT '申请开始',
  `apply_end_time` DATETIME COMMENT '申请结束',
  `study_duration_years` DECIMAL(3,1) COMMENT '修读年限',
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / CLOSED',
  `description` TEXT COMMENT '项目说明',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_minor_program_program_code` (`program_code`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='辅修/微专业项目';

DROP TABLE IF EXISTS `minor_program_course`;
CREATE TABLE `minor_program_course` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `program_id` BIGINT NOT NULL COMMENT '辅修/微专业项目',
  `course_id` BIGINT NOT NULL COMMENT '课程',
  `term_no` TINYINT COMMENT '建议修读学期',
  `credit` DECIMAL(5,1) NOT NULL COMMENT '学分',
  `assess_type` VARCHAR(20) NOT NULL COMMENT '考核方式',
  `sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_minor_program_course_program_id_course_id_active_flag` (`program_id`, `course_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='辅修培养计划课程';

DROP TABLE IF EXISTS `minor_apply`;
CREATE TABLE `minor_apply` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `program_id` BIGINT NOT NULL COMMENT '项目',
  `apply_type` VARCHAR(20) NOT NULL COMMENT 'MINOR_DEGREE / MINOR_MAJOR / MICRO',
  `gpa_snapshot` DECIMAL(4,2) COMMENT '申请时 GPA 快照',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_minor_apply_apply_no` (`apply_no`),
  UNIQUE KEY `uk_minor_apply_student_id_program_id_active_flag` (`student_id`, `program_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='辅修/微专业申请';

DROP TABLE IF EXISTS `wf_definition`;
CREATE TABLE `wf_definition` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `flow_code` VARCHAR(50) NOT NULL COMMENT '流程编码，如 `MAJOR_TRANSFER`',
  `flow_name` VARCHAR(100) NOT NULL COMMENT '流程名称',
  `business_type` VARCHAR(50) NOT NULL COMMENT '业务类型，与申请业务表一一对应',
  `version_no` INT NOT NULL DEFAULT 1 COMMENT '版本号',
  `description` VARCHAR(500) COMMENT '说明',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_wf_definition_flow_code_version_no_active_flag` (`flow_code`, `version_no`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程定义';

DROP TABLE IF EXISTS `wf_node_definition`;
CREATE TABLE `wf_node_definition` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `definition_id` BIGINT NOT NULL COMMENT '流程定义',
  `node_code` VARCHAR(50) NOT NULL COMMENT '节点编码，如 `DEPT_REVIEW`、`ACADEMIC_REVIEW`、`END`',
  `node_name` VARCHAR(100) NOT NULL COMMENT '节点名称',
  `node_order` INT NOT NULL COMMENT '节点顺序，从 1 开始',
  `node_type` VARCHAR(20) NOT NULL COMMENT 'APPROVE 审批 / END 结束',
  `approver_type` VARCHAR(20) COMMENT 'ROLE 按角色 / DEPT_ROLE 按系部+角色 / USER 指定人',
  `approver_value` VARCHAR(100) COMMENT '角色编码/用户 ID 列表',
  `allow_withdraw` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许申请人撤回；1 是 / 0 否',
  `timeout_hours` INT COMMENT '超时催办小时数',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_wf_node_definition_definition_id_node_code_active_flag` (`definition_id`, `node_code`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程节点定义';

DROP TABLE IF EXISTS `wf_instance`;
CREATE TABLE `wf_instance` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `instance_no` VARCHAR(32) NOT NULL COMMENT '实例编号',
  `definition_id` BIGINT NOT NULL COMMENT '流程定义',
  `business_type` VARCHAR(50) NOT NULL COMMENT '业务类型',
  `business_id` BIGINT NOT NULL COMMENT '业务主键（申请单 ID）',
  `title` VARCHAR(200) NOT NULL COMMENT '待办标题',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人',
  `applicant_dept_id` BIGINT COMMENT '申请人部门',
  `current_node_code` VARCHAR(50) COMMENT '当前节点；办结后为 END',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN / CANCELED',
  `submit_time` DATETIME COMMENT '提交时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `last_urge_time` DATETIME COMMENT '最后催办时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_wf_instance_instance_no` (`instance_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流程实例';

DROP TABLE IF EXISTS `wf_task`;
CREATE TABLE `wf_task` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `instance_id` BIGINT NOT NULL COMMENT '流程实例',
  `node_code` VARCHAR(50) NOT NULL COMMENT '节点编码',
  `node_order` INT NOT NULL COMMENT '节点顺序',
  `assignee_id` BIGINT COMMENT '审批人；角色池待认领时为空',
  `assignee_role` VARCHAR(50) COMMENT '审批角色',
  `assignee_dept_id` BIGINT COMMENT '审批人部门',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / TRANSFERRED / CANCELED',
  `comment` VARCHAR(1000) COMMENT '审批意见',
  `handle_time` DATETIME COMMENT '处理时间',
  `deadline_time` DATETIME COMMENT '处理截止时间，用于超时提醒',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='审批任务';

DROP TABLE IF EXISTS `wf_record`;
CREATE TABLE `wf_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `instance_id` BIGINT NOT NULL COMMENT '流程实例',
  `task_id` BIGINT COMMENT '审批任务',
  `node_code` VARCHAR(50) COMMENT '节点编码',
  `operator_id` BIGINT NOT NULL COMMENT '操作人',
  `action` VARCHAR(20) NOT NULL COMMENT 'SUBMIT / APPROVE / REJECT / WITHDRAW / URGE / CANCEL',
  `comment` VARCHAR(1000) COMMENT '意见',
  `snapshot_json` JSON COMMENT '节点快照（审批人、时间、业务状态）',
  `operate_time` DATETIME NOT NULL COMMENT '操作时间',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='审批记录';

DROP TABLE IF EXISTS `wf_urge`;
CREATE TABLE `wf_urge` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `instance_id` BIGINT NOT NULL COMMENT '流程实例',
  `task_id` BIGINT COMMENT '催办任务',
  `urger_id` BIGINT NOT NULL COMMENT '催办人',
  `target_user_id` BIGINT COMMENT '被催办人',
  `content` VARCHAR(500) COMMENT '催办内容',
  `urge_time` DATETIME NOT NULL COMMENT '催办时间',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='催办记录';

DROP TABLE IF EXISTS `app_direction_split`;
CREATE TABLE `app_direction_split` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `major_id` BIGINT NOT NULL COMMENT '专业',
  `current_direction_id` BIGINT COMMENT '当前方向；未分流为空',
  `target_direction_id` BIGINT NOT NULL COMMENT '目标方向',
  `study_term_id` BIGINT NOT NULL COMMENT '分流学期',
  `reason` VARCHAR(500) COMMENT '申请理由',
  `gpa_snapshot` DECIMAL(4,2) COMMENT '申请时 GPA',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_app_direction_split_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='专业方向分流申请';

DROP TABLE IF EXISTS `app_major_transfer`;
CREATE TABLE `app_major_transfer` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `from_major_id` BIGINT NOT NULL COMMENT '原专业',
  `to_major_id` BIGINT NOT NULL COMMENT '目标专业',
  `from_class_id` BIGINT COMMENT '原行政班',
  `to_class_id` BIGINT COMMENT '目标行政班，审批通过时确定',
  `effective_term_id` BIGINT NOT NULL COMMENT '生效学期',
  `reason` VARCHAR(500) NOT NULL COMMENT '申请理由',
  `gpa_snapshot` DECIMAL(4,2) COMMENT '申请时 GPA',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_app_major_transfer_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='转专业申请';

DROP TABLE IF EXISTS `app_innovation_credit`;
CREATE TABLE `app_innovation_credit` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `source_type` VARCHAR(32) NOT NULL COMMENT 'COMPETITION 竞赛 / PROJECT 项目 / PATENT 专利 / PAPER 论文 / OTHER',
  `source_ref_id` BIGINT COMMENT '来源记录 ID（如获奖记录）',
  `title` VARCHAR(200) NOT NULL COMMENT '成果名称',
  `credits` DECIMAL(5,1) NOT NULL COMMENT '申请认定学分',
  `category_id` BIGINT NOT NULL COMMENT '认定后课程类别',
  `attachment_file_id` BIGINT COMMENT '证明材料',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_app_innovation_credit_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='创新创业学分认定申请';

DROP TABLE IF EXISTS `app_certificate_print`;
CREATE TABLE `app_certificate_print` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `certificate_type` VARCHAR(32) NOT NULL COMMENT 'ENROLLMENT 在读证明 / TRANSCRIPT 成绩单 / STATUS 学籍证明',
  `language` VARCHAR(20) NOT NULL DEFAULT 'ZH' COMMENT 'ZH 中文 / EN 英文',
  `copies` INT NOT NULL DEFAULT 1 COMMENT '份数',
  `purpose` VARCHAR(500) COMMENT '用途',
  `delivery_mode` VARCHAR(20) NOT NULL DEFAULT 'SELF_PICKUP' COMMENT 'SELF_PICKUP 自取 / MAIL 邮寄',
  `recipient_address` VARCHAR(255) COMMENT '邮寄地址',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / COMPLETED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `file_id` BIGINT COMMENT '生成的 PDF 文件',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_app_certificate_print_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='证明打印申请';

DROP TABLE IF EXISTS `app_bank_account_change`;
CREATE TABLE `app_bank_account_change` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `old_bank_name` VARCHAR(100) COMMENT '原开户行',
  `old_account_no` VARCHAR(128) COMMENT '原卡号，AES 加密',
  `new_bank_name` VARCHAR(100) NOT NULL COMMENT '新开户行',
  `new_account_no` VARCHAR(128) NOT NULL COMMENT '新卡号，AES 加密',
  `reason` VARCHAR(500) COMMENT '变动原因',
  `attachment_file_id` BIGINT COMMENT '银行卡复印件',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_app_bank_account_change_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='银行账号变动申请';

DROP TABLE IF EXISTS `app_attendance_exemption`;
CREATE TABLE `app_attendance_exemption` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `class_id` BIGINT NOT NULL COMMENT '教学班',
  `apply_type` VARCHAR(20) NOT NULL COMMENT 'LISTEN_EXEMPT 免听 / PARTIAL_LISTEN 间听 / COURSE_EXEMPT 免修',
  `reason` VARCHAR(500) NOT NULL COMMENT '理由',
  `gpa_snapshot` DECIMAL(4,2) COMMENT '申请时 GPA，校验是否 ≥ 2.5',
  `conflict_desc` VARCHAR(500) COMMENT '选课冲突说明',
  `attachment_file_id` BIGINT COMMENT '证明材料',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_app_attendance_exemption_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='免听/间听/免修申请';

DROP TABLE IF EXISTS `app_veteran_exemption`;
CREATE TABLE `app_veteran_exemption` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `course_id` BIGINT NOT NULL COMMENT '申请免修课程',
  `enlistment_date` DATE COMMENT '入伍日期',
  `discharge_date` DATE COMMENT '退役日期',
  `certificate_file_id` BIGINT COMMENT '退伍证明',
  `reason` VARCHAR(500) COMMENT '申请理由',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_app_veteran_exemption_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='退伍学生课程免修申请';

DROP TABLE IF EXISTS `app_early_graduation`;
CREATE TABLE `app_early_graduation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `program_id` BIGINT NOT NULL COMMENT '培养方案',
  `expected_graduation_term_id` BIGINT NOT NULL COMMENT '期望毕业学期',
  `gpa_snapshot` DECIMAL(4,2) COMMENT '申请时 GPA，校验 ≥ 3.5',
  `earned_credits` DECIMAL(5,1) COMMENT '已修学分',
  `reason` VARCHAR(500) COMMENT '申请理由',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_app_early_graduation_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='提前毕业申请';

DROP TABLE IF EXISTS `app_credit_override`;
CREATE TABLE `app_credit_override` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `current_credits` DECIMAL(5,1) NOT NULL COMMENT '当前已选学分',
  `requested_credits` DECIMAL(5,1) NOT NULL COMMENT '申请修读学分',
  `override_type` VARCHAR(20) NOT NULL COMMENT 'OVER_MAX 超上限 / UNDER_MIN 低于下限',
  `reason` VARCHAR(500) NOT NULL COMMENT '申请理由',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_app_credit_override_apply_no` (`apply_no`),
  UNIQUE KEY `uk_app_credit_override_student_id_term_id_override_type_a_bd41fd` (`student_id`, `term_id`, `override_type`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='超/低学分修读审批';

DROP TABLE IF EXISTS `app_extend_study`;
CREATE TABLE `app_extend_study` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `apply_no` VARCHAR(32) NOT NULL COMMENT '申请单号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `extend_type` VARCHAR(20) NOT NULL COMMENT 'MAIN 主修延长 / MINOR 辅修延长',
  `current_max_end_date` DATE COMMENT '当前最长学习年限截止日',
  `requested_end_date` DATE NOT NULL COMMENT '申请延长后的截止日',
  `reason` VARCHAR(500) NOT NULL COMMENT '申请理由',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / WITHDRAWN',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_app_extend_study_apply_no` (`apply_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='延长修读申请';

DROP TABLE IF EXISTS `stu_register`;
CREATE TABLE `stu_register` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `register_type` VARCHAR(20) NOT NULL COMMENT 'ENROLLMENT 入学注册 / TERM 学期注册',
  `register_status` VARCHAR(20) NOT NULL COMMENT 'REGISTERED 已注册 / UNREGISTERED 未注册 / DELAYED 缓注册',
  `register_time` DATETIME COMMENT '注册时间',
  `operator_id` BIGINT COMMENT '经办人',
  `fee_cleared` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已缴清费用；0 时不允许注册',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_stu_register_student_id_term_id_register_type_active_flag` (`student_id`, `term_id`, `register_type`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='入学/学期注册';

DROP TABLE IF EXISTS `stu_status_change`;
CREATE TABLE `stu_status_change` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `change_no` VARCHAR(32) NOT NULL COMMENT '异动编号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `change_type` VARCHAR(32) NOT NULL COMMENT 'SUSPEND 休学 / RESUME 复学 / RETAIN 保留学籍 / WITHDRAW 退学 / ENLIST 入伍 / RETIRE 退役 / TRANSFER_IN 转入 / TRANSFER_OUT 转出',
  `from_status` VARCHAR(32) COMMENT '原学籍状态',
  `to_status` VARCHAR(32) COMMENT '新学籍状态',
  `effective_date` DATE NOT NULL COMMENT '生效日期',
  `expected_end_date` DATE COMMENT '预计结束日期（休学/保留/入伍）',
  `target_major_id` BIGINT COMMENT '目标专业（转专业/分流）',
  `target_direction_id` BIGINT COMMENT '目标方向（分流）',
  `target_class_id` BIGINT COMMENT '目标班级（转专业/分流）',
  `reason` VARCHAR(500) COMMENT '原因',
  `attachment_file_id` BIGINT COMMENT '证明材料',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / CANCELED',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `apply_time` DATETIME NOT NULL COMMENT '申请时间',
  `finish_time` DATETIME COMMENT '办结时间',
  `operator_id` BIGINT COMMENT '经办人',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_stu_status_change_change_no` (`change_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学籍异动';

DROP TABLE IF EXISTS `stu_major_history`;
CREATE TABLE `stu_major_history` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `major_id` BIGINT NOT NULL COMMENT '专业',
  `direction_id` BIGINT COMMENT '方向',
  `class_id` BIGINT NOT NULL COMMENT '行政班',
  `start_term_id` BIGINT NOT NULL COMMENT '生效学期',
  `end_term_id` BIGINT COMMENT '结束学期；空表示当前',
  `change_type` VARCHAR(32) NOT NULL COMMENT 'ENROLL 入学 / TRANSFER 转专业 / SPLIT 方向分流 / ADJUST 调整',
  `change_ref_id` BIGINT COMMENT '对应申请单 ID',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1 当前 / 0 历史',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='专业班级历史';

DROP TABLE IF EXISTS `stu_credit_recognition`;
CREATE TABLE `stu_credit_recognition` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `source_type` VARCHAR(32) NOT NULL COMMENT 'TRANSFER 转专业 / COMPETITION 竞赛 / VETERAN 退伍免修 / EXEMPTION 免修 / SUBSTITUTION 类别替代 / OTHER',
  `source_ref_type` VARCHAR(50) COMMENT '来源单据类型',
  `source_ref_id` BIGINT COMMENT '来源单据 ID',
  `course_id` BIGINT COMMENT '认定对应课程；竞赛等无课程时为空',
  `category_id` BIGINT NOT NULL COMMENT '计入课程类别',
  `credits` DECIMAL(5,1) NOT NULL COMMENT '认定学分',
  `title` VARCHAR(200) COMMENT '认定项目名称',
  `recognition_term_id` BIGINT COMMENT '计入学期',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
  `wf_instance_id` BIGINT COMMENT '审批流实例',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学分认定';

DROP TABLE IF EXISTS `stu_credit_ledger`;
CREATE TABLE `stu_credit_ledger` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `program_id` BIGINT NOT NULL COMMENT '培养方案',
  `category_id` BIGINT NOT NULL COMMENT '课程类别（六大类/子类）',
  `required_credits` DECIMAL(5,1) NOT NULL DEFAULT 0 COMMENT '要求学分',
  `earned_credits` DECIMAL(5,1) NOT NULL DEFAULT 0 COMMENT '已修得学分',
  `studying_credits` DECIMAL(5,1) NOT NULL DEFAULT 0 COMMENT '在修学分（已选未出成绩）',
  `recognized_credits` DECIMAL(5,1) NOT NULL DEFAULT 0 COMMENT '认定学分',
  `gap_credits` DECIMAL(5,1) NOT NULL DEFAULT 0 COMMENT '缺口学分 = 要求 − 已修 − 认定（不小于 0）',
  `last_calc_time` DATETIME COMMENT '最后重算时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '重算版本号',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_stu_credit_ledger_student_id_program_id_category_id_ac_1d8571` (`student_id`, `program_id`, `category_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学分账本';

DROP TABLE IF EXISTS `stu_gpa_snapshot`;
CREATE TABLE `stu_gpa_snapshot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `stat_type` VARCHAR(20) NOT NULL COMMENT 'TERM 学期 / YEAR 学年 / CUMULATIVE 累计',
  `term_id` BIGINT NOT NULL DEFAULT 0 COMMENT '学期 ID；学年/累计为 0',
  `academic_year` VARCHAR(9) NOT NULL DEFAULT '' COMMENT '学年；学期/累计可为空串',
  `gpa` DECIMAL(4,2) NOT NULL DEFAULT 0.00 COMMENT '平均学分绩点',
  `total_credits` DECIMAL(6,1) NOT NULL DEFAULT 0 COMMENT '参与计算总学分（按参数决定是否含两级制）',
  `total_grade_points` DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '学分绩点之和',
  `calc_time` DATETIME COMMENT '计算时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '成绩变化时递增，防旧值覆盖',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_stu_gpa_snapshot_student_id_stat_type_term_id_academic_f047b3` (`student_id`, `stat_type`, `term_id`, `academic_year`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='GPA 快照';

DROP TABLE IF EXISTS `stu_graduation_audit`;
CREATE TABLE `stu_graduation_audit` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `audit_batch_no` VARCHAR(32) NOT NULL COMMENT '审核批次号',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `program_id` BIGINT NOT NULL COMMENT '培养方案',
  `total_required` DECIMAL(5,1) NOT NULL COMMENT '应修总学分',
  `total_earned` DECIMAL(5,1) NOT NULL COMMENT '已修得总学分',
  `total_recognized` DECIMAL(5,1) NOT NULL DEFAULT 0 COMMENT '认定总学分',
  `gpa` DECIMAL(4,2) COMMENT '审核时 GPA',
  `discipline_cleared` TINYINT NOT NULL DEFAULT 1 COMMENT '处分是否已解除；1 是 / 0 否',
  `result` VARCHAR(20) NOT NULL COMMENT 'PASS 毕业 / FAIL 未通过 / COMPLETED 结业',
  `audit_time` DATETIME NOT NULL COMMENT '审核时间',
  `auditor_id` BIGINT COMMENT '审核人',
  `rule_snapshot` JSON COMMENT '审核时规则参数快照，便于复核',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_stu_graduation_audit_audit_batch_no_student_id_active_flag` (`audit_batch_no`, `student_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='毕业审核';

DROP TABLE IF EXISTS `stu_graduation_audit_detail`;
CREATE TABLE `stu_graduation_audit_detail` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `audit_id` BIGINT NOT NULL COMMENT '毕业审核',
  `category_id` BIGINT NOT NULL COMMENT '课程类别',
  `required_credits` DECIMAL(5,1) NOT NULL COMMENT '应修学分',
  `earned_credits` DECIMAL(5,1) NOT NULL COMMENT '已修学分',
  `gap_credits` DECIMAL(5,1) NOT NULL COMMENT '缺口学分',
  `pass_flag` TINYINT NOT NULL COMMENT '是否达标',
  `remark` VARCHAR(500) COMMENT '备注',
  `active_flag` TINYINT GENERATED ALWAYS AS (IF(deleted = 0, 1, NULL)) STORED COMMENT '逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用',
  UNIQUE KEY `uk_stu_graduation_audit_detail_audit_id_category_id_active_flag` (`audit_id`, `category_id`, `active_flag`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='毕业审核明细';

DROP TABLE IF EXISTS `stu_certificate`;
CREATE TABLE `stu_certificate` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `certificate_type` VARCHAR(32) NOT NULL COMMENT 'GRADUATION 毕业证 / COMPLETION 结业证 / DEGREE 学位证 / ENROLLMENT 在读证明',
  `certificate_no` VARCHAR(64) NOT NULL COMMENT '证书编号',
  `issue_date` DATE NOT NULL COMMENT '发证日期',
  `issue_operator_id` BIGINT COMMENT '经办人',
  `status` VARCHAR(20) NOT NULL DEFAULT 'VALID' COMMENT 'VALID / REPLACED / REVOKED',
  `replaced_certificate_id` BIGINT COMMENT '换发时指向原证书（结业换毕业）',
  `minor_program_id` BIGINT COMMENT '辅修项目；辅修学位在主修证书注明时使用',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_stu_certificate_certificate_no` (`certificate_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='证书';

DROP TABLE IF EXISTS `stu_discipline`;
CREATE TABLE `stu_discipline` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `discipline_type` VARCHAR(32) NOT NULL COMMENT 'WARNING 警告 / SERIOUS_WARNING 严重警告 / DEMERIT 记过 / PROBATION 留校察看 / EXPELLED 开除',
  `reason` VARCHAR(500) NOT NULL COMMENT '处分原因',
  `decision_no` VARCHAR(64) COMMENT '处分决定文号',
  `decision_date` DATE NOT NULL COMMENT '处分日期',
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE 未解除 / REMOVED 已解除',
  `removed_date` DATE COMMENT '解除日期',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='处分';

DROP TABLE IF EXISTS `warn_batch`;
CREATE TABLE `warn_batch` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `batch_no` VARCHAR(32) NOT NULL COMMENT '批次号',
  `term_id` BIGINT NOT NULL COMMENT '学期',
  `academic_year` VARCHAR(9) COMMENT '学年',
  `batch_type` VARCHAR(20) NOT NULL COMMENT 'SEMESTER 学期预警 / YEAR 学年预警 / TWO_YEAR 两学年累计预警',
  `start_time` DATETIME NOT NULL COMMENT '跑批开始',
  `end_time` DATETIME COMMENT '跑批结束',
  `status` VARCHAR(20) NOT NULL DEFAULT 'RUNNING' COMMENT 'RUNNING / FINISHED / FAILED',
  `rule_snapshot` JSON COMMENT '跑批时预警阈值快照',
  `total_students` INT NOT NULL DEFAULT 0 COMMENT '参与计算学生数',
  `warning_count` INT NOT NULL DEFAULT 0 COMMENT '命中预警人数',
  `operator_id` BIGINT COMMENT '操作人',
  `error_msg` TEXT COMMENT '失败原因',
  `remark` VARCHAR(500) COMMENT '备注',
  UNIQUE KEY `uk_warn_batch_batch_no` (`batch_no`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='预警批次';

DROP TABLE IF EXISTS `warn_record`;
CREATE TABLE `warn_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `batch_id` BIGINT NOT NULL COMMENT '预警批次',
  `student_id` BIGINT NOT NULL COMMENT '学生',
  `warn_type` VARCHAR(32) NOT NULL COMMENT 'SCORE_WARNING 成绩警告 / ACADEMIC_CRISIS 学业危机警告',
  `level` VARCHAR(20) COMMENT '预警级别：SEMESTER / YEAR / TWO_YEAR',
  `term_id` BIGINT COMMENT '学期',
  `academic_year` VARCHAR(9) COMMENT '学年',
  `gpa` DECIMAL(4,2) COMMENT '学期/学年 GPA',
  `failed_credits` DECIMAL(5,1) COMMENT '不及格学分',
  `total_credits` DECIMAL(5,1) COMMENT '修读总学分',
  `ratio` DECIMAL(6,4) COMMENT '不及格比例；命中学业危机时使用',
  `threshold_snapshot` JSON COMMENT '命中时的阈值与规则快照',
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE 待处理 / HANDLED 已跟进 / CLOSED 已关闭',
  `handle_remark` VARCHAR(500) COMMENT '处理说明',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='预警记录';

DROP TABLE IF EXISTS `warn_notice`;
CREATE TABLE `warn_notice` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `warn_id` BIGINT NOT NULL COMMENT '预警记录',
  `target_type` VARCHAR(20) NOT NULL COMMENT 'STUDENT 学生 / PARENT 家长 / DEPT 系部',
  `target_user_id` BIGINT COMMENT '接收人用户 ID（学生/教师/系部管理员）；家长通知为空，靠 warn_id 关联学生',
  `contact_masked` VARCHAR(20) COMMENT '仅存掩码联系方式，如 `138****1234`；禁止存完整号码/邮箱',
  `channel` VARCHAR(20) NOT NULL COMMENT 'PORTAL 站内 / SMS 短信 / EMAIL 邮件 / PRINT 打印',
  `send_status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / SENT / FAILED',
  `send_time` DATETIME COMMENT '发送时间',
  `operator_id` BIGINT COMMENT '操作人',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='预警通知记录';

DROP TABLE IF EXISTS `warn_handle`;
CREATE TABLE `warn_handle` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `create_by` BIGINT NULL COMMENT '创建人',
  `update_by` BIGINT NULL COMMENT '更新人',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 删除',
  `warn_id` BIGINT NOT NULL COMMENT '预警记录',
  `handler_id` BIGINT NOT NULL COMMENT '跟进人（辅导员/教学秘书）',
  `handle_type` VARCHAR(20) NOT NULL COMMENT 'TALK 谈话 / VISIT 家访 / PLAN 帮扶计划 / OTHER',
  `content` TEXT COMMENT '跟进内容',
  `handle_time` DATETIME NOT NULL COMMENT '跟进时间',
  `next_follow_date` DATE COMMENT '下次跟进日期',
  `remark` VARCHAR(500) COMMENT '备注',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='预警跟进';
SET FOREIGN_KEY_CHECKS = 1;
