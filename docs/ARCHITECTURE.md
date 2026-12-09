# OfferFlow 架构说明

## 1. 目标与约束

OfferFlow 是一个面向个人求职者的求职进度管理系统。设计目标：

- 单用户、低运维成本：本地打开就能用，不要求先安装 MySQL。
- 数据可迁移：标准 MySQL 部署仍是正式路径，本地模式使用 H2 文件库。
- 前端与后端可独立开发，也可以打包成一个 jar 交付。
- 所有业务数据按登录用户隔离。

约束：

- 当前是单体应用，不引入微服务、消息队列等超出个人项目收益的组件。
- 认证使用 HTTP Basic，适合本地/演示；生产化路线见第 8 节。
- 本地模式是单实例；需要多实例时使用 MySQL 模式。

## 2. 系统上下文

```mermaid
flowchart LR
  U[求职者] -->|浏览器| FE[Vue 3 + TypeScript]
  FE -->|JSON / Basic Auth| SEC[Spring Security]
  SEC --> API[REST Controllers]
  API --> SVC[Domain Services]
  SVC --> JPA[Spring Data JPA]
  JPA --> MYSQL[(MySQL 8)]
  JPA -. 本地模式 .-> H2[(H2 file)]
  SVC --> ICS[Calendar .ics 导出]
  SVC --> AI[AI Service]
  AI --> LLM[OpenAI-compatible API]
  AI -. 无 Key/失败 .-> LOCAL[Local rules]
```

## 3. 后端分层

| 层 | 位置 | 职责 |
| --- | --- | --- |
| 入口/安全 | `auth/`、`SecurityConfig` | 注册、认证、CORS、401 JSON 响应 |
| AI | `ai/` | 面试问题、复盘总结、跟进建议；本地规则/在线模型双通道 |
| API | `application/`、`interview/`、`dashboard/`、`calendar/` | 参数校验、分页、DTO 映射 |
| 领域服务 | `*Service` | 用户隔离、阶段和提醒规则、统计聚合 |
| 持久化 | `*Repository` | Spring Data JPA、Specification、分组统计 |
| 基础设施 | Flyway、H2/MySQL、`PageResponse` | 迁移、连接、统一分页响应 |

关键设计：

- **用户隔离**：所有查询先带 `user_id`，跨用户资源统一返回 404，避免泄露资源是否存在。
- **统计聚合**：仪表盘用一条 `GROUP BY status` 查询，而不是每个阶段一次 count。
- **分页稳定**：默认排序 `updatedAt DESC, id DESC`，避免时间相同导致翻页抖动。
- **删除级联**：删除投递时显式删除关联面试，不依赖数据库方言。
- **日历导出**：服务端生成 RFC 5545 格式，只导出当前用户的事件。

## 4. 数据模型

```mermaid
erDiagram
  USERS ||--o{ APPLICATIONS : owns
  APPLICATIONS ||--o{ INTERVIEWS : has

  USERS {
    bigint id PK
    varchar username UK
    varchar email UK
    varchar password_hash
    datetime created_at
    datetime updated_at
  }

  APPLICATIONS {
    bigint id PK
    bigint user_id FK
    varchar company
    varchar position
    varchar city
    varchar source
    varchar status
    date applied_at
    int salary_min
    int salary_max
    varchar note
    varchar next_action
    date next_action_at
    datetime created_at
    datetime updated_at
  }

  INTERVIEWS {
    bigint id PK
    bigint application_id FK
    int round_number
    datetime interviewed_at
    varchar result
    text questions
    text reflection
    datetime created_at
    datetime updated_at
  }
```

`next_action` / `next_action_at` 由 Flyway `V2__add_application_follow_up.sql` 添加；本地 H2 由 Hibernate `ddl-auto: update` 添加。

## 5. 关键流程

### 登录与会话

1. 浏览器向 `/api/auth/register` 或 `/api/auth/me` 发请求。
2. Spring Security 做 Basic 认证，成功后把 `CurrentUser` 注入控制器。
3. 前端把认证头保存在当前标签页的 `sessionStorage`，刷新时尝试恢复。
4. 401 返回 JSON，不返回 `WWW-Authenticate`，避免浏览器弹出原生登录框。

### 跟进提醒

1. 创建/编辑投递时写入 `next_action` 与 `next_action_at`。
2. 前端用日期差计算逾期、今天、7 天内三类。
3. “今日工作台”和看板顶部展示队列；完成后清空字段。
4. 导出 `.ics` 时，服务端把提醒转为全天事件、面试转为 1 小时日程。

### AI 面试助手

1. 前端在面试弹窗或投递编辑弹窗调用 `/api/ai/applications/{id}/...`。
2. 后端先按当前用户加载投递和面试记录，跨用户返回 404。
3. 配置了 `AI_API_KEY` 时，`OpenAiClient` 调用 OpenAI 兼容的 `/chat/completions`，要求返回严格 JSON。
4. 解析失败、超时、非 2xx 或返回空内容时，自动回退到确定性本地规则，并返回 `mode=local`。
5. 没有 Key 时不发起任何外部请求，直接使用本地规则，所以本地/演示环境开箱可用。

AI 只拿到业务字段（公司、岗位、备注、面试问题/复盘），不会拿到密码或认证头。在线模式下这些字段会发送给所配置的模型服务，README 已说明隐私边界。

### 分页

- 前端按每页 100 条拉取全部记录，用于看板/统计和本地分页。
- 后端把 `size` 限制在 100，避免单请求拖垮数据库。
- 记录量达到数千条后应改为服务端分页；这是明确的演进点。

## 6. 部署形态

| 形态 | 适用场景 | 组成 |
| --- | --- | --- |
| 本地一键模式 | 个人日常使用、演示 | 单个 jar + H2 文件库 |
| Docker Compose | 展示部署能力、团队/服务器 | app 容器 + MySQL 8 容器 |
| 传统 MySQL 模式 | 已有 MySQL/生产试运行 | 后端 + 前端开发服务器 + MySQL |

Docker Compose 会启动 MySQL、执行 Flyway V1/V2，再启动内嵌前端的 Spring Boot 应用。

## 7. 测试策略

- 后端：JUnit 5 + MockMvc + H2，覆盖认证、用户隔离、分页、搜索、错误响应、跟进、日历、统计和 AI 本地回退/远程客户端。
- 前端：Node.js 内置测试运行器测试纯函数（阶段、过滤、分页、日期、CSV、跟进/停滞）。
- 手工/浏览器：演示模式回归、真实 H2 联调、打包后的单进程验证。
- CI：GitHub Actions 分别执行后端测试、前端测试/构建和 Docker 镜像构建。

## 8. 取舍与后续

| 决策 | 现在 | 后续 |
| --- | --- | --- |
| 认证 | HTTP Basic（本地/演示） | JWT + Refresh Token、限流、密码重置 |
| AI | 无 Key 本地规则；有 Key 在线模型；单实例内存限流 | 提示词版本化、共享限流/配额、内容审核 |
| 提醒 | 页面队列 + `.ics` 导出 | Spring Scheduler + 邮件/站内通知，失败重试与幂等 |
| 历史 | 只保存当前阶段和 `updatedAt` | 阶段事件表、停留时长、响应率漏斗 |
| 分页 | 客户端分页 | 数据量增长后改服务端分页 |
| 部署 | 本地 jar / Docker Compose | 云主机/托管平台 + HTTPS + 监控 |

这些取舍不是“没做”，而是按个人项目收益排序后刻意留下的演进点。
