# OfferFlow 使用说明

## 1. 项目简介

OfferFlow 是一个面向高校求职者的求职进度管理平台，用于记录岗位投递、跟踪招聘阶段、整理面试复盘，并查看求职数据统计。

项目由两部分组成：

- `frontend`：Vue 3 + TypeScript 前端页面
- `backend`：Spring Boot REST API；默认使用内置 H2 文件数据库，也可切换 MySQL

## 2. 环境要求

- Windows 10/11
- Java 17（日常使用）
- 首次构建或修改源码后重建：Maven 3.9+、Node.js 24+ 和 npm
- 可选：MySQL 8（仅在 MySQL 模式需要）
- 推荐浏览器：Chrome 或 Edge

## 3. 第一次使用

### 3.1 一键启动（推荐，无需 MySQL）

1. 双击项目根目录的 `start-offerflow.cmd`。
2. 首次运行会自动构建前端并打包后端，约 1 分钟；之后启动通常十几秒。
3. 浏览器打开 http://127.0.0.1:8080/ 。
4. 注册账号后即可使用。数据保存在 `backend/data/offerflow.mv.db`，重启不会丢失。
5. 停止时双击 `stop-offerflow.cmd`。

补充说明：

- 不需要安装或启动 MySQL，也不需要设置数据库密码。
- 端口冲突时运行 `start-offerflow.cmd -Port 8081`，访问 http://127.0.0.1:8081/ 。
- 修改源码后运行 `start-offerflow.cmd -Rebuild`。
- 重置数据：先停止，再删除 `backend/data/` 目录。

### 3.2 可选：初始化 MySQL

如果只需要日常使用，可以跳过本节。以下步骤仅在需要 MySQL 8 + Flyway 时执行。

确保 MySQL 客户端可从 PowerShell 的 `PATH` 调用，然后打开 PowerShell 登录 MySQL：

```powershell
mysql -u root -p
```

输入 root 密码后，执行下面的 SQL。请把密码替换成你自己设置的专用密码，不要把真实密码写入项目文件：

```sql
CREATE DATABASE IF NOT EXISTS offerflow
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'offerflow_app'@'localhost'
  IDENTIFIED BY '你的专用数据库密码';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP
  ON offerflow.* TO 'offerflow_app'@'localhost';

FLUSH PRIVILEGES;
EXIT;
```

### 3.3 可选：以 MySQL 模式启动后端

在项目根目录打开第一个 PowerShell 窗口：

```powershell
Set-Location backend

try {
  $env:DB_URL = Read-Host "Target MySQL JDBC URL"
  $env:DB_USERNAME = Read-Host "Target MySQL username"
  $targetPath = ($env:DB_URL -split '\?', 2)[0]
  $targetSchema = [regex]::Match($targetPath, '/([^/]+)$').Groups[1].Value
  Write-Host "Database target: $targetPath (user: $env:DB_USERNAME)"
  if (-not $targetSchema -or (Read-Host "Type schema name '$targetSchema' to confirm") -cne $targetSchema) { throw "Database target not confirmed; backend was not started." }
  $securePassword = Read-Host "OfferFlow database password" -AsSecureString
  $env:DB_PASSWORD = [System.Net.NetworkCredential]::new("", $securePassword).Password

  mvn `
    "-Dmaven.repo.local=..\work\maven-repository" `
    spring-boot:run
} finally {
  Remove-Item Env:DB_PASSWORD,Env:DB_URL,Env:DB_USERNAME -ErrorAction SilentlyContinue
  Remove-Variable securePassword,targetSchema,targetPath -ErrorAction SilentlyContinue
}
```

命令前台运行时请保留终端窗口；按 `Ctrl+C` 停止后，`finally` 块会清理当前 PowerShell 会话中的连接环境变量。密码只保存在当前进程环境中，不要写入文件或命令参数。若数据库 URL、账号或 schema 无法确认，不要启动后端。默认配置指向 `offerflow`，仅限本机明确准备好的目标库使用。

看到以下信息，说明后端启动成功：

```text
Tomcat started on port 8080
```

后端地址：

- 健康检查：http://127.0.0.1:8080/api/health
- Swagger：http://127.0.0.1:8080/swagger-ui/index.html

后端运行期间不要关闭这个 PowerShell 窗口。

