<div align="center">

<img src="frontend/src/assets/logo.svg" width="120" alt="LingShu Logo" />

# 灵枢 LingShu

**基于知识库的智能问答系统 · 检索增强生成（RAG）全栈实践**

[![Java](https://img.shields.io/badge/Java-21-6366F1?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.3-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.5-42B883?logo=vuedotjs&logoColor=white)](https://vuejs.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16%20%2B%20pgvector-336791?logo=postgresql&logoColor=white)](https://github.com/pgvector/pgvector)
[![RocketMQ](https://img.shields.io/badge/RocketMQ-5.x-FF6A00?logo=apache&logoColor=white)](https://rocketmq.apache.org/)
[![License](https://img.shields.io/badge/License-TODO-8B5CF6)](#-许可证)

一句话简介：将私有文档接入大模型，提供**可溯源、可深度推理**的知识库问答体验——
SSE 流式输出、思考过程可视化、文档异步分块入库、向量语义检索，一条完整的 RAG 链路。

[快速开始](#-快速开始) · [功能亮点](#-核心功能亮点) · [架构设计](#-架构设计) · [技术栈](#-技术栈) · [贡献者](#-贡献者)

</div>

---

## 📖 目录

- [项目简介](#-项目简介)
- [核心功能亮点](#-核心功能亮点)
- [项目截图 / 演示](#-项目截图--演示)
- [快速开始](#-快速开始)
- [安装步骤](#-安装步骤)
- [使用示例](#-使用示例)
- [架构设计](#-架构设计)
- [项目结构](#-项目结构)
- [技术栈](#-技术栈)
- [路线图](#-路线图)
- [更新日志](#-更新日志)
- [贡献指南](#-贡献指南)
- [贡献者](#-贡献者)
- [许可证](#-许可证)

---

## 🚀 项目简介

**灵枢（LingShu）** 是一个前后端分离的 RAG（Retrieval-Augmented Generation）知识库问答应用。
用户上传私有文档后，系统自动完成解析、分块、向量化与入库；对话时基于语义检索召回相关知识片段，
交给大模型生成**有依据、可溯源**的回答。

它不是一个 Demo：后端采用**管道（Pipeline）架构**编排 RAG 全阶段，前端提供**类主流 AI 产品**的
对话体验（流式输出、思考过程折叠、点赞点踩、会话管理），并内置一个完整的管理后台用于知识库治理。

### ✨ 差异化优势

| 优势 | 说明 |
| --- | --- |
| 🧩 可插拔管道架构 | RAG 各阶段为独立 Spring Bean，`@Order` 控制编排顺序，新增/替换阶段零侵入 |
| 🌊 原生 SSE 流式 | 思考（Reasoning）与回答增量分事件推送，前端实时渲染，支持中断取消 |
| 📦 生产级异步链路 | 文档分块基于 RocketMQ 异步消息驱动，解析/分块与 Web 请求完全解耦 |
| 🗄️ 全局向量表设计 | 所有知识库共用一张 pgvector 向量表，统一维度、简化运维 |
| 🔌 模型无关接入 | 自研 `llm-client` 对接 OpenAI 风格 API，DeepSeek 等主流模型开箱即用 |

---

## 💡 核心功能亮点

### 对话与生成
- **SSE 流式问答**：`meta → delta → finish/canceled/error` 事件流，逐 token 输出，支持中途取消
- **深度思考可视化**：Reasoning 内容独立折叠块展示，流式期间带闪烁动效，结束后自动收起
- **多轮会话记忆**：会话上下文自动加载，基于 TTL（TransmittableThreadLocal）跨线程透传用户上下文
- **自动会话标题**：首轮对话由 LLM 自动生成会话标题
- **消息反馈闭环**：点赞 / 点踩（切换语义：无则新增、同类再点取消、异类互斥切换），历史回显反馈状态

### 知识库与检索
- **多格式文档解析**：基于 Apache Tika，支持 PDF / Word / Markdown / TXT 等主流格式，单文件最大 50MB
- **可配置分块策略**：块大小 / 重叠度 / 容忍度三级参数，知识库级别可独立覆盖
- **异步分块入库**：`pending → processing → ready/failed` 状态流转，RocketMQ 驱动，防重复触发
- **pgvector 语义检索**：PostgreSQL 原生向量检索，多 Embedding 模型统一降维至固定维度写入全局向量表
- **答案溯源**：检索命中片段回传前端，支持引用来源展示

### 管理后台
- 知识库管理：创建、列表、搜索、状态筛选、分页
- 文档管理：上传、重命名、删除、触发分块、状态跟踪
- 现代化 UI：毛玻璃侧栏、面包屑导航、响应式布局（桌面 / 平板 / 移动端全适配）
- 用户认证：sa-token + Redis 会话管理，401 全局兜底与自动登录弹窗

<!-- TODO: 按实际完成度增删上述条目 -->

---

## 🖼️ 项目截图 / 演示

**对话首页**

![对话首页](resources/screenshots/chat-home.png)

**AI 流式对话（Markdown 渲染与消息交互）**

![AI 流式对话](resources/screenshots/chat-streaming.png)

**管理后台 · 知识库管理**

![知识库管理](resources/screenshots/admin-knowledge-base.png)

<!-- TODO: 在线演示链接（部署后填写） -->
> 🌐 **在线演示**：`待部署后补充`

---

## ⚡ 快速开始

最短路径体验完整链路（约 5 分钟）：

```bash
# 1. 克隆项目
git clone https://github.com/<your-username>/lingshu.git
cd lingshu

# 2. 启动基础设施（PostgreSQL + pgvector、Redis）
docker run -d --name postgres -p 5432:5432 \
  -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=lingshu \
  pgvector/pgvector:pg16

docker run -d --name redis -p 6379:6379 redis:latest

# 3. 初始化数据库表结构
docker exec -i postgres psql -U postgres -d lingshu < resources/database/schema_pg.sql

# 4. 配置大模型 API Key 并启动后端
#    Windows PowerShell:  $env:LLM_API_KEY="sk-xxxx"
#    Linux / macOS:       export LLM_API_KEY=sk-xxxx
mvn spring-boot:run -pl bootstrap

# 5. 启动前端
cd frontend
npm install
npm run dev
```

访问 <http://localhost:5173> 即可开始对话。

> [!NOTE]
> 完整功能（文档上传与异步分块）还需要 **RocketMQ** 与 **RustFS**（S3 兼容对象存储），
> 详见[安装步骤](#-安装步骤)。

---

## 📦 安装步骤

### 环境要求

| 依赖 | 版本要求 | 用途 |
| --- | --- | --- |
| JDK | 21+ | 后端运行时 |
| Maven | 3.9+ | 后端构建 |
| Node.js | 22.18+ 或 24.12+ | 前端构建 |
| PostgreSQL | 16（含 pgvector 扩展） | 业务数据 + 向量存储 |
| Redis | 6+ | 登录会话（sa-token） |
| RocketMQ | 5.x | 文档分块异步消息 |
| RustFS / MinIO | 任意 | S3 兼容文档对象存储 |
| LLM API Key | DeepSeek / 其他 OpenAI 风格 API | 生成与 Embedding |

### 1. 基础设施搭建

**PostgreSQL + pgvector**

```bash
docker run -d --name postgres -p 5432:5432 \
  -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=lingshu \
  pgvector/pgvector:pg16
```

初始化表结构：

```bash
docker exec -i postgres psql -U postgres -d lingshu < resources/database/schema_pg.sql
```

**Redis**

```bash
docker run -d --name redis -p 6379:6379 redis:latest
```

**RocketMQ**（文档异步分块需要）

```bash
docker run -d --name rmqnamesrv -p 9876:9876 apache/rocketmq:5.3.2 ./mqnamesrv

docker run -d --name rmqbroker -p 10911:10911 -p 10909:10909 \
  -e "NAMESRV_ADDR=host.docker.internal:9876" \
  apache/rocketmq:5.3.2 ./mqbroker -n host.docker.internal:9876
```

**RustFS / MinIO**（文档对象存储，S3 兼容协议）

```bash
docker run -d --name rustfs -p 9000:9000 rustfs/rustfs:latest
```

<!-- TODO: 按实际部署方式核对/补充存储服务的启动命令与默认账号 -->

### 2. 后端配置与启动

后端默认读取 `bootstrap/src/main/resources/application.yml`，按需调整数据库、Redis、
RocketMQ、对象存储连接信息，并设置环境变量：

| 环境变量 | 说明 | 示例 |
| --- | --- | --- |
| `LLM_API_KEY` | 大模型 API Key（必需） | `sk-xxxxxxxx` |

```bash
# 方式一：Maven 直接运行
mvn spring-boot:run -pl bootstrap

# 方式二：打包运行
mvn clean package -pl bootstrap -am
java -jar bootstrap/target/bootstrap-0.0.1-SNAPSHOT.jar
```

后端启动后监听 **`http://localhost:8123/api`**。

### 3. 前端启动

```bash
cd frontend
npm install

# 开发模式（Vite Dev Server，默认 http://localhost:5173）
npm run dev

# 生产构建
npm run build
```

> [!TIP]
> 前端开发模式下 API 请求已代理至后端 `http://localhost:8123`，无需额外配置跨域。

---

## 🎯 使用示例

### 1. 创建知识库并上传文档

1. 登录后进入 **管理后台 → 知识库**，点击「+ 新增知识库」
2. 进入知识库的文档管理页，上传 PDF / Word / Markdown 文档
3. 点击文档行的「开始分块」，文档进入 `processing` 状态，RocketMQ 异步完成解析 → 分块 → 向量化
4. 状态变为 **已就绪** 后即可用于问答

### 2. 发起知识库问答

在对话首页输入问题，例如：

```
根据知识库里的文档，总结一下 XX 系统的部署流程
```

对话过程中：
- 思考块实时展示模型的推理过程（可折叠）
- 回答以流式方式逐字输出
- 回答附检索命中的知识片段，支持溯源查看

### 3. 通过 API 调用（SSE）

```bash
curl -N -X POST "http://localhost:8123/api/chat/stream" \
  -H "Content-Type: application/json" \
  -H "satoken: <your-token>" \
  -d '{"conversationId": 1, "content": "帮我总结这份文档的核心观点"}'
```

SSE 事件流示例：

```
event: meta      ← 会话/消息元信息（用户消息 ID）
event: delta     ← 增量内容（回答 token / 思考 token）
event: finish    ← 生成结束（assistant 消息 ID、思考耗时）
event: canceled  ← 用户主动取消
event: error     ← 异常收尾
```

<!-- TODO: 补充知识库/文档管理 REST API 的调用示例（按实际 Controller 路径整理） -->

---

## 🏗️ 架构设计

### RAG 对话管道（ChatPipeline）

对话请求由管道统一编排，每个阶段是独立 Spring Bean，按 `@Order` 顺序执行：

```text
请求 → ┌ 100 MetaEmitStage     元信息落库 + SSE meta 事件
       ├ 200 MemoryLoadStage   加载多轮会话记忆
       ├ 300 QueryRewriteStage 查询改写（指代消解等）
       ├ 400 IntentStage       意图识别
       ├ 500 RetrievalStage    pgvector 语义检索
       ├ 600 PromptAssemblyStage 组装最终 Prompt
       └ 700 LlmStreamingStage 流式调用 LLM → SSE delta/finish
```

- **中间产物**通过 `ChatPipelineContext` 在阶段间传递
- **必需阶段**（meta / 组装 / 流式）失败即发 `error` 事件收尾
- **可选阶段**（记忆 / 改写 / 意图 / 检索）失败自动降级跳过，不阻断对话

### 文档异步分块链路

```text
上传文档 → Web 接口（落库 + 发送 MQ 消息）
              ↓ RocketMQ
          消费者：Tika 解析 → 按策略分块 → Embedding 向量化 → pgvector 入库
              ↓
          状态流转：pending → processing → ready / failed
```

### 模块分层

```text
lingshu
├── llm-client   LLM 客户端（OkHttp + Gson，OpenAI 风格 API 封装，零 Spring 依赖）
├── framework    通用框架层（全局异常、sa-token、MQ 生产者、TTL 上下文等）
└── bootstrap    业务启动层（Controller / Service / Pipeline / DAO / 配置）
```

---

## 📁 项目结构

```text
lingshu
├── bootstrap/                  # 业务启动模块
│   └── src/main/java/com/xiaokan/rag/
│       ├── controller/         # REST 接口（对话、会话、消息、知识库、文档）
│       ├── pipeline/           # RAG 管道编排 + 各阶段实现
│       ├── stream/ sse/        # SSE 推送与事件负载
│       ├── core/memory/        # 会话记忆存储
│       ├── dao/                # MyBatis-Plus Mapper 与实体
│       ├── config/             # 线程池、LLM、对象存储等配置
│       └── task/               # 生成任务注册与执行
├── framework/                  # 通用框架模块
├── llm-client/                 # 自研 LLM 客户端（可独立复用）
├── frontend/                   # Vue 3 前端应用
│   └── src/
│       ├── views/              # 对话首页 / 管理后台各页面
│       ├── components/         # 通用组件（分页、搜索栏、空状态、Toast）
│       └── api/                # Axios 接口封装
├── resources/database/         # PostgreSQL 建表脚本（schema_pg.sql）
└── pom.xml                     # Maven 父 POM（Java 21 / Spring Boot 4.1.3）
```

---

## 🛠️ 技术栈

### 后端

| 分类 | 技术 | 版本 |
| --- | --- | --- |
| 运行时 | Java | 21 |
| 核心框架 | Spring Boot | 4.1.3 |
| ORM | MyBatis-Plus | 3.5.18 |
| 数据库 | PostgreSQL + pgvector | 16 |
| 认证 | sa-token（Redis 会话） | 1.46.0 |
| 消息队列 | RocketMQ（spring-boot-starter） | 2.3.5 / client 5.x |
| 文档解析 | Apache Tika | 4.2.0 |
| 对象存储 | RustFS（AWS S3 SDK） | — |
| LLM 接入 | 自研 llm-client（OkHttp 5 + Gson） | — |
| 并发上下文 | TransmittableThreadLocal | 2.14.5 |
| 工具库 | Hutool、Lombok | — |

### 前端

| 分类 | 技术 | 版本 |
| --- | --- | --- |
| 框架 | Vue 3（Composition API + `<script setup>`） | 3.5 |
| 构建 | Vite + TypeScript | 8.x |
| 路由 | Vue Router | 4.x |
| HTTP | Axios | — |
| 渲染 | markdown-it + highlight.js + DOMPurify | — |

---

## 🗺️ 路线图

- [x] SSE 流式对话 + 深度思考可视化
- [x] 会话管理与多轮记忆
- [x] 消息点赞点踩与历史回显
- [x] 管理后台（知识库 / 文档管理 UI）
- [x] RocketMQ 异步分块链路
- [ ] 检索阶段：pgvector 向量召回 + 重排序
- [ ] 查询改写与意图识别接入真实模型
- [ ] 答案溯源引用跳转
- [ ] 多 Embedding 模型管理
- [ ] Docker Compose 一键部署

<!-- TODO: 按实际进度调整路线图 -->

---

## 📝 更新日志

<!-- TODO: 发布正式版本后在此维护 CHANGELOG，或链接到 CHANGELOG.md -->

### v0.1.0（开发中）

- 初始版本：SSE 流式 RAG 对话、会话/消息管理、管理后台知识库与文档模块、RocketMQ 异步分块链路

---

## 🤝 贡献指南

欢迎提交 Issue 与 Pull Request：

1. Fork 本仓库并创建特性分支（`git checkout -b feature/xxx`）
2. 提交改动（请保持既有代码风格与模块分层约定）
3. 确保 `mvn clean package` 与前端 `npm run build`（含类型检查）均通过
4. 发起 Pull Request 并清晰描述改动内容

---

## 👥 贡献者

<!-- TODO: 将下方 owner/repo 占位符替换为实际的 GitHub 仓库地址 -->

[![Contributors](https://img.shields.io/github/contributors/<owner>/lingshu?style=flat-square)](https://github.com/<owner>/lingshu/graphs/contributors)

<a href="https://github.com/<owner>/lingshu/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=<owner>/lingshu" alt="Contributors" />
</a>

> 头像墙由 [contrib.rocks](https://contrib.rocks) 自动生成，随仓库实际贡献者动态更新，无需手动维护。

---

## 📄 许可证

<!-- TODO: 选择并补充许可证类型，如 MIT / Apache-2.0，并在根目录放置 LICENSE 文件 -->

本项目当前未声明开源许可证，发布前请补充 `LICENSE` 文件并在本节说明。

---

<div align="center">

**如果这个项目对你有帮助，欢迎点一个 Star ⭐**

</div>
