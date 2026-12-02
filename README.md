# 法律助手 MVP

面向内部邀请用户的中国大陆民商事法律信息助手，正式代码位于 `com.lawagent`。

## 已实现

- Spring Security Session 登录、邀请用户与管理员初始化
- 案件工作台、结构化事实、用户间权限隔离和软删除
- PDF/DOCX 材料上传与文本提取
- PostgreSQL + pgvector 法规检索、严格来源引用和无依据拒答
- 同步咨询与 SSE 流式咨询、消息持久化与法规引用
- 持久化法律工作流、步骤快照、暂停/恢复和 SSE 步骤事件
- 查询改写、MultiQuery、法规元数据过滤和条文感知切分
- 案件级安全工具、官方来源导入/审核和只读法律 MCP
- 五类 DOCX/PDF 文书草稿
- Vue 3 最小工作流页面
- Docker Compose、Nginx、Flyway 和本地持久卷

## 本地启动

1. 复制环境变量：

```powershell
Copy-Item .env.example .env
```

2. 填写数据库密码、DashScope Key 和管理员密码。

3. 构建后端 JAR：

```powershell
cd backend/agent
mvn -B -ntp -DskipTests package
cd ../..
```

4. 启动：

```powershell
docker compose up --build
```

本地 Compose 使用 `Dockerfile.local` 运行已经构建好的 JAR。生产/CI
可使用 `backend/agent/Dockerfile` 完成容器内多阶段构建。

5. 打开 `http://localhost`，使用 `LAW_AGENT_ADMIN_USERNAME` 和
   `LAW_AGENT_ADMIN_PASSWORD` 登录。

后端健康检查：`http://localhost/api/actuator/health`。后端端口只在
Compose 内部网络开放，浏览器统一通过 Nginx 的 `/api` 路径访问。

## 后端开发

```powershell
cd backend/agent
$env:SPRING_PROFILES_ACTIVE="lawagent"
mvn spring-boot:run
```

正式启动类为 `com.lawagent.LawAgentApplication`。

仅运行正式法律模块测试：

```powershell
mvn -B -ntp -Dtest="com.lawagent.**" test
```

## 主要接口

```text
POST /api/law/cases/{caseId}/chat
POST /api/law/cases/{caseId}/chat/stream
POST /api/law/cases/{caseId}/workflow
POST /api/law/cases/{caseId}/workflow/stream
GET  /api/law/cases/{caseId}/workflow/latest
GET  /api/law/cases/{caseId}/workflow/{workflowId}
GET  /api/law/cases/{caseId}/workflow/{workflowId}/steps
POST /api/law/cases/{caseId}/workflow/{workflowId}/pause
POST /api/law/cases/{caseId}/workflow/{workflowId}/resume
```

工作流 SSE 事件依次包含 `step_result`、`token`，最后以 `done` 或
`error` 结束。每个步骤状态和结果都会写入 PostgreSQL。

## 前端开发

```powershell
cd fontend
npm install
npm run dev
```

Vite 会将 `/api` 代理到 `http://localhost:8081`。

## 法规语料

首批样本位于 `src/main/resources/legal-corpus/seed-sources.json`。正文必须来自官方或已审核来源。生产环境应关闭自动播种：

```text
LAW_AGENT_SEED_KNOWLEDGE=false
```

并在审核后通过受控导入任务扩充法规库。

法规初始化使用 `law_knowledge_seed_versions` 记录版本。升级语料切分或
元数据规则后提升版本号即可重建向量，不会再因为“来源数等于向量数”
错误跳过初始化。

## MCP

法律 MCP Server 默认关闭，只暴露两个只读工具：

```text
searchReviewedLaw
lookupReviewedCitation
```

启用 Server：

```text
LAW_AGENT_MCP_SERVER_ENABLED=true
```

启用 Client 时必须指向独立 MCP Server，并使用 Streamable HTTP：

```text
LAW_AGENT_MCP_CLIENT_ENABLED=true
LAW_AGENT_MCP_SERVER_URL=http://your-mcp-server:8081
LAW_AGENT_MCP_ENDPOINT=/api/mcp
LAW_AGENT_MCP_ALLOWED_TOOLS=searchReviewedLaw,lookupReviewedCitation
```

Client 只注册白名单中的工具，每次调用都会写入
`law_mcp_audit_events`。不要把终端、任意文件、任意下载或非白名单网页
抓取工具加入法律运行链路。

Client 会在应用启动阶段连接 MCP Server，因此不要把同一进程内的 Server
和 Client 同时开启；生产环境应使用独立的受信 MCP Server 容器或外部服务。

## 工具边界

- 文件能力只允许写入当前用户、当前案件目录。
- 文书渲染只允许访问当前案件已经生成的 DOCX/PDF。
- 官方页面读取只允许 HTTPS 白名单域名，并限制重定向、响应大小和正文长度。
- 官方法规导入默认进入 `PENDING_REVIEW`，审核通过后才会进入 RAG。
- 普通用户看不到官方导入和法规审核工具；管理员工具按角色动态注入。

## 安全说明

- 仓库不再保存数据库明文密码。历史配置中曾出现过的密码应立即轮换。
- 不向模型开放终端、任意 URL 下载和任意文件读写工具。
- 法律回答不构成正式法律意见，也不预测诉讼结果。
- 文件删除为软删除后 7 天清理；请根据真实合规要求调整保留策略。
