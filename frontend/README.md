# 前端开发

OfferFlow 前端基于 Vue 3、TypeScript 和 Vite。环境准备、本地启动、后端连接和演示步骤请查看项目根目录的 [README](../README.md)。

在此目录执行：

```powershell
npm run dev      # 启动开发服务器
npm test         # 运行纯函数单元测试（Node.js 内置测试运行器）
npm run build    # TypeScript 检查 + 生产构建
```

结构说明：

- `src/App.vue`：登录状态、数据加载、增删改操作等业务编排。
- `src/components/`：侧栏、顶部栏、看板、记录、统计和弹窗组件。
- `src/domain.ts`：阶段推进、筛选、分页、统计、日期和薪资格式化等纯函数。
- `src/api.ts`：REST 客户端、登录会话、错误解析。默认请求同源 `/api`；`npm run dev` 会把 `/api` 代理到 `http://127.0.0.1:8080`（可用 `VITE_API_PROXY` 或 `VITE_API_BASE` 覆盖）。
- `src/types.ts`：领域类型定义。
- `src/demo.ts`：未登录时使用的演示数据。
- `test/domain.test.ts`：不需要额外依赖的前端单元测试。
