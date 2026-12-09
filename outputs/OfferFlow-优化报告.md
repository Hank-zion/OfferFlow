# OfferFlow 优化报告

- 优化日期：2026-11-18
- 优化范围：`OfferFlow-Harness-Package` 工作区副本（前端、后端、测试、文档）
- 数据库结构：新增 `V2__add_application_follow_up.sql`（跟进字段）；MySQL 模式启动时由 Flyway 应用，内置模式由 Hibernate `ddl-auto: update` 添加

## 1. 优化目标

本轮优化不改变产品定位，重点解决六类问题：

1. **后端性能与健壮性**：统计接口重复查询、分页边界、搜索字段不一致、异常响应不稳定。
2. **前端可维护性**：`App.vue` 单文件承载全部状态和模板，难以定位和复用。
3. **已确认缺陷**：编辑投递时投递日期被覆盖、阶段按钮可重复点击、非 ASCII 用户名无法登录。
4. **体验缺口**：投递列表缺少分页、表单缺少日期和薪资、移动端没有页面导航。
5. **使用门槛**：每次使用都要启动 MySQL、配置数据库环境变量并开两个终端窗口。
6. **实用价值不足**：应用只是记录投递，缺少“今天该跟进什么”的行动队列，也没有日历/备份出口。

## 2. 后端优化

### 2.1 统计接口从 7 次查询降为 1 次

`DashboardController` 原来对六个阶段各执行一次 `countByUserIdAndStatus`，再加一次总数查询。现改为在 `JobApplicationRepository` 中使用一条分组查询：

```java
select application.status as status, count(application) as total
from JobApplication application
where application.userId = :userId
group by application.status
```

`DashboardService` 补齐没有记录的阶段为 0，响应结构与转化率公式保持不变。`(userId, status)` 已有索引，查询可直接利用。

### 2.2 稳定的分页响应

Spring Data 直接序列化 `PageImpl` 会在日志中产生警告，且 JSON 结构不保证跨版本稳定。新增 `PageResponse<T>`，固定输出：

`content / number / size / totalElements / totalPages / first / last`

字段名保持向后兼容，前端和原测试无需改写。同步将默认排序改为 `updatedAt DESC, id DESC`，避免多条记录 `updatedAt` 相同时分页结果抖动。

### 2.3 搜索行为统一

后端关键词搜索原来只匹配公司和岗位，而页面文案和前端过滤还包含城市、来源。现统一为四个字段，并对 `%`、`_` 和反斜杠做 LIKE 转义，避免用户输入 `%` 时意外匹配全部记录。

### 2.4 分页参数上限

`application.yml` 增加：

```yaml
spring.data.web.pageable.max-page-size: 100
```

客户端请求 `?size=100000` 会被夹取为 100，防止单次请求把整表读入内存。前端也按 100 条/页加载。

### 2.5 统一错误响应

`ApiExceptionHandler` 新增：

| 异常 | 响应 |
| --- | --- |
| `HttpMessageNotReadableException` | 400，`Malformed request body` |
| `MethodArgumentTypeMismatchException` | 400，指出非法参数名 |
| `DataIntegrityViolationException` | 409，`Request conflicts with existing data` |

注册接口额外捕获唯一索引竞争，两个并发注册同名账号时返回 409 而不是 500。错误体统一为 `timestamp / status / message / path`，校验错误附带 `details`。

### 2.6 其他后端改进

- 用户注册时去除用户名和邮箱首尾空格。
- 删除投递时显式删除关联面试记录，不依赖 MySQL 的 `ON DELETE CASCADE`，H2 与 MySQL 行为一致。
- 服务层补充 `@Transactional` / `@Transactional(readOnly = true)`，明确事务边界。
- CORS 允许来源改为配置项 `app.cors.allowed-origins`（环境变量 `CORS_ALLOWED_ORIGINS`），默认仍是本地 5173。
- 开启 HTTP 压缩。
- 清理未使用的 repository 方法和 `UserService.requireUser`。

## 3. 前端优化

### 3.1 结构拆分

原来 32 KB 的 `App.vue` 同时包含演示数据、API 请求、全部状态、四个页面和四类弹窗，模板大量单行压缩。现在拆为：

