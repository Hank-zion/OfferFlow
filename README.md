# OfferFlow

[![CI](https://github.com/Hank-zion/OfferFlow/actions/workflows/ci.yml/badge.svg)](https://github.com/Hank-zion/OfferFlow/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

面向高校求职者的求职进度管理系统，帮助用户统一管理求职投递、跟踪招聘阶段、记录面试复盘，并通过数据统计了解求职进展。

> **第一次使用？** 请先阅读[普通用户新手使用指南](outputs/OfferFlow-新手使用指南.md)，了解如何进入系统并完成求职记录管理。
>
> **本次优化：** 新增零配置本地模式：内置 H2 文件数据库 + 前端打包进同一个 jar，双击 `start-offerflow.cmd` 即可使用，不再需要每次配置或启动 MySQL。界面同步做了视觉刷新（超宽屏限宽居中、指标卡、看板卡片、侧栏、移动端单列看板）。后端统计聚合、分页响应和错误处理已重构，前端拆分为组件与纯函数模块，并补齐分页、薪资/投递日期、移动端导航等体验。变更明细与验证结果见[优化报告](outputs/OfferFlow-优化报告.md)。

## 项目预览

| 今日工作台 | 求职看板 |
| :---: | :---: |
| ![今日工作台](docs/screenshots/today-workbench.png) | ![求职看板](docs/screenshots/board.png) |

| 数据分析与导出 | 新增/编辑投递 |
| :---: | :---: |
| ![数据分析](docs/screenshots/analytics.png) | ![投递表单](docs/screenshots/application-form.png) |

| AI 面试助手 |
| :---: |
| ![AI 面试助手](docs/screenshots/ai-assistant.png) |

## 这个项目解决什么问题

求职过程中，投递记录、跟进时间、面试轮次和复盘内容容易散落在聊天记录、表格和备忘录里。OfferFlow 把这些信息收拢到一个页面，并通过“今日工作台”回答三个问题：

- 今天该跟进谁？
- 接下来有哪些面试？
- 哪些投递已经太久没有动静？

它不是简单地堆功能，而是围绕“投递 → 跟进 → 面试 → Offer”的实际流程设计数据模型和交互。

## 文档入口

- **普通用户：**[新手使用指南](outputs/OfferFlow-新手使用指南.md)，介绍系统用途、注册登录、投递管理和面试复盘。
- **项目运行与开发：**本文后续章节说明本地环境准备、数据库配置、前后端启动、测试和安全注意事项。当前项目没有在线服务，但提供本地一键模式和 Docker Compose。
- **架构说明：**[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)，包含分层、ERD、关键流程和技术取舍。
- **优化说明：**[优化报告](outputs/OfferFlow-优化报告.md)，记录本轮结构、性能和体验改进及验证方式。

## 核心功能

- 用户注册与登录。
- 求职投递记录的新增、编辑和删除。
- 待投递、已投递、笔试、面试中、Offer、已拒绝六阶段进度跟踪。
- 投递日期、城市、来源和薪资范围管理。
- 为每条投递设置“下一步行动 + 提醒日期”，看板显示逾期、今天、7 天内跟进队列。
- **今日工作台**：集中展示到期跟进、即将面试和长期未更新的投递。
- 看板卡片直接显示跟进状态，可一键标记完成。
- 面试记录与复盘管理。
- **AI 面试助手**：生成面试问题、总结复盘、建议下一步跟进；没有 API Key 时自动使用本地规则。
- 求职数据统计：阶段分布、城市分布、投递来源和 Offer 转化率。
- 按关键词和求职阶段搜索、筛选记录，投递列表支持分页并显示下一步。
- 导出 CSV 备份，导出 `.ics` 日历把面试和跟进提醒导入手机日历。

## API 摘要

后端默认监听 `http://localhost:8080`。除健康检查、注册和接口文档外，所有接口都需要 HTTP Basic 认证。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/health` | 健康检查 |
| POST | `/api/auth/register` | 注册；用户名或邮箱重复返回 409 |
| GET | `/api/auth/me` | 当前登录用户 |
| GET | `/api/applications` | 分页查询；支持 `page`、`size`、`keyword`、`status`、`sort` |
| POST | `/api/applications` | 新增投递 |
| GET/PUT/DELETE | `/api/applications/{id}` | 查询、修改、删除投递 |
| GET/POST | `/api/applications/{id}/interviews` | 查询、新增面试复盘 |
| PUT/DELETE | `/api/applications/{id}/interviews/{interviewId}` | 修改、删除面试复盘 |
| GET | `/api/interviews` | 当前用户的全部面试（含公司/岗位），用于今日工作台 |
| GET | `/api/dashboard` | 当前用户的阶段统计与 Offer 转化率 |
| GET | `/api/calendar` | 导出当前用户的跟进提醒与面试日历（`.ics`） |
| POST | `/api/ai/applications/{id}/interview-questions` | 生成面试准备问题 |
| POST | `/api/ai/applications/{id}/review-summary` | 总结面试复盘 |
| POST | `/api/ai/applications/{id}/follow-up` | 生成下一步跟进建议 |

投递对象新增可选的 `nextAction` 和 `nextActionAt`（`yyyy-MM-dd`）字段，用于跟进提醒。

分页响应固定为 `content / number / size / totalElements / totalPages / first / last`，`size` 最大 100。参数错误、非法枚举、畸形 JSON 和唯一键冲突分别返回结构化的 400 与 409 响应。

## 技术栈

- 前端：Vue 3、TypeScript、Vite
- 后端：Java 17、Spring Boot 3.3.4、Spring Security、Spring Data JPA
- AI：Java `HttpClient` + OpenAI 兼容接口；无 Key 时自动切换本地规则
- 数据库：内置 H2 文件数据库（零配置本地模式）；MySQL 8 + Flyway（可选）；自动化测试使用 H2
- 测试：JUnit 5、MockMvc、Spring Boot Test；前端纯函数使用 Node.js 内置测试运行器

## 架构

```mermaid
flowchart LR
  B[浏览器<br/>Vue 3 + TypeScript] -->|JSON / Basic Auth| S[Spring Security]
  S --> C[REST Controllers]
  C --> V[Domain Services]
  V --> J[Spring Data JPA]
  J --> M[(MySQL 8)]
  J -. 本地模式 .-> H[(H2 file)]
  V --> I[.ics 日历导出]
  V --> AI[AI Service]
  AI --> R[OpenAI-compatible API]
  AI -. 无 Key .-> L[Local rules]
```

- 单体分层架构，前后端都在这个仓库中；本地模式把前端打包进 jar，生产/容器模式使用 MySQL。
- 完整分层、ERD、关键流程和技术取舍见 [架构说明](docs/ARCHITECTURE.md)。
- 后端 36 个测试（集成 + 单元）、前端 13 个纯函数测试；GitHub Actions 会分别执行测试、前端构建和 Docker 镜像构建。

## 环境要求

- 日常使用：Java 17。
- 首次构建（或修改源码后重建）：Maven 3.9+、Node.js 24+ 和 npm。
- 可选：MySQL 8，仅在需要使用 MySQL + Flyway 的模式时安装。

## 项目状态

项目提供两种本地运行方式：默认是**内置 H2 文件数据库的单服务模式**，不需要安装或启动 MySQL；也可以切换到 MySQL + Flyway 的开发/部署模式。目前没有在线体验地址。

## 最快启动（推荐，无需 MySQL）

1. 双击项目根目录的 `start-offerflow.cmd`。
2. 首次运行会自动安装前端依赖、构建页面并把前端打进后端 jar（约 1 分钟）；之后启动通常只需十几秒。
3. 浏览器打开 <http://127.0.0.1:8080/>，注册账号即可使用。
4. 停止：双击 `stop-offerflow.cmd`。

这个模式的特点：

- 使用内置 H2 文件数据库，数据保存在 `backend/data/offerflow.mv.db`，重启电脑或重启服务都不会丢失。
- 不需要配置 `DB_URL` / 数据库密码，不需要两个终端窗口，也不需要单独启动 MySQL。
- 前端页面和后端 API 由同一个 `java -jar` 进程提供，访问地址只有一个。
- 修改源码后运行 `start-offerflow.cmd -Rebuild` 重新构建；端口冲突时使用 `start-offerflow.cmd -Port 8081`。
- 运行日志在 `work/offerflow-backend.log`。跳过浏览器自动打开可加 `-NoBrowser`。
- 重置本地数据：先停止 OfferFlow，再删除 `backend/data/` 目录（不可恢复）。
- 该模式是本地单用户模式；需要 MySQL + Flyway 时使用下一节的方式。

## Docker 部署（展示/服务器）

项目提供 `Dockerfile` 和 `docker-compose.yml`，一条命令启动 MySQL 8 + 应用（前端已打进镜像）。

1. 复制环境模板并修改密码：

   ```powershell
   Copy-Item .env.example .env
   # 编辑 .env，替换 DB_PASSWORD 和 MYSQL_ROOT_PASSWORD
   ```

2. 构建并启动：

   ```powershell
   docker compose up --build -d
   ```

3. 浏览器打开 <http://localhost:8080/>。MySQL 暴露在本机 `3307`，避免和本机 3306 冲突。

4. 停止：

   ```powershell
   docker compose down
   docker compose down -v   # 同时删除数据库卷
   ```

镜像采用多阶段构建：Node 构建前端、Maven 打包 jar、JRE 运行；启动时 Flyway 自动创建/迁移 MySQL 表。Docker 模式适合展示部署能力，日常本地使用仍推荐 `start-offerflow.cmd`。如果需要在线 AI，把 `AI_API_KEY` 等变量写进 `.env` 即可；留空则使用本地规则。

## AI 面试助手

AI 模块有三个入口：

- 面试复盘弹窗：**生成面试问题**、**总结复盘**。
- 编辑投递：**建议下一步**，自动填入下一步行动和提醒日期。

默认不需要 API Key：没有配置时使用确定性的本地规则生成，界面会显示“本地规则”。配置 OpenAI 兼容接口后自动切换为在线模型，界面显示“在线 AI”。

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `AI_PROVIDER` | `auto` | `auto` 有 Key 时走在线；`mock` 强制本地 |
| `AI_API_KEY` | 空 | 为空时本地规则，不会请求外部服务 |
| `AI_BASE_URL` | `https://api.openai.com/v1` | OpenAI、DeepSeek 或兼容网关的 base URL |
| `AI_MODEL` | `gpt-4o-mini` | 模型名，按服务商填写 |
| `AI_TIMEOUT_SECONDS` | `20` | 在线调用超时，失败自动回退本地 |
| `AI_RATE_LIMIT_PER_MINUTE` | `10` | 每用户每分钟 AI 调用上限（单实例内存） |

示例（DeepSeek）：

```powershell
$env:AI_API_KEY="你的 Key"
$env:AI_BASE_URL="https://api.deepseek.com"
$env:AI_MODEL="deepseek-chat"
```

**隐私说明**：只有配置了 `AI_API_KEY` 时，公司、岗位、备注和面试复盘内容才会发送给所配置的模型服务；本地规则模式不会发起外部请求。API Key 只保存在后端环境变量中，不会进入前端代码或浏览器。在线调用失败、超时或返回非 JSON 时会自动回退本地规则，不影响主流程。

## 使用 MySQL（可选）

需要体验 MySQL 8、Flyway 迁移或多实例部署时使用本节。内置 H2 模式与 MySQL 模式的数据互相独立，不会自动迁移。

### 1. 初始化数据库

1. 按 [backend/database/01-create-local-database.sql](backend/database/01-create-local-database.sql) 的模板准备本机 MySQL 数据库和专用账号。将示例密码替换为本机强密码；不要把真实密码保存到项目文件。
2. 后端读取 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`。未设置时，连接地址默认指向本机 `offerflow`、用户名默认是 `offerflow_app`、密码为空。Hibernate 使用 `validate`，Flyway 会在启动时记录并执行尚未应用的迁移。
3. 启动前必须核对 JDBC URL 和账号。不要对含有需保留数据的库运行迁移；隔离演示/验证应使用单独数据库和仅授权该库的账号。

### 2. 日常启动（MySQL 模式）

首次克隆后，先在第二个 PowerShell 窗口中从项目根目录进入 `frontend/`，安装锁定版本的依赖：

```powershell
Set-Location frontend
npm ci
```

首次运行 Maven 时会按需解析后端依赖。之后每次启动先确认 MySQL 正在运行。在项目根目录打开第一个 PowerShell 窗口启动后端。命令会交互读取数据库目标和密码；密码输入不回显，并在 Maven 结束后清除当前 PowerShell 会话中的变量。Maven 使用项目本地仓库：

```powershell
Set-Location backend
try {
  $env:DB_URL = Read-Host 'Target MySQL JDBC URL'
  $env:DB_USERNAME = Read-Host 'Target MySQL username'
  $targetPath = ($env:DB_URL -split '\?', 2)[0]
  $targetSchema = [regex]::Match($targetPath, '/([^/]+)$').Groups[1].Value
  Write-Host "Database target: $targetPath (user: $env:DB_USERNAME)"
  if (-not $targetSchema -or (Read-Host "Type schema name '$targetSchema' to confirm") -cne $targetSchema) { throw 'Database target not confirmed; backend was not started.' }
  $securePassword = Read-Host 'OfferFlow database password' -AsSecureString
  $env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $securePassword).Password
  mvn `
    "-Dmaven.repo.local=..\work\maven-repository" `
    spring-boot:run
} finally {
  Remove-Item Env:DB_PASSWORD,Env:DB_URL,Env:DB_USERNAME -ErrorAction SilentlyContinue
  Remove-Variable securePassword -ErrorAction SilentlyContinue
  Remove-Variable targetPath -ErrorAction SilentlyContinue
  Remove-Variable targetSchema -ErrorAction SilentlyContinue
}
```

看到 `Tomcat started on port 8080` 后，健康检查地址为 <http://127.0.0.1:8080/api/health>，Swagger 地址为 <http://127.0.0.1:8080/swagger-ui/index.html>。

后端启动并通过健康检查后，在第二个 PowerShell 窗口启动前端：

```powershell
Set-Location frontend
npm run dev -- --host 127.0.0.1 --port 5173
```

浏览器打开 <http://127.0.0.1:5173/>。开发服务器会把同源 `/api` 请求代理到 `http://127.0.0.1:8080`；如需连接其他后端，可在启动前设置 `VITE_API_BASE` 或 `VITE_API_PROXY`。

## 登录与基本使用

登录使用用户名和密码。前端在当前浏览器标签页会话中保存登录凭据，并通过 HTTP Basic 认证向后端发送请求；关闭标签页或退出账号后需要重新登录。未登录时显示的示例数据只用于预览，不会保存到数据库。

登录并显示“已连接真实数据”后，默认进入“今日工作台”，可新增投递、处理到期跟进、查看到期面试和长期未更新记录；再切换到看板、投递记录、面试复盘和数据分析。普通用户操作说明见[新手使用指南](outputs/OfferFlow-新手使用指南.md)。

## CI

`.github/workflows/ci.yml` 在 push / pull request 时执行：

- **后端**：Java 17 + Maven，运行 H2 集成测试。
- **前端**：Node 24，执行 `npm ci`、纯函数测试和生产构建。
- **镜像**：Docker Buildx 构建完整镜像，不推送镜像、不需要服务器密钥。

CI 不依赖 MySQL、数据库凭据或外部服务，Fork 后即可直接运行。

## 验证与数据安全

- 后端测试配置使用 H2，不需要连接本机 MySQL。使用 Java 17 环境，在 `backend/` 执行完整后端测试：

  ```powershell
  cd backend
  mvn `
    "-Dmaven.repo.local=..\work\maven-repository" test
  ```

  当前共 36 项测试，覆盖注册登录、用户隔离、搜索筛选分页、参数校验、统一错误响应、401 不弹浏览器登录框、跟进字段、日历导出、全部面试概览、面试轮次、删除级联、统计聚合、AI 本地回退/远程客户端和按用户限流。

- 前端纯函数测试使用 Node.js 内置测试运行器，无需额外依赖：

  ```powershell
  cd frontend
  npm test
  ```

  当前共 13 项测试，覆盖阶段推进、关键词过滤、分页夹取、状态统计、跟进时间判断、长期未更新判断、即将面试筛选、日期计算、CSV 转义和日期/薪资格式化。

- 测试或演示前确认数据源 URL。不要对 `offerflow` 执行清库、重建或迁移重放操作。
- 内置 H2 模式的数据在 `backend/data/`，重置时先停止服务再删除该目录；MySQL 模式仍按数据库备份流程处理。
- MySQL 模式的前后端开发服务分别在其 PowerShell 窗口按 `Ctrl+C` 停止；内置模式使用 `stop-offerflow.cmd`。
- 前端构建命令为 `npm run build`（先执行 `vue-tsc` 类型检查，再生成生产构建），在 `frontend/` 执行。`start-offerflow.cmd -Rebuild` 会自动完成前端构建和后端打包。

## 已知限制

- 内置 H2 模式是单用户本地模式，不支持多实例同时访问；需要多用户或 MySQL 特性时使用 MySQL 模式。
- 两种模式的数据目录相互独立：从 MySQL 切换到内置模式不会自动导入原有数据，反之亦然。
- 登录凭据保存在当前浏览器标签页会话中；不要在不可信或共用设备上保持登录。
- 未登录的演示模式只把投递变更保存在页面内存中，刷新即恢复示例数据；面试复盘需要连接后端后才能查看和保存。
- 跟进提醒是页面内的队列和 `.ics` 日历导出，不发送系统推送；需要手机提醒时请导入日历。
- 看板和统计分析需要完整数据集，因此前端会按每页 100 条加载全部分页后再在本地分页展示；单次请求的 `size` 上限由后端限制为 100。
- 统计反映当前记录状态，不提供趋势预测或求职成功概率。
- AI 未配置 Key 时是本地规则模板，不是大模型；配置在线模型后，生成内容仍可能不准确，需要自己判断。
- 配置在线 AI 后，相关公司/岗位/备注/面试内容会发送给所配置的模型服务；敏感内容请使用本地模式。
- AI 在线调用按用户做了单实例内存限流（默认 10 次/分钟）；多实例部署时需要换成 Redis 或网关限流。

## 目录

- `frontend/`：Vue 前端
  - `src/App.vue`：页面状态与业务编排
  - `src/components/`：侧栏、顶部栏、看板、记录、统计、弹窗等组件
  - `src/domain.ts`：阶段推进、筛选、分页、统计等纯函数
  - `src/api.ts`：REST 客户端、会话与错误处理
  - `test/`：Node.js 内置测试运行器的前端单元测试
- `backend/`：Spring Boot API、Flyway 数据库迁移、后端测试和内置模式配置
  - `src/main/java/com/offerflow/api/ai/`：AI 面试助手、OpenAI 兼容客户端和本地回退
  - `src/main/resources/application-local.yml`：H2 文件数据库配置
  - `data/`：内置模式数据（运行时生成，不提交）
- `start-offerflow.cmd` / `stop-offerflow.cmd`：一键启动/停止内置模式
- `Dockerfile` / `docker-compose.yml`：MySQL + 单进程应用的容器化部署
- `.github/workflows/ci.yml`：后端测试、前端测试/构建和 Docker 镜像构建
- `docs/ARCHITECTURE.md`：架构、ERD、关键流程和取舍；`docs/screenshots/` 作品集截图
- `outputs/`：项目策划、使用说明和优化报告
- `work/`：本地 Maven/npm 缓存、日志及工具数据，不提交到 Git

## License

[MIT](LICENSE)
