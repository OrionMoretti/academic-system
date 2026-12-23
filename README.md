# 高校学分制教务管理系统

[![CI](https://github.com/OrionMoretti/academic-system/actions/workflows/ci.yml/badge.svg)](https://github.com/OrionMoretti/academic-system/actions/workflows/ci.yml)

面向高校学分制教务场景的本科毕业设计项目，覆盖 **5 类角色、15 个功能模块、116 张业务表 + 5 张 RAG 表**，并实现选课高并发、自动排课、规则配置化和 RAG 智能教务问答等亮点。

> **公网演示**：<http://47.100.213.253/>（演示账号 `admin / 123456`，其余账号见下文；部署记录见 [`docs/38-公网部署说明.md`](docs/38-公网部署说明.md)）
>
> 项目定位：教学与毕业设计演示，不替代学校真实生产系统。

![登录页](docs/screenshots/login.png)

## 技术栈

| 层次 | 技术 |
|---|---|
| 后端 | JDK 17、Spring Boot 3.2.5、MyBatis-Plus 3.5.17、Spring Security、JWT（JJWT 0.12.5）、springdoc-openapi 2.3.0 |
| 数据库 | MySQL 8（utf8mb4） |
| 缓存 | Redis 7（登录 Token 白名单；不可用时自动降级为进程内存储） |
| 前端 | Vue 3.4、TypeScript 5.6、Vite 5、Element Plus 2.8、Pinia 2.2、Axios 1.7、ECharts 5.5 |
| 构建 | Maven 3.9、pnpm 9+、Node.js 20+ |

> 说明：项目最初按 Spring Boot 3.2.x + MyBatis-Plus 3.5.x + Knife4j 设计。当前离线开发环境使用 Spring Boot 3.2.5、MyBatis-Plus 3.5.17，并用 springdoc 替代 Knife4j；接口文档地址为 `/doc.html`，可平滑替换回 Knife4j。

## 功能模块

| 序号 | 模块 | 主要能力 |
|---|---|---|
| 1 | 基础信息 | 个人信息、培养计划、分类学分要求、学分账本、学业进度 |
| 2 | 基础数据与教学计划 | 院系、专业、班级、学期、课程、教室、教师、培养方案版本 |
| 3 | 开课与排课 | 开课计划、教学班、冲突检测、调停课、教室借用 |
| 4 | 选课管理 | 先到先得/抽签、重修/刷分、课表、学分收费、教材 |
| 5 | 成绩与评教 | 分项合成、提交审核、修改留痕、成绩单、评教 |
| 6 | 考试与统考 | 考试安排、考场监考、补考/缓考、统考成绩 |
| 7 | 竞赛与竞赛学分 | 竞赛报名、获奖登记、创新创业学分折算 |
| 8 | 微专业与辅修 | 辅修计划、辅修/微专业选课与申请、延长修读 |
| 9 | 统一申请审批流 | 10 类申请、系部初审、教务复审、撤回/催办/留痕 |
| 10 | 学籍管理 | 注册、休复学、退学、转专业、分流、毕业审核 |
| 11 | 学业预警 | 三类预警规则、批量跑批、通知与跟进 |
| 12 | 公共信息与个人助理 | 通知、指南、联系方式、留言、修改密码 |
| 13 | 数据看板 | 选课热度、成绩/GPA 分布、重修趋势、预警统计 |
| 14 | 系统管理 | 用户、角色、菜单、字典、规则参数、操作/登录日志 |
| 15 | 智能教务问答 RAG | 知识库、MySQL ngram 检索、LLM 引用回答、拒答、反馈 |

## 项目结构

```text
.
├── jwc-common/        # 统一响应、错误码、分页、业务异常
├── jwc-framework/     # Security/JWT、MyBatis-Plus、全局异常、Redis TokenStore
├── jwc-system/        # 用户、角色、菜单、字典、规则参数、日志
├── jwc-academic/      # 教务业务：基础数据/培养方案/开课/选课/成绩/考试/学籍/预警/RAG 等
├── jwc-boot/          # 启动模块与配置
├── web/               # Vue 3 + TypeScript + Element Plus 前端
├── sql/               # 建表、基础数据与各模块演示数据
├── deploy/            # Nginx、systemd 部署模板与部署手册
├── docs/              # 架构、数据库、接口、规则映射、各模块设计与自测
└── tools/             # 截图、冒烟测试、数据生成脚本
```

更细的目录说明见 [`docs/项目目录说明.md`](docs/项目目录说明.md)。

## 快速启动

### 1. 环境要求

- JDK 17+（本项目源码以 Java 17 为目标）
- Maven 3.9+
- MySQL 8.0+
- Node.js 20+、pnpm 9+
- Redis 7（可选，未启动时自动使用进程内 Token 存储）

### 2. 初始化数据库

```bash
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS jwc DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"

mysql -uroot -p jwc < sql/01_schema.sql
mysql -uroot -p jwc < sql/02_data.sql
mysql -uroot -p jwc < sql/03_demo_business.sql
```

再导入各业务模块演示数据（`11/13/14` 不新增表，可跳过）：

```bash
for f in 04_module4_demo 05_module5_demo 06_module6_demo 07_module7_demo \
         08_module8_demo 09_module9_demo 10_module10_demo 12_module12_demo \
         15_module15_rag; do
  mysql -uroot -p jwc < "sql/${f}.sql"
done
```

导入完成后共 **121 张表**（116 张业务表 + 5 张 RAG 表）。`01_schema.sql` 会重建表，`02/03` 及其余模块脚本可重复执行；详细说明与核对 SQL 见 [`deploy/README.md`](deploy/README.md)。

### 3. 启动后端

```bash
mvn -DskipTests package
java -jar jwc-boot/target/jwc-boot-1.0.0.jar
```

数据库连接通过环境变量覆盖：

```bash
# Windows PowerShell
$env:MYSQL_USERNAME="root"
$env:MYSQL_PASSWORD="你的密码"

# Linux / macOS
export MYSQL_USERNAME=root
export MYSQL_PASSWORD=你的密码
```

默认端口：`8080`；接口文档：<http://127.0.0.1:8080/doc.html>。

### 4. 启动前端

```bash
cd web
pnpm install
pnpm dev
```

默认地址：<http://127.0.0.1:5173>，`/api` 已代理到 `127.0.0.1:8080`。

### 5. 演示账号

| 角色 | 账号 | 密码 |
|---|---|---|
| 超级管理员 | `admin` | `123456` |
| 教务管理员 | `jwc` | `123456` |
| 系部教学秘书 | `secretary` | `123456` |
| 教师 | `T2001` | `123456` |
| 学生 | `20220001` | `123456` |

> 演示密码仅用于本地演示，部署到公网前必须修改。

## RAG 智能教务问答

模块 15 支持将办事指南、通知、制度、培养方案等文档导入知识库，通过 MySQL 8 `ngram` 全文索引召回，再调用 DeepSeek/OpenAI 兼容接口生成带引用的回答。

启用方式：

```bash
# Windows PowerShell
$env:LLM_API_KEY="你的 API Key"
java -jar jwc-boot/target/jwc-boot-1.0.0.jar
```

首次使用需在管理端“知识库管理”中点击“同步 CMS”或“重建全部切片”，也可直接导入 `sql/15_module15_rag.sql` 的示例文档。Key 只从环境变量读取，不写入代码与仓库。

## 测试与验证

```bash
# 后端
mvn test
mvn -DskipTests package

# 前端
cd web
pnpm build
```

各模块自测说明位于 `docs/`：

- [`docs/README.md`](docs/README.md)：全部文档索引
- [`docs/01-系统架构与模块设计.md`](docs/01-系统架构与模块设计.md)
- [`docs/02-数据库设计.md`](docs/02-数据库设计.md)
- [`docs/03-接口总清单.md`](docs/03-接口总清单.md)
- [`docs/04-业务规则落地映射.md`](docs/04-业务规则落地映射.md)
- [`docs/08-模块1-启动与自测.md`](docs/08-模块1-启动与自测.md)
- [`docs/37-模块15-智能教务问答RAG-启动与自测.md`](docs/37-模块15-智能教务问答RAG-启动与自测.md)
- [`docs/38-公网部署说明.md`](docs/38-公网部署说明.md)：公网环境、部署过程、问题处理与验证记录

## 公网部署

- 演示地址：<http://47.100.213.253/>
- 部署手册（Nginx + systemd + MySQL + Redis）：[`deploy/README.md`](deploy/README.md)
- 验收用部署记录：[`docs/38-公网部署说明.md`](docs/38-公网部署说明.md)

部署要点：Nginx 80 托管前端并反代 `/api/`；Spring Boot 默认只监听 `127.0.0.1:8080`；MySQL/Redis 仅本机；PDF 字体自动回退 Windows/Linux 中文字体。公网环境只用于毕业设计演示，正式上线前需改默认密码、启用 HTTPS 并收紧接口文档/SSH 访问。

## 设计亮点

1. **选课并发控制**：Redis 预扣余量 + Lua 原子脚本 + 数据库唯一索引 + 教学班乐观锁兜底，配套补偿与对账。
2. **自动排课**：时间片位图 + MRV 排序 + 贪心回溯 + 前向检查，冲突可解释、结果可人工调整。
3. **规则配置化**：学制、学分、绩点、收费、预警、缓考等规则由 `sys_rule_config` 驱动，改制度不改代码。
4. **RAG 智能问答**：MySQL ngram 召回 + 权限过滤 + 大模型引用回答 + 无依据拒答，可评估召回与引用准确率。

## 说明

- 本项目用于课程设计与毕业设计学习交流。
- 项目中不包含任何真实学生隐私数据，演示数据均为生成数据。
- `.local/`、数据库密码、LLM API Key 等敏感信息已被 `.gitignore` 排除。