```text
src/
├── App.vue                  # 状态与业务编排
├── api.ts                   # REST 客户端、会话、错误解析
├── domain.ts                # 阶段、筛选、分页、统计等纯函数
├── types.ts                 # 领域类型
├── demo.ts                  # 演示数据
├── style.css                # 分区组织的样式
├── components/
│   ├── AppSidebar.vue       # 桌面侧栏 / 移动端顶部导航
│   ├── AppTopbar.vue
│   ├── MetricCards.vue
│   ├── ActionStrip.vue
│   ├── SearchFilter.vue
│   ├── BoardView.vue
│   ├── ApplicationsView.vue # 列表与分页
│   ├── InterviewsView.vue
│   ├── AnalyticsView.vue
│   ├── ApplicationFormModal.vue
│   ├── AuthModal.vue
│   ├── InterviewModal.vue
│   ├── ConfirmDialog.vue
│   └── BaseModal.vue        # 遮罩、Esc 关闭、滚动锁定、焦点入口
└── test/domain.test.ts      # 纯函数单元测试
```

纯函数集中在 `domain.ts`，使阶段推进、筛选、分页、统计可以脱离组件测试。

### 3.2 修复投递日期被覆盖

原逻辑在保存编辑时把 `appliedAt` 固定写成当天：

```ts
const local = { ...form.value, appliedAt: new Date().toISOString().slice(0, 10) }
```

新增/编辑弹窗现在包含“投递日期”字段，新增默认今天，编辑保留原值。同时修复 `toISOString()` 在 UTC+8 凌晨可能得到前一天的问题，改为本地日期函数 `todayIso()`。

### 3.3 表单补齐薪资与日期

- 新增“投递日期”“薪资下限/薪资上限”。
- 薪资填写非负数字，下限不能大于上限；空值提交 `null`。
- 看板卡片显示薪资范围，列表与弹窗显示投递日期。

### 3.4 记录列表分页

`ApplicationsView` 使用 `paginate` 纯函数实现客户端分页：

- 默认每页 10 条，可切换 20 / 50 条。
- 搜索或筛选变化时回到第 1 页。
- 数据减少时自动夹取当前页，避免停在空页。
- 页脚显示总条数、当前范围和页码窗口。

因为看板和统计需要完整数据，前端仍按 100 条/页拉取全部记录再本地分页；这样切换页面无需再次请求。

### 3.5 交互与可访问性

- 所有弹窗支持 `Esc` 关闭、点击遮罩关闭、打开时锁定页面滚动；嵌套确认框只关闭最上层。
- 确认删除从 `window.confirm` 改为统一确认弹窗，面试复盘删除风格与投递一致。
- 弹窗增加 `role="dialog"`、`aria-modal`、`aria-labelledby`；表格增加列角色；筛选按钮增加 `aria-pressed`。
- 保存、删除、阶段推进期间禁用相关按钮，防止重复提交。阶段推进期间锁定该卡片，避免连续点击只前进一格。
- 移动端（≤580px）原来直接隐藏侧栏且没有替代入口，现在改为顶部横向导航，四个页面都可访问。
- 登录凭据的 Basic 认证头改为 UTF-8 编码，支持中文用户名；旧版本 `sessionStorage` 键会自动迁移。
- API 错误响应解析为可读消息；登录/注册按 401 / 409 / 400 / 网络错误给出具体中文提示。
- 未认证的 API 请求返回 JSON 401 且不再发送 `WWW-Authenticate`，浏览器不会弹出原生 Basic 登录框；前端收到 401 后自动清理失效会话。

### 3.6 清理

- 删除 Vite 模板残留：`HelloWorld.vue`、`icons.svg`、`vite.svg`、`vue.svg`、`hero.png`。
- 移除重复和相互覆盖的 CSS 规则，按布局、看板、表格、弹窗、响应式分区。
- `index.html` 改为中文语言声明、项目标题和描述。

### 3.7 零配置本地启动（本轮追加）

针对“每次都要启动数据库、配置环境变量、开两个终端”的使用门槛，新增内置运行模式：

- `application-local.yml` 使用 H2 文件数据库 `backend/data/offerflow.mv.db`，关闭 Flyway，由 Hibernate `ddl-auto: update` 建表；无需 MySQL 服务。
- H2 依赖从 test scope 调整为 runtime，测试仍使用 H2。
- Maven `with-frontend` profile 在打包时把 `frontend/dist` 复制到 jar 的 `static/`，Spring Boot 同时提供页面和 API。
- `SecurityConfig` 放行 `/`、`/index.html`、`/assets/**`、`/favicon.svg` 和 `/error`，API 仍需要 Basic 认证。
- 前端默认 API 改为同源 `/api`；Vite 的开发/预览服务器通过 proxy 转发到 8080，不再依赖 CORS 或硬编码地址。
- 新增 `start-offerflow.cmd` / `stop-offerflow.cmd` 和对应 PowerShell 脚本：首次自动安装依赖、构建前端、打包 jar；之后直接启动 jar。数据、日志和 PID 都放在可预期的位置。
- 脚本兼容 PowerShell 5.1 在环境变量大小写重复时 `Start-Process` 报错的问题，并在启动后用端口监听 PID 记录真实服务进程，保证停止操作可靠。

