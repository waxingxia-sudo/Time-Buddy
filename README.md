# 时序搭子（Time Buddy）

**基于多智能体协作的大学生智能任务管理与个人成长平台**

> 软件工程课程设计项目。本仓库整理了项目需求与设计文档、前后端工程、数据库脚本和课程设计材料。请区分“需求规划”与“当前代码已实现能力”：文档中描述的完整产品能力不代表已经全部开发完成。

## 1. 项目简介

时序搭子面向有课程作业、考试、竞赛和个人目标等多类任务的大学生，帮助用户把复杂目标拆解为可执行任务，识别 DDL 风险，制定并跟踪个人时间计划。

核心业务闭环：

**目标输入 → 任务拆解 → 风险分析 → Agent 协作规划 → 用户确认 → 日程执行 → 反馈调整 → 成长复盘**

系统采用模块化单体架构。AI 生成的计划应先经过结构校验和业务校验，并由用户确认后才能写入正式日程。

## 2. 技术栈

| 层次 | 技术 |
|---|---|
| 前端 | Vue 3、Vite、Element Plus、Pinia、Vue Router、Axios、ECharts |
| 后端 | Java 17、Spring Boot 3、MyBatis-Plus |
| 数据库 | MySQL 8.0 |
| AI 接入 | 按项目规格配置在线大模型 API |
| 工程工具 | Maven、npm、Git、GitHub |

## 3. 目录结构

```text
time-buddy/
├── README.md
├── .gitignore
├── frontend/                   # Vue 前端工程
├── backend/                    # Spring Boot 后端工程
├── database/
│   ├── schema.sql              # 数据库结构
│   └── seed.sql                # 初始化/演示数据（执行前请检查）
├── docs/
│   ├── PROJECT_SPEC.md         # 项目开发规格说明书
│   ├── project-spec.md         # 原始项目规格文档副本
│   ├── requirements.md         # 需求说明
│   ├── architecture.md         # 架构设计
│   ├── database-design.md      # 数据库设计
│   ├── api-design.md            # API 设计
│   ├── test-plan.md             # 测试计划
│   ├── devlog.md                # 开发记录
│   └── course-materials/        # 课程设计文档及配图
└── deployment/
    └── README.md                # 本地部署说明
```

## 4. 环境要求

- JDK 17
- Maven 3.9 或更高版本
- Node.js 20 或更高版本
- npm
- MySQL 8.0

## 5. 快速启动

### 5.1 克隆项目

```bash
git clone <你的 GitHub 仓库地址>
cd time-buddy
```

### 5.2 创建数据库

在 MySQL 中执行：

```sql
CREATE DATABASE timesbuddy
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

导入表结构：

```bash
mysql -u root -p timesbuddy < database/schema.sql
```

如需演示数据，先检查 `database/seed.sql` 是否包含适合当前环境的账号或示例记录，再执行：

```bash
mysql -u root -p timesbuddy < database/seed.sql
```

**注意：** `schema.sql` 当前含有开发环境重建表的 `DROP TABLE` 语句，只能用于可丢弃的开发数据库，禁止直接用于生产数据库。

### 5.3 配置并启动后端

将示例配置复制为本地配置。

macOS / Linux：

```bash
cp backend/src/main/resources/application-local.example.yml backend/src/main/resources/application-local.yml
```

Windows PowerShell：

```powershell
Copy-Item backend/src/main/resources/application-local.example.yml backend/src/main/resources/application-local.yml
```

编辑 `application-local.yml`，填写本机 MySQL 用户名和密码。该文件已加入 `.gitignore`，不要提交真实密码、令牌或 API Key。

启动后端：

```bash
cd backend
mvn spring-boot:run
```

默认端口为 `8080`，应用上下文路径为 `/api`。健康检查接口（以当前代码路由为准）：

```text
http://localhost:8080/api/health
```

### 5.4 启动前端

另开一个终端：

```bash
cd frontend
npm install
npm run dev
```

使用 Vite 终端输出的本地地址访问前端，通常为 `http://localhost:5173`。

## 6. 构建与测试

前端生产构建：

```bash
cd frontend
npm run build
```

后端测试：

```bash
cd backend
mvn test
```

后端打包：

```bash
mvn package
```

## 7. 当前代码范围说明

当前仓库包含前后端基础工程、基础响应与异常处理、健康检查接口、数据库脚本和设计文档。下列内容是项目总体需求中规划的业务能力，是否完成应以实际源代码、接口和测试为准：

- 用户注册、登录及权限体系；
- 任务和子任务管理、DDL 风险识别、日历管理；
- 多个专业 Agent 的实际协作执行；
- 计划预览、用户确认、幂等应用和动态调整；
- 文档解析、知识库问答；
- 目标管理、项目管理和成长统计。

请勿仅因需求文档中存在相关描述，就将其标记为已实现。

## 8. 核心工程约束

1. 用户私有数据必须由后端根据当前登录身份校验归属，不能信任前端传入的用户 ID。
2. 数据库密码、大模型密钥、JWT 密钥等敏感信息不得写入代码或提交到 Git。
3. Agent 只能通过受控业务工具访问数据，不应拥有任意 SQL 执行能力。
4. 模型输出必须经过 JSON/DTO 结构校验和业务规则校验。
5. AI 计划默认保存为待确认草案；用户确认后才允许写入正式日程。
6. AI 服务不可用时，基础任务管理能力应尽可能保持可用。
7. 每次开发迭代同步更新测试与 `docs/devlog.md`。

## 9. 文档入口

- [项目开发规格说明书](docs/PROJECT_SPEC.md)
- [需求说明](docs/requirements.md)
- [系统架构](docs/architecture.md)
- [数据库设计](docs/database-design.md)
- [API 设计](docs/api-design.md)
- [测试计划](docs/test-plan.md)
- [开发记录](docs/devlog.md)
- [部署说明](deployment/README.md)
- [课程设计材料与配图](docs/course-materials/)

## 10. GitHub 上传建议

在项目根目录执行：

```bash
git init
git add .
git status
git commit -m "初始提交：时序搭子项目"
git branch -M main
git remote add origin <你的 GitHub 仓库地址>
git push -u origin main
```

提交前检查：

```bash
git status
git diff --check
```

如果曾经把真实密码或 API Key 提交到 Git，即使后来删除文件，也应立即轮换相关凭据，并清理 Git 历史。

## 11. 课程设计团队分工

团队成员与具体分工请按实际情况在此补充，避免保留与真实团队不符的占位信息。
