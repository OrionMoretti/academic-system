# 贡献指南

本项目按“小步提交、分支开发、合并前验证”的方式维护。以下约定适用于后续所有改动。

## 1. 分支

- `main`：始终保持可构建、可演示。
- `feat/<模块>-<主题>`：新功能，例如 `feat/module4-enrollment-lottery`。
- `fix/<问题>`：缺陷修复。
- `chore/<主题>`：构建、依赖、文档、脚本等工程改动。
- 一个分支只做一件事；合并后删除分支。

## 2. 提交信息

采用 Conventional Commits：

```text
<type>(<scope>): <中文摘要，不超过 50 字>

<变更背景与原因>

- 关键改动 1
- 关键改动 2

验证：mvn -B -ntp test / pnpm --dir web build
```

常用 type：

| type | 用途 |
|---|---|
| feat | 新功能 |
| fix | 缺陷修复 |
| refactor | 重构，不改变外部行为 |
| test | 测试 |
| docs | 文档 |
| chore | 构建、依赖、脚本、目录整理 |
| perf | 性能优化 |

要求：

- 一个提交只做一类改动，不把“后端接口 + 前端页面 + 截图 + 文档”混在一起；
- 摘要说明“做了什么”，正文说明“为什么”；
- 不提交 `target/`、`node_modules/`、`dist/`、日志、截图临时文件、密钥和本机路径。

## 3. 本地验证

提交前至少执行：

```bash
mvn -B -ntp test
mvn -B -ntp -DskipTests package
pnpm --dir web install --frozen-lockfile
pnpm --dir web build
```

涉及数据库或接口时，再执行对应模块的冒烟脚本：

```bash
node tools/module15-rag-smoke-test.mjs
```

## 4. Pull Request

- 从功能分支向 `main` 发起 PR；
- 使用 `.github/pull_request_template.md` 填写变更说明、验证结果和风险；
- CI 必须通过后才能合并；
- 不直接在 `main` 上提交功能代码（紧急文档修正除外）。

## 5. 代码与数据约定

- 后端严格分层：Controller / Service / Mapper；DTO 入参、VO 出参；
- 金额、学分、绩点统一 `BigDecimal`；
- SQL 必须带逻辑删除条件，禁止 `SELECT *`；
- 业务规则参数写入 `sys_rule_config`，不硬编码；
- 新增表、字段、接口同步更新 `docs/` 对应文档；
- 不提交真实 API Key、数据库密码、学生隐私数据。