### 3.8 界面视觉与布局（本轮追加）

- 新增 `.content-inner` 容器，把内容最大宽度限制为 1520px 并居中；在 2559px 这类超宽屏上不再把六列看板拉伸到整屏。
- 指标卡改为带彩色图标、装饰光晕和悬停浮起的卡片；Offer 转化率的百分号单独弱化。
- 侧栏改为深蓝渐变，加入品牌副标题、图标底座和带状态点的用户卡片；导航项增加悬停/选中反馈。
- 顶部连接状态改为彩色胶囊；页面标题区增加分隔线。
- 搜索/筛选工具栏改为白色圆角卡片，筛选按钮增加悬停和选中状态。
- 看板列增加状态色顶部描边，卡片增加状态色左边框、悬停阴影、两行备注截断和更清晰的底部操作区。
- 增加页面底栏，显示数据保存状态（已保存 / 演示模式 / 等待连接）。
- 移动端看板改为 84vw 单列宽 + 横向滚动吸附；筛选项换行展示，避免“已拒绝”被横向裁掉。
- 整体背景增加极浅的蓝紫径向渐变，保持原有信息层级不变。

### 3.9 实用功能：跟进队列、日历与 CSV（本轮追加）

原来的“今日行动”只是按阶段计数（待投递/面试中/Offer），不能回答“今天该做什么”。本轮改为真正的行动队列：

- 投递新增 `nextAction`（下一步行动）和 `nextActionAt`（提醒日期）字段。
- 新增/编辑表单支持填写两步行动和提醒日期，并提供“今天 / 3 天后 / 一周后 / 清除”快捷按钮。
- 看板顶部改为真实统计：已逾期、今天跟进、未来 7 天；点击后打开对应队列。
- 跟进弹窗列出公司、岗位、行动、日期，可直接“标记完成”或“编辑”。
- 看板卡片显示带颜色的跟进条（逾期红、今天橙、7 天内蓝），可一键完成；投递列表新增“下一步”列。
- 演示数据也带有相对今天生成的跟进任务，打开页面即可体验队列。
- 后端新增 `V2__add_application_follow_up.sql`；`CalendarService` 生成 `.ics`：
  - 有提醒日期的投递导出为全天事件；
  - 有面试时间的记录导出为 1 小时日程；
  - 只包含当前登录用户的数据。
- 数据分析页新增“导出与提醒”卡片：导出 CSV（UTF-8 BOM，Excel 可直接打开）和导出 `.ics` 日历（可导入手机日历）。
- 前端新增纯函数与测试：逾期/今天/7 天内判定、排序、计数、日期加减、CSV 引号转义。

### 3.10 今日工作台（本轮追加）

默认首页从“求职看板”改为“今日工作台”，集中回答“现在该做什么”：

- **今天要做**：所有逾期或今天到期的下一步行动，可直接完成或编辑；没有到期任务时提示未来 7 天安排。
- **即将面试**：汇总当前用户所有面试记录，按时间排序，显示日期、时间、公司、岗位和轮次，可直接进入复盘。
- **长期未更新**：筛出处于已投递/笔试/面试中且 14 天没有更新的投递，显示停滞天数，点击即可编辑。
- 新增 `GET /api/interviews` 返回当前用户全部面试及公司/岗位信息；新增 `InterviewOverviewService` 和对应测试。
- 侧栏新增“今日”入口（默认选中），移动端顶部导航同步为五项。
- 演示模式准备了相对今天生成的示例跟进和面试，打开即可看到工作台效果。
- 前端新增 `staleDays`、`staleApplications`、`upcomingInterviews` 等纯函数及测试。

### 3.11 工程化与作品集材料（本轮追加）

- 新增多阶段 `Dockerfile`：Node 构建前端 → Maven 打包内嵌前端 → JRE 运行；运行时使用非 root 用户并带健康检查。
- 新增 `docker-compose.yml`：MySQL 8.0 + 应用，Flyway 自动迁移；MySQL 映射到主机 3307 避免与本机 3306 冲突。
- 新增 `.dockerignore` 和根目录 `.env.example`，避免依赖、构建产物和密码进入镜像。
- 新增 `.github/workflows/ci.yml`：后端测试、前端测试/构建、Docker 镜像构建三段式 CI，不依赖数据库或密钥。
- 新增 `docs/ARCHITECTURE.md`：分层架构、Mermaid 系统图、ERD、关键流程、部署形态、测试策略和取舍。
- 新增 `docs/screenshots/`：今日工作台、看板、数据分析、投递表单、AI 面试助手五张作品集截图。
- 新增 MIT `LICENSE`，补齐开源作品集的基本文件。
- README 增加项目预览、架构图、Docker 部署和 CI 说明。