### 3.4 可选：启动前端开发服务器

在项目根目录打开第二个 PowerShell 窗口：

```powershell
Set-Location frontend
npm run dev -- --host 127.0.0.1 --port 5173
```

打开：

http://127.0.0.1:5173/

## 4. 登录与注册

1. 点击右上角“登录 / 注册”。
2. 第一次使用选择“创建新账号”。
3. 用户名至少 3 位，密码至少 8 位，并填写有效邮箱。
4. 注册成功后会自动登录。
5. 登录且数据同步成功后，页面顶部状态会显示“已连接”；后端不可用或凭据失效时会显示连接错误提示。
6. 点击用户名按钮可以退出登录。

登录凭据只保存在当前浏览器会话中，不会写入项目文件。关闭浏览器或退出登录后，需要重新登录。

## 5. 今日工作台与求职看板

### 今日工作台

登录后默认进入“今日工作台”：

- 今天要做：逾期或今天到期的下一步行动，可直接完成或编辑。
- 即将面试：集中查看各岗位的面试时间、公司和轮次。
- 长期未更新：已投递、笔试或面试中超过 14 天没有更新的记录。

顶部导航可切换到看板、投递记录、面试复盘和数据分析。

### 求职看板

看板包含六个招聘阶段：

- 待投递
- 已投递
- 笔试
- 面试中
- Offer
- 已拒绝

### 新增投递

1. 点击“新增投递”。
2. 填写公司名称和岗位名称。
3. 选择城市、当前阶段和投递来源。
4. 按实际情况选择投递日期（默认今天），可选填薪资范围。
5. 填写“下一步行动”和“提醒日期”，可使用“今天 / 3 天后 / 一周后”快捷按钮；也可以留空。
6. 点击“保存记录”。

登录并连接后端时，数据会保存到当前显式配置的数据源；未登录时，页面使用演示数据模式，演示记录不会写入数据库。

### 编辑、推进和删除

每张投递卡片右上角提供以下操作：

- 编辑：修改公司、岗位、阶段、投递日期、薪资、下一步行动和备注；编辑时会保留原投递日期。
- 箭头：推进到下一个招聘阶段
- `×`：标记为已拒绝
- 删除：删除投递及其关联的面试复盘

删除操作不可恢复，系统会在删除前弹出确认提示。

### 搜索和筛选

- 搜索框支持公司、岗位和城市关键词；“投递记录”中还可以按来源搜索。
- 阶段按钮可以快速查看某一招聘阶段的记录。
- “投递记录”支持分页，默认每页 10 条，可切换为每页 20 或 50 条。
- 顶部“跟进提醒”显示已逾期、今天跟进和未来 7 天的数量；点击任一类打开跟进队列，可标记完成或编辑。
- 看板卡片和投递列表会显示跟进状态：红色逾期、橙色今天、蓝色一周内。

### 跟进提醒

1. 给投递填写“下一步行动”和“提醒日期”。
2. 看板顶部会按逾期、今天、7 天内统计。
3. 点击对应数字打开队列，处理完后点“标记完成”；也可以点卡片上的“✓”直接完成。
4. 完成后提醒从队列移除；需要改期就点“编辑”。

## 6. 面试复盘

在投递卡片底部点击“复盘”：

1. 点击“新增复盘”。
2. 填写面试轮次、面试时间和面试结果。
3. 记录面试问题。
4. 记录本轮表现、问题和下次改进方法。
5. 点击“保存复盘”。

已有复盘可以编辑或删除。面试复盘与对应投递绑定，删除投递时会一并删除关联复盘。

### AI 面试助手

登录并连接后端后，面试复盘弹窗会出现“AI 面试助手”：

- **生成面试问题**：根据公司、岗位和备注生成准备问题；点“填入面试问题”可直接写入当前复盘。
- **总结复盘**：根据已有面试记录生成总体评价、做得好的地方、需要改进的地方和下一步行动。

编辑投递时，下一步行动旁边有“建议下一步”，AI 会给出行动和提醒日期建议，并自动填入表单。

没有配置 AI Key 时使用本地规则，不需要联网；配置在线模型后会显示“在线 AI”。在线模式会把公司、岗位、备注和面试内容发送给所配置的模型服务；敏感内容建议使用本地模式。AI 结果只是建议，需要自己判断。

