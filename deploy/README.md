# 部署手册（Nginx + Spring Boot + MySQL + Redis）

本目录提供项目在 **Linux 单机** 上部署所需的配置模板与操作说明，适用于课程验收、答辩演示和内网/云服务器部署。

> 演示环境：<http://47.100.213.253/>（仅作为毕业设计演示，不等同于学校真实生产系统）
>
> 演示账号与初始密码见根目录 [README](../README.md#5-演示账号)；**上线前必须修改默认密码**。

## 1. 部署拓扑

```text
浏览器
  │  HTTP :80
  ▼
Nginx（/var/www/jwc 静态前端 + /api/ 反向代理 + /doc.html 接口文档）
  │  proxy_pass http://127.0.0.1:8080
  ▼
Spring Boot（jwc-boot.jar，只监听 127.0.0.1:8080，systemd 管理）
  ├── MySQL 8（127.0.0.1:3306，库 jwc）
  └── Redis（127.0.0.1:6379，Token 白名单；不可用时自动降级进程内存储）
```

要点：

- 后端默认只监听回环地址（`application.yml` 中 `server.address: ${SERVER_ADDRESS:127.0.0.1}`），公网只暴露 Nginx 的 80 端口；不要再把 8080 直接映射到公网。
- 前端与后端同源，通过 `/api` 访问，无需配置跨域；若前后端分开部署，需同时调整 Nginx 代理和前端 `VITE_API_BASE`。
- MySQL、Redis 只监听 `127.0.0.1`，不要对公网开放 3306/6379。

## 2. 演示服务器参考（2026-12 实际部署）

| 项 | 值 |
|---|---|
| 云主机 | 阿里云 ECS，Ubuntu 22.04.5 LTS，1.7 GiB 内存 |
| 公网 IP | `47.100.213.253` |
| 后端目录 | `/srv/share/ohci/academic-system` |
| 后端 jar | `/srv/share/ohci/academic-system/jwc-boot/target/jwc-boot-1.0.0.jar` |
| 前端目录 | `/var/www/jwc` |
| Nginx 站点 | `/etc/nginx/sites-available/jwc` |
| systemd 服务 | `jwc.service` |
| 日志 | `/var/log/jwc/app.log`、`/var/log/jwc/error.log` |
| 运行用户 | `ohci` |
| JDK | OpenJDK 17.0.21 |
| MySQL | 8.0.46 |
| Redis | 6.0.16（只用 SETEX/GET/DEL/PING，Redis 7 同样兼容；不可用时自动降级） |
| Nginx | 1.18.0 |
| 端口 | 公网 80/22；3306/6379 仅本机；8080 仅 127.0.0.1 |

> 部署机实际使用的 Redis 为 6.0.16，低于设计目标 Redis 7；`TokenStore` 是最小 RESP 客户端，使用命令在 6/7/8 上一致。开发机 WSL 中实测 Redis 8.0.5。

## 3. 全新部署步骤

以下命令以 Ubuntu 22.04 为例。把 `<...>` 换成自己的值。

### 3.1 安装基础软件

```bash
sudo apt-get update
sudo apt-get install -y openjdk-17-jre-headless nginx mysql-server redis-server fonts-arphic-gbsn00lp
# 可选：在部署机编译时需要 JDK 17 与 Maven；只运行 jar 时 JRE 即可
```

中文字体用于证书/成绩单 PDF。`fonts-arphic-gbsn00lp` 提供 `gbsn00lp.ttf`；项目也支持 Windows 黑体 `C:/Windows/Fonts/simhei.ttf` 和文泉驿/AR PL 系列，见 `PdfFontSupport`。

### 3.2 初始化数据库

```bash
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS jwc DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
mysql -uroot -p jwc < sql/01_schema.sql
mysql -uroot -p jwc < sql/02_data.sql
mysql -uroot -p jwc < sql/03_demo_business.sql
```

再导入各业务模块演示数据（`11/13/14` 不新增表也不单独提供种子，可跳过）：

```bash
for f in 04_module4_demo 05_module5_demo 06_module6_demo 07_module7_demo \
         08_module8_demo 09_module9_demo 10_module10_demo 12_module12_demo \
         15_module15_rag; do
  mysql -uroot -p jwc < "sql/${f}.sql"
done
```

脚本说明：

- `01_schema.sql` 建 116 张业务表；`15_module15_rag.sql` 再建 5 张 RAG 表，共 **121 张**。
- `01` 会 `DROP TABLE` 后重建；`02`、`03` 及模块种子先按依赖反序清理再插入，可重复执行；**顺序必须按上面**。
- 每个模块种子脚本独立；只演示部分模块时，至少导入 `01/02/03`，再导入对应模块脚本。
- 导入后核对：

```bash
mysql -uroot -p -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='jwc';"   # 121
mysql -uroot -p jwc -e "SELECT COUNT(*) FROM base_student; SELECT COUNT(*) FROM base_course; SELECT COUNT(*) FROM base_teach_class; SELECT COUNT(*) FROM sys_rule_config;"
```

推荐为应用建最小权限账号，而不是让应用用 root：

```sql
CREATE USER 'jwc_app'@'localhost' IDENTIFIED BY '<强密码>';
GRANT SELECT, INSERT, UPDATE, DELETE ON jwc.* TO 'jwc_app'@'localhost';
FLUSH PRIVILEGES;
```

> RAG 的 `ngram` 索引和表结构由 SQL 脚本创建，应用运行期不执行 DDL；若后续增加自动建表/迁移，需要补 `CREATE/ALTER/INDEX` 权限。

### 3.3 构建后端

```bash
mvn -DskipTests package
# 产物：jwc-boot/target/jwc-boot-1.0.0.jar
```

部署机内存较小时，建议只构建一次后在本地/CI 构建并上传 jar；服务器上直接运行 JRE 即可。

### 3.4 部署后端（systemd）

```bash
sudo mkdir -p /srv/share/ohci/academic-system /var/log/jwc
sudo chown -R ohci:ohci /srv/share/ohci/academic-system /var/log/jwc
# 将仓库放到 /srv/share/ohci/academic-system，或只上传 jar 到该目录的 jwc-boot/target/
sudo cp deploy/jwc.service.example /etc/systemd/system/jwc.service
sudo mkdir -p /etc/jwc
sudo tee /etc/jwc/jwc.env >/dev/null <<'EOF'
MYSQL_PASSWORD=<数据库密码>
JWT_SECRET=<至少 32 字节随机串>
LLM_API_KEY=<DeepSeek 或 OpenAI 兼容 API Key>
EOF
sudo chmod 600 /etc/jwc/jwc.env
sudo systemctl daemon-reload
sudo systemctl enable --now jwc
sudo systemctl status jwc --no-pager
```

`jwc.service.example` 已包含：

- `MYSQL_USERNAME=jwc_app`、`MYSQL_PASSWORD`、`JWT_SECRET`、`LLM_API_KEY` 等环境变量（敏感值走 `/etc/jwc/jwc.env`，不要写进单元文件）；
- `JWC_RAG_ENABLED=true`、`LLM_ENABLED=true`、`LLM_BASE_URL=https://api.deepseek.com/v1`、`LLM_MODEL=deepseek-chat`；
- `-Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai`；
- `server.address` 默认 `127.0.0.1`，无需额外设置；
- PDF 字体默认自动回退；也可在 `/etc/jwc/jwc.env` 设置 `JWC_PDF_FONT_PATH=/usr/share/fonts/truetype/arphic-gbsn00lp/gbsn00lp.ttf` 强制指定。

首次部署需确认 `jwc` 日志无启动异常：

```bash
sudo journalctl -u jwc -n 80 --no-pager
sudo tail -n 80 /var/log/jwc/error.log
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:8080/api/auth/login \
  -H 'Content-Type: application/json' -d '{"username":"admin","password":"123456"}'
```

### 3.5 构建并部署前端

```bash
cd web
pnpm install --frozen-lockfile
pnpm build
# 产物：web/dist
sudo mkdir -p /var/www/jwc
sudo rsync -a --delete web/dist/ /var/www/jwc/
```

> 如果前端构建环境受 Windows 临时目录权限影响，见根目录 `docs/38-公网部署说明.md` 的构建备注；常规 Linux 环境直接 `pnpm build` 即可。

### 3.6 配置 Nginx

```bash
sudo cp deploy/nginx-jwc.conf /etc/nginx/sites-available/jwc
sudo ln -sf /etc/nginx/sites-available/jwc /etc/nginx/sites-enabled/jwc
# 如默认站点占用 default_server，按需调整或禁用：
# sudo rm -f /etc/nginx/sites-enabled/default
sudo nginx -t
sudo systemctl reload nginx
```

`deploy/nginx-jwc.conf` 的行为：

| 路径 | 处理 |
|---|---|
| `/` | 尝试静态文件；找不到回退 `index.html`（Vue Router history 模式） |
| `/api/` | 反向代理 `http://127.0.0.1:8080`，保留 `Host`/`X-Forwarded-*` |
| `/doc.html`、`/swagger-ui`、`/v3/api-docs`、`/webjars/` | 反向代理到后端接口文档；如不想公开文档，可注释该 location |
| 静态资源 | 7 天缓存 |

> 生产环境正式上线建议启用 HTTPS（云厂商证书或 Let's Encrypt），并将 HTTP 301 到 HTTPS；本演示环境为方便验收暂时只开 HTTP 80。

### 3.7 验证

```bash
# 1) 公网登录
curl -s -X POST http://47.100.213.253/api/auth/login \
  -H 'Content-Type: application/json' -d '{"username":"admin","password":"123456"}'

# 2) 8080 不应被公网访问（应超时/拒绝）
curl -m 3 http://47.100.213.253:8080/api/auth/login

# 3) 服务端确认只监听回环
ss -ltn | grep -E ':8080|:80 '
# 期望看到 0.0.0.0:80 / [::]:80 与 127.0.0.1:8080
```

## 4. 升级与回滚

### 4.1 升级后端

```bash
TS=$(date +%Y%m%d_%H%M%S)
cp jwc-boot/target/jwc-boot-1.0.0.jar ~/jwc-boot-new.jar
# 上传到服务器后：
sudo systemctl stop jwc
cp /srv/share/ohci/academic-system/jwc-boot/target/jwc-boot-1.0.0.jar \
   /home/ohci/backup/jwc-boot-before-${TS}.jar
sudo cp ~/jwc-boot-new.jar /srv/share/ohci/academic-system/jwc-boot/target/jwc-boot-1.0.0.jar
sudo systemctl start jwc
```

必须 **先 stop 再替换**。JVM 正在运行旧 jar 时直接覆盖文件，会出现 `ClassNotFoundException: org.apache.catalina.Lifecycle$SingleUse` 之类的关闭阶段异常和日志噪音。

### 4.2 回滚后端

```bash
sudo systemctl stop jwc
sudo cp /home/ohci/backup/jwc-boot-before-<时间>.jar \
        /srv/share/ohci/academic-system/jwc-boot/target/jwc-boot-1.0.0.jar
sudo systemctl start jwc
```

### 4.3 数据库备份/恢复

```bash
# 备份
mysqldump -uroot -p --single-transaction --routines --triggers jwc > ~/backup/jwc_$(date +%Y%m%d_%H%M).sql
# 恢复
mysql -uroot -p jwc < ~/backup/jwc_<时间>.sql
```

> 演示机在部署前已保留 `/home/ohci/backup/jwc_before_demo_1222_1641.sql` 作为初始备份。升级前先备份数据库，再替换 jar。

### 4.4 前端回滚

保留上一版 `dist`（例如 `/var/www/jwc.bak-<时间>`），回滚时 `rsync` 回去并 reload Nginx。

## 5. 安全与运行限制（答辩时如实说明）

1. **演示密码**：`admin / jwc / secretary / T2001 / 20220001` 初始密码均为 `123456`。这是演示账号，正式上线前必须修改；不要将真实学生信息导入公网实例。
2. **HTTP**：当前公网只开 80，没有 TLS。正式环境应启用 HTTPS，并把演示密码、JWT、LLM Key 放在环境变量/密钥管理器中。
3. **接口文档**：`/doc.html` 当前可通过 Nginx 访问，便于验收；正式环境应关闭或限制来源 IP。
4. **SSH**：演示机使用密码登录；正式环境建议改为密钥登录、禁用密码认证，并限制安全组来源。
5. **端口**：后端 8080 已收敛到 `127.0.0.1`；Nginx 是唯一公网入口。MySQL/Redis 仅本机。
6. **RAG Key**：`LLM_API_KEY` 只从环境变量读取；若 Key 额度耗尽，RAG 回答会失败，但教务主流程不受影响。无 Key 时检索/管理功能仍可用。
7. **单机限制**：演示机 1.7 GiB 内存，后端按 `-Xms128m -Xmx384m` 配置；不适合真实高并发。选课并发亮点（Redis Lua + 乐观锁）已在模块 4 压测脚本与文档中说明，生产需独立 Redis/MySQL 与多实例。
8. **数据**：全部为生成/演示数据，不包含真实学生隐私。

## 6. 相关文档

- [项目 README](../README.md)
- [docs/38-公网部署说明.md](../docs/38-公网部署说明.md)（验收用完整记录）
- [docs/08-模块1-启动与自测.md](../docs/08-模块1-启动与自测.md)（本地开发启动与排错）
- [docs/37-模块15-智能教务问答RAG-启动与自测.md](../docs/37-模块15-智能教务问答RAG-启动与自测.md)（RAG Key 与索引）
- `deploy/nginx-jwc.conf`、`deploy/jwc.service.example`