### 3.12 AI 面试助手（本轮追加）

- 新增 `backend/.../ai/`：`AiController`、`AiService`、`AiClient`、`OpenAiClient`、`AiProperties`。
- 三个能力：生成面试问题、总结面试复盘、生成下一步跟进建议。
- 双通道设计：配置 `AI_API_KEY` 后调用 OpenAI 兼容 `/chat/completions`；没有 Key、超时、非 2xx 或 JSON 解析失败时，自动回退到确定性本地规则，接口始终可用。
- 在线结果要求严格 JSON，服务端解析并做字段校验，不把模型返回的任意 HTML/Markdown 直接渲染。
- 前端在面试复盘弹窗增加“AI 面试助手”，在编辑投递时增加“建议下一步”，结果可一键填入面试问题/跟进字段。
- AI Key 只存在后端环境变量，前端只调用自己的 `/api/ai/...`；默认不发起外部请求。
- 新增按用户滑动窗口限流（默认 10 次/分钟），超限返回 429，避免在线 Key 被单个账号刷爆。
- 新增 5 个后端测试，覆盖本地回退、复盘总结、跨用户隔离、OpenAI 兼容客户端、按用户限流和 429 响应。

## 4. 测试与验证

### 4.1 后端

```powershell
cd backend
mvn -o "-Dmaven.repo.local=..\work\maven-repository" test
```

结果：`Tests run: 36, Failures: 0, Errors: 0`。

新增覆盖：

- 仪表盘分组统计的正确性（既有用例）。
- 关键词匹配城市和来源。
- LIKE 通配符转义（搜索 `%` 只匹配包含 `%` 的记录）。
- `size=1000` 被夹取为 100。
- 非法阶段筛选参数返回结构化 400。
- 畸形 JSON 返回 `Malformed request body`。
- 删除投递时级联删除面试记录。
- 中文用户名使用 UTF-8 Basic 认证成功。
- 未认证请求返回 JSON 401，且不再携带 `WWW-Authenticate`，避免浏览器弹出原生登录框。
- 跟进字段（`nextAction` / `nextActionAt`）可写入并返回。
- `.ics` 日历只导出当前用户的跟进和面试事件，其他用户的数据不会出现。
- 全部面试接口返回公司/岗位，并且只包含当前用户的数据。
- AI 面试问题、跟进建议在无 Key 时返回 `mode=local`，并包含非空结果。
- AI 复盘总结可基于已有面试记录生成，跨用户访问返回 404。

### 4.2 前端单元测试

```powershell
cd frontend
npm test
```

结果：13 项通过，0 失败。覆盖阶段推进、四字段过滤、分页夹取、页码窗口、状态统计、转化率、本地日期、薪资格式化、跟进时间判断、日期加减、CSV 转义、长期未更新和即将面试筛选。

### 4.3 前端构建

```powershell
cd frontend
npm run build
```

`vue-tsc` 类型检查通过，Vite 生产构建成功。

### 4.4 浏览器端验证

使用本机 Chrome + Playwright（临时验证脚本，未加入项目依赖）完成两组验证：

1. **演示模式 21 项检查**：新建、编辑、日期保留、删除确认取消/确认、分页翻页、弹窗 Esc、面试弹窗提示、登录/注册切换、统计更新。
2. **真实前后端 19 项检查**（后端使用 H2 内存库启动）：
   - 注册、自动登录、刷新后恢复会话；
   - 创建记录、刷新后仍存在；
   - 编辑后投递日期保持 `2026-01-02`；
   - 连续推进阶段到“面试中”；
   - 面试复盘新增、编辑、删除；
   - 删除投递后统计归零；
   - 退出后回到演示模式；
   - 第二个账号看不到第一个账号的数据。

3. **跟进/导出 10 项检查**（内置模式，真实 H2）：
   - 创建带“今天”提醒的投递，卡片和“今天跟进”计数正确；
   - 打开跟进队列并标记完成，卡片徽标和计数更新；
   - 编辑为 2 天后提醒，卡片显示“2 天后”；
   - 导出 `.ics` 并检查其中包含跟进事件；
   - 导出 CSV 并检查公司名和“下一步行动”表头；
   - 刷新后提醒仍然存在。