## 7. 数据统计

顶部统计区域展示：

- 累计投递：不包括“待投递”记录
- 面试进行中：当前处于面试阶段的记录数量
- 已获 Offer：当前处于 Offer 阶段的记录数量
- Offer 转化率：Offer 数量除以已投递记录数量

登录后统计来自后端数据库；未登录时显示示例数据，仅用于预览页面效果。

“数据分析”页面底部提供“导出与提醒”：

- 导出 CSV：把投递记录导出为表格，包含下一步行动和提醒日期，Excel 打开中文不乱码。
- 导出日历（.ics）：包含面试时间和设置了提醒日期的跟进行动，可导入手机日历；需要登录并连接后端。

## 8. 演示模式

使用 MySQL 开发服务器（`http://127.0.0.1:5173/`）时，如果后端没有启动，前端仍然可以访问并显示“演示模式”和示例记录。演示模式适合查看界面，新增、编辑、推进阶段和删除投递只改变当前页面内存，刷新后会恢复示例数据；面试复盘需要连接后端后才能查看和保存。

内置模式的页面由后端一并提供，因此需要先通过 `start-offerflow.cmd` 启动服务，再访问 <http://127.0.0.1:8080/>。

## 9. 常见问题

### 页面提示无法访问网站

内置模式先确认 `start-offerflow.cmd` 已显示“OfferFlow 已启动”，再访问 <http://127.0.0.1:8080/>；启动失败时查看 `work/offerflow-backend.log`。

MySQL 模式确认前后端服务已经启动：

```powershell
Invoke-WebRequest http://127.0.0.1:5173/
Invoke-WebRequest http://127.0.0.1:8080/api/health
```

前端正常时第一条应返回 `200`；后端正常时第二条应返回 `200` 和 JSON。

### 浏览器弹出“登录以访问此站点”

这是浏览器对旧登录凭据的 HTTP Basic 原生提示，不是 OfferFlow 的登录表单。点击“取消”并刷新页面；如果仍然出现，打开开发者工具，在“应用/Application → 会话存储/Session Storage”中删除 `offerflow.session` 和 `offerflow.credentials`，再刷新页面。内置模式不需要在这里输入数据库账号。

### 后端提示 `using password: NO`

仅 MySQL 模式会遇到：当前 PowerShell 没有设置 `DB_PASSWORD`。重新执行后端启动命令，并在提示时输入 `offerflow_app` 的数据库密码。

### 后端提示 `Access denied for user 'offerflow_app'`

仅 MySQL 模式会遇到。可能原因：

- 密码输入错误
- 用户没有创建成功
- MySQL 服务没有运行

可以先确认服务：

```powershell
Get-Service MySQL80
```

### 页面显示“演示模式”

这表示前端没有成功访问后端。内置模式请确认 `http://127.0.0.1:8080/api/health` 返回 200；MySQL 开发模式请检查后端是否监听 `8080`，并确认浏览器访问的是 `http://127.0.0.1:5173/`。

### 端口被占用

查看端口：

```powershell
Get-NetTCPConnection -State Listen | Where-Object LocalPort -in 5173,8080
```

内置模式可运行 `start-offerflow.cmd -Port 8081`，然后访问 <http://127.0.0.1:8081/>。MySQL 开发模式可以换前端端口，但需要同步设置 `VITE_API_PROXY`；后端默认使用 `8080`，也可以通过 `SERVER_PORT` 环境变量修改。

## 10. 项目目录

```text
OfferFlow/
├─ frontend/              Vue 前端（组件、API、单元测试）
├─ backend/               Spring Boot 后端（API、Flyway、集成测试）
│  └─ data/               内置数据库数据（运行时生成，不提交）
├─ start-offerflow.cmd    一键启动（无需 MySQL）
├─ stop-offerflow.cmd     停止一键启动的服务
├─ outputs/               项目策划书、使用说明和优化报告
├─ README.md              开发者说明
└─ work/                  本地缓存和运行日志，不提交到 Git
```

## 11. 停止服务

- 内置模式：双击 `stop-offerflow.cmd`。
- MySQL 模式：在运行前端或后端的 PowerShell 窗口按 `Ctrl + C`。

MySQL 是 Windows 服务，不需要为了停止前后端而关闭。