4. **今日工作台 5 项检查**（内置模式，真实 H2）：
   - 登录后默认进入“今日工作台”；
   - 创建今天到期的跟进后出现在“今天要做”；
   - 添加未来面试后出现在“即将面试”；
   - 点击“完成”后任务从工作台消失；
   - 无控制台错误。

四组浏览器验证均无 `pageerror` 或 console error。

### 4.5 内置模式打包验证

```powershell
cd frontend
npm test
npm run build
cd ..\backend
mvn -DskipTests clean package -Pwith-frontend
```

随后用 `start-offerflow.cmd -NoBrowser` 启动打包后的单进程应用，验证：

- `http://127.0.0.1:8080/` 返回内置页面，标题为“OfferFlow · 求职进度管理”；
- 注册、登录、创建投递、刷新后数据仍在，投递日期和薪资正常显示；
- `stop-offerflow.cmd` 能停止由端口监听 PID 记录的服务；
- 停止后重新启动，使用同一账号登录，之前创建的记录仍然存在（H2 文件数据库持久化）；
- Vite 开发服务器 `/api` 代理返回 200；
- 打包后的界面在 1750px、2559px 和 390px 宽度下分别截图检查，超宽屏内容居中、移动端筛选完整显示，21 项演示模式交互检查全部通过且无控制台错误；
- 今日工作台 5 项真实数据检查通过；
- 验证使用的测试账号已从本地数据库清理。

### 4.6 Docker 与 CI 验证

- `docker compose config` 解析通过。
- `docker build -t offerflow:ci .` 构建成功，镜像约 384 MB（多阶段：Node → Maven → JRE）。
- 以 `SPRING_PROFILES_ACTIVE=local` 运行镜像，`/api/health` 返回 200，首页正常返回。
- 使用构建镜像 + `mysql:8.0` 启动 Compose 栈，应用健康，Flyway 自动执行 V1/V2，Hibernate `validate` 通过；通过浏览器注册并成功写入一条记录。
- CI 工作流已配置为后端测试、前端测试/构建、Docker 镜像构建三段；Docker Hub 拉取在本次网络环境下出现过一次 TLS 超时，代码本身无需改动。

### 4.7 AI 助手验证

- 后端 5 个新增测试通过，覆盖无 Key 本地回退、复盘总结、跨用户隔离、远程客户端、按用户限流和 429 响应。
- 浏览器 6 项检查通过：AI 工具栏可见、生成至少 5 个问题、显示“本地规则”、一键填入面试问题、保存复盘、生成复盘总结；无控制台错误。
- 编辑投递时“建议下一步”能自动填入下一步行动和提醒日期。
- 未配置 Key 的测试环境没有发起外部 AI 请求。

## 5. 兼容性与注意事项

- **API 兼容**：分页字段名、统计字段名和错误体字段保持原有命名；新增 `first` / `last`、`nextAction` / `nextActionAt` 字段，`GET /api/interviews`，以及 `/api/ai/applications/{id}/...` 三个 AI 接口。
- **行为变化**：
  - 列表默认排序增加 `id DESC` 作为第二排序键，仅影响并列时间戳的稳定顺序。
  - `?size` 超过 100 会被夹取为 100。
  - 注册时用户名和邮箱会去掉首尾空格。
  - 前端默认 API 改为同源 `/api`，开发服务器通过 proxy 转发。
  - 默认首页由“求职看板”改为“今日工作台”。
- **数据库**：新增 `V2__add_application_follow_up.sql`，MySQL 模式启动时由 Flyway 添加跟进字段和索引；内置模式关闭 Flyway，由 Hibernate `ddl-auto: update` 添加。
- **本地模式**：H2 文件为单用户模式，与 MySQL 数据互相独立；删除 `backend/data/` 会清空内置模式数据。
- **演示模式**：投递的增删改仍只存在页面内存；面试复盘需要连接后端，界面已明确提示。
- **密码存储**：仍为 HTTP Basic + `sessionStorage`，适合本地演示；生产部署建议改用短期令牌并启用 HTTPS。

## 6. 后续建议

1. 将浏览器端验证脚本纳入 CI（Playwright 独立依赖），锁定注册→投递→复盘→删除的关键路径。
2. 当单用户记录达到数千条时，把“投递记录”改为服务端分页，减少首屏加载量。
3. 引入短期令牌（JWT 或服务端 Session）替代明文 Basic 凭据，并补充登录限流。
4. 多端同时编辑场景可加入乐观锁（`@Version`），避免后写覆盖先写。
5. 为统计接口增加 `EXPLAIN` 基线和缓存策略，在数据量增长后评估。
