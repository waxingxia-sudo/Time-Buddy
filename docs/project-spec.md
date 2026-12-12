# 时序搭子------项目开发规格说明书

> **项目全称：**
> 时序搭子------基于多智能体协作的大学生智能任务管理与个人成长平台\
> **文档用途：** 作为 Codex、Claude Code 等 AI
> 编程助手的项目上下文、开发依据和验收标准。\
> **项目类型：** 软件工程课程设计 / Web 应用\
> **目标用户：** 个人大学生\
> **团队规模：** 3 人\
> **计划周期：** 18 周\
> **技术路线：** Vue 3 + Spring Boot 3 + MySQL 8.0 + 在线大模型 API\
> **项目定位：** 综合型个人智能工作台，以 DDL 与任务管理为核心，以多
> Agent 智能规划为主要创新点，以个人知识库和成长管理为扩展能力。

------------------------------------------------------------------------

## 0. 给 AI 编程助手的执行说明

请将本文档视为本项目的产品需求和技术约束基线。开始编码前，先检查现有仓库结构、已有代码和运行方式，不要未经检查就覆盖或重建项目。

### 0.1 工作原则

1.  **先理解，再修改。**
    开始任务前先检查目录、依赖、配置、数据库脚本和现有实现。
2.  **分阶段交付。** 按本文档的里程碑逐步实现，不要一次性生成整个系统。
3.  **优先保证主流程可运行。** DDL 管理、多 Agent
    规划、计划确认执行是最高优先级。
4.  **前后端契约一致。** API
    路径、字段名、枚举值、错误格式必须统一；修改接口时同步更新前端和文档。
5.  **不要伪造 AI 能力。** 多 Agent
    必须有可追踪的角色调用、输入输出和调度流程，不能只在页面上显示几个
    Agent 名称。
6.  **AI 生成结果必须校验。** 模型输出不能直接作为 SQL
    或数据库写操作执行；先解析、校验、预览，再由用户确认。
7.  **数据隔离优先。**
    所有用户私有数据必须按当前登录用户进行权限校验，不能仅依赖前端传入的
    userId。
8.  **密钥安全。** 大模型 API Key、JWT
    密钥、数据库密码只能放在环境变量或本地忽略文件中，不得提交到 Git。
9.  **不引入不必要的复杂度。**
    采用模块化单体架构，不做微服务；Redis、向量数据库等作为可选扩展。
10. **每个阶段都要能运行和验证。**
    完成一个功能后提供启动方式、测试方法和已知限制。

### 0.2 推荐开发节奏

每次只处理一个清晰的开发任务，例如： - 初始化前后端项目； -
实现用户注册登录； - 实现任务 CRUD； - 实现 Agent 规划接口； -
实现计划预览和确认； - 实现知识库上传与解析。

每次开发结束时，说明： - 修改了哪些文件； - 新增了哪些接口或页面； -
如何启动； - 如何测试； - 是否有未完成事项。

### 0.3 不允许的做法

-   不要把所有业务逻辑写在 Controller 中。
-   不要让前端直接调用大模型 API 并暴露密钥。
-   不要让 Agent 绕过业务服务直接执行任意数据库操作。
-   不要在用户未确认时自动覆盖或批量创建正式日程。
-   不要为了"多 Agent"而无意义地重复调用模型。
-   不要默认假设模型一定返回合法 JSON；必须处理解析失败、超时和 API
    错误。
-   不要把知识库问答伪装成 RAG；如果当前版本只是全文检索，应如实标注。
-   不要把尚未实现的功能显示为已经可用。

------------------------------------------------------------------------

# 1. 项目概述

## 1.1 项目背景

大学生通常同时面对课程作业、实验报告、考试复习、竞赛准备、课程设计、个人学习目标等多类任务。任务分散、截止日期不同、工作量难以估计，容易出现遗忘
DDL、拖延、时间冲突和计划执行失败等问题。

传统待办事项工具主要解决任务记录和提醒问题，难以帮助用户拆解复杂任务、综合考虑多个目标、根据实际执行情况动态调整计划。

本项目拟开发一个面向大学生的智能任务管理平台。系统以 DDL
管理为核心，通过多智能体协作分析任务优先级、工作量、时间约束和用户偏好，生成可执行的个人计划；同时提供课程资料知识库、个人目标、项目管理和成长复盘等功能。

## 1.2 产品愿景

从"记录任务、提醒截止日期"升级为：

**理解目标 → 拆解任务 → 分析风险 → 协作规划 → 用户确认 → 执行跟踪 →
动态调整 → 成长复盘。**

系统不是校园综合服务平台，不以社交、二手交易、失物招领为目标。所有功能都围绕个人学习、任务执行和成长管理展开。

## 1.3 项目目标

1.  为用户提供统一的任务、DDL、日程和目标管理入口。
2.  自动拆解复杂任务，辅助用户明确下一步行动。
3.  通过多个专业 Agent 协作生成和比较时间规划方案。
4.  将课程资料与考试、复习任务关联。
5.  根据任务完成反馈重新评估和调整后续计划。
6.  通过统计和成长档案帮助用户了解个人执行情况。

## 1.4 核心创新点

1.  **智能任务拆解：**
    从自然语言中识别任务信息，并将复杂任务拆分为可执行子任务。
2.  **多 Agent 协作决策：** 不同角色分别分析 DDL
    风险、学习安排、时间冲突和方案优劣，再由总控 Agent 汇总。
3.  **知识资料与任务融合：**
    上传课程资料后提取摘要和知识点，并关联考试和复习计划。
4.  **基于执行反馈的动态规划：**
    用户反馈任务延期或完成情况后，系统基于最新数据重新规划。
5.  **计划执行安全机制：** AI
    只能生成建议和待确认计划，必须经过用户确认才能写入正式日程。

------------------------------------------------------------------------

# 2. 用户与使用场景

## 2.1 目标用户

主要面向有多门课程、多项作业、考试、竞赛或个人成长目标的大学生。当前版本以单个用户的个人工作台为核心，不开发多人实时协作和复杂社交关系。

## 2.2 典型用户场景

### 场景 A：自然语言创建 DDL

用户输入：

"下周三之前要交计算机网络实验报告，预计需要 5 个小时。"

系统提取： - 任务名称：计算机网络实验报告 - 任务类型：课程作业 -
截止时间：下周三 - 预计工作量：300 分钟

系统展示解析结果供用户确认，确认后创建任务。

### 场景 B：多任务综合规划

用户拥有： - 20 天后的计算机网络考试； - 10 天后的软件工程课程设计
DDL； - 英语六级长期学习目标； - 每天 1 小时运动偏好。

系统读取用户任务、目标、可用时间和偏好，调用专业 Agent
分析，生成每日安排和备选方案。用户确认后，系统创建正式日程。

### 场景 C：计划延期后的动态调整

用户反馈："今天课程设计没完成，原计划还剩一半。"

系统读取未完成任务、剩余工作量、后续 DDL
和可用时间，重新规划剩余日期，指出对其他任务的影响，并提供新方案。用户确认后才应用调整。

### 场景 D：课程资料辅助复习

用户上传计算机网络课程
PDF/PPT，创建考试任务。系统解析资料、生成摘要和知识点，允许用户基于资料提问，并将复习任务安排到日历。

------------------------------------------------------------------------

# 3. 功能范围与优先级

## 3.1 一级功能模块

系统划分为六个一级模块：

1.  个人智能工作台；
2.  智能任务与 DDL 管理；
3.  多 Agent 智能规划中心；
4.  个人知识库与智能复习；
5.  个人目标与成长管理；
6.  个人项目空间与成长档案。

## 3.2 模块一：个人智能工作台

### 功能

-   今日任务：待完成、进行中、已完成任务。
-   近期 DDL：未来 7 天、15 天、30 天截止任务。
-   今日时间轴：显示日程开始和结束时间。
-   高风险任务：显示风险等级、风险分数和风险原因。
-   学习统计：本周任务完成率、延期次数、计划时长和实际时长。
-   AI 每日建议：根据当前任务和时间情况生成建议。
-   快捷自然语言输入：快速创建待确认任务。

### 页面要求

首页应突出"今日任务、近期 DDL、AI
助手入口"，避免把所有模块堆在首页。提供清晰的空状态、加载状态和错误状态。

## 3.3 模块二：智能任务与 DDL 管理

### 必做功能

-   手动创建、编辑、删除和查询任务；
-   任务分类：作业、考试、竞赛、项目、个人目标；
-   截止时间、开始时间、预计耗时和实际耗时；
-   任务优先级和状态管理；
-   任务进度管理；
-   任务拆解为多个子任务；
-   DDL 风险计算和风险列表；
-   日历日、周、月视图；
-   延期原因记录；
-   任务筛选、搜索和排序。

### 可选功能

-   甘特图；
-   重复任务；
-   更丰富的提醒渠道。

### 任务状态建议

-   TODO：待开始；
-   IN_PROGRESS：进行中；
-   COMPLETED：已完成；
-   CANCELLED：已取消。

### 任务类型建议

-   ASSIGNMENT：课程作业；
-   EXAM：考试；
-   COMPETITION：竞赛；
-   PROJECT：项目；
-   PERSONAL：个人任务。

### DDL 风险算法

采用"确定性规则算法 + AI
解释建议"的混合方式，不把风险分数完全交给大模型。

建议初始公式：

`R = 0.40 * U + 0.35 * W + 0.25 * P`

其中： - U：时间紧迫程度，0---100； - W：预计工作量压力，0---100； -
P：任务未完成程度，0---100； - R：综合风险分数，0---100。

初始等级： - 0---39：低风险； - 40---69：中风险； - 70---100：高风险。

具体计算函数必须有边界处理，例如无截止日期、预计耗时为空、任务已完成等情况。权重和阈值应集中配置，便于测试和调整。AI
负责解释风险及提出建议，不负责随意更改分数。

## 3.4 模块三：多 Agent 智能规划中心

### Agent 角色

  --------------------------------------------------------------------------
  Agent                               职责
  ----------------------------------- --------------------------------------
  Orchestrator Agent（总控）          解析用户意图、组织上下文、调度子
                                      Agent、汇总结果

  Deadline Agent（DDL 分析）          分析截止时间、紧迫程度、工作量和风险

  Study Agent（学习规划）             制定课程学习和考试复习安排

  Time Agent（时间管理）              读取可用时间、分配任务、检测时间冲突

  Decision Agent（决策评估）          比较方案、分析优缺点、给出综合建议
  --------------------------------------------------------------------------

### 最低可验收能力

至少三个专业 Agent
在一次真实规划流程中被实际调用，并保留角色输入、输出和执行状态。推荐五个角色都实现，但可按开发进度逐步完成。

### 规划流程

1.  接收用户的自然语言目标和约束。
2.  验证当前用户身份。
3.  从数据库查询该用户任务、日程、目标和偏好。
4.  总控 Agent 整理上下文并决定调度哪些专业 Agent。
5.  Deadline Agent 分析风险和工作量。
6.  Study Agent 生成学习安排建议。
7.  Time Agent 检查可用时间和冲突。
8.  Decision Agent 对方案进行比较和评价。
9.  总控 Agent 汇总为结构化计划。
10. 后端校验时间范围、任务归属、时长和冲突。
11. 将方案保存为"待确认"状态。
12. 用户查看预览并确认或拒绝。
13. 确认后，后端再次校验并批量写入正式日程。

### Agent 工具

  工具                    作用               写入权限
  ----------------------- ------------------ ------------
  queryTasks              查询当前用户任务   只读
  querySchedules          查询当前用户日程   只读
  queryPreferences        查询当前用户偏好   只读
  calculateDeadlineRisk   计算任务风险       只读
  checkScheduleConflict   检查日程冲突       只读
  generateSubtasks        生成子任务草案     只保存草案
  generateSchedule        生成日程草案       只保存草案
  applyPlan               应用已确认计划     需用户确认

### Agent 安全规则

-   Agent 不得直接拼接或执行任意 SQL。
-   Agent 工具只能访问当前登录用户的数据。
-   任何写入正式任务或日程的操作必须经过后端权限校验。
-   模型输出必须经过 JSON 解析、字段校验和业务校验。
-   模型超时或输出不合法时，应返回可理解的错误，不得静默写入。
-   用户拒绝方案时不得修改正式日程。
-   应保存 Agent 会话、角色消息和规划结果，便于追踪和调试。

### 多 Agent 实现方式

使用一个在线大模型
API，通过不同角色提示词、结构化输入输出和后端调度实现多 Agent
工作流。无需训练模型，也无需部署多个模型。

建议定义统一接口：

``` java
public interface Agent {
    AgentResult execute(AgentContext context);
}
```

建议统一返回结构：

``` json
{
  "success": true,
  "agentRole": "TIME_MANAGER",
  "summary": "发现周三下午存在时间冲突",
  "data": {
    "conflicts": [],
    "suggestions": []
  }
}
```

真实实现应使用 DTO 和 JSON Schema
或等价校验机制，不能直接信任模型返回内容。

## 3.5 模块四：个人知识库与智能复习

### 必做功能

-   上传 PDF、DOCX、PPTX 等支持格式；
-   文件列表、分类、删除；
-   文件文本解析；
-   AI 摘要；
-   知识点提取；
-   基于已上传资料的问答；
-   回答中标注来源文件，条件允许时标注页码或片段；
-   将资料与课程、考试任务关联；
-   根据考试日期创建复习任务。

### 技术实现建议

第一阶段： 1. 文件上传； 2. 文件类型和大小校验； 3. 文档文本解析； 4.
文本分段； 5. 摘要和知识点生成； 6. 基于文本检索或向量检索的问答。

第二阶段可增加向量数据库和
RAG。若暂时没有向量检索，界面和文档应明确说明是关键词/全文检索，不能宣称已经实现完整语义
RAG。

### 文件安全

-   限制文件类型和大小；
-   文件名不能直接作为服务器路径；
-   使用随机存储名；
-   校验用户文件归属；
-   防止路径穿越；
-   删除文件时同步处理相关片段记录。

## 3.6 模块五：个人目标与成长管理

### 功能

-   创建长期目标：考研、英语、编程、健身等；
-   设置目标起止时间和目标描述；
-   将目标拆解为阶段性任务；
-   目标进度统计；
-   兴趣探索挑战（轻量版）；
-   任务完成积分；
-   简单成就记录。

不开发复杂游戏系统。积分仅作为激励和统计，不应影响核心任务逻辑。

## 3.7 模块六：个人项目空间与成长档案

### 个人项目空间

-   创建课程设计、竞赛、科研等个人项目；
-   设置项目周期；
-   项目关联目标；
-   项目下关联任务；
-   查看项目进度和风险。

当前版本不开发多人实时协作、即时通讯和复杂团队权限。

### 成长档案

-   每周和每月任务完成情况；
-   完成率、延期次数；
-   计划耗时与实际耗时；
-   目标完成情况；
-   AI 阶段总结；
-   可选：未来信件/时空胶囊。

------------------------------------------------------------------------

# 4. 非功能需求

## 4.1 易用性

-   界面简洁、清晰，适合桌面浏览器；
-   核心操作不超过合理步骤；
-   表单有明确校验提示；
-   页面提供加载、空数据和错误状态；
-   AI 生成结果必须可编辑、可拒绝。

## 4.2 安全性

-   密码使用 BCrypt 等安全算法哈希存储；
-   登录认证使用安全的 Token 机制；
-   所有私有业务接口验证登录身份；
-   数据查询必须进行用户归属校验；
-   防止越权访问、SQL 注入和 XSS；
-   API Key 和数据库密码不得写入代码仓库；
-   文件上传需限制类型、大小和访问权限。

## 4.3 可靠性

-   AI API 超时、限流、不可用时，核心手动任务功能仍可使用；
-   Agent 失败不能导致任务数据损坏；
-   计划应用应尽可能使用数据库事务；
-   重复确认请求应避免重复创建日程；
-   对重要操作记录日志。

## 4.4 性能与兼容性

-   常规列表和详情接口在课程设计演示环境中应保持流畅；
-   对分页列表实施分页查询；
-   对高频过滤字段建立索引；
-   优先适配 Chrome、Edge 等现代桌面浏览器；
-   不要求高并发生产级部署，但需避免明显低效查询。

------------------------------------------------------------------------

# 5. 技术选型与总体架构

## 5.1 推荐技术栈

  层次       技术                             用途
  ---------- -------------------------------- ----------------------
  前端       Vue 3                            页面框架
  构建       Vite                             前端构建
  UI         Element Plus                     组件库
  路由       Vue Router                       路由管理
  状态管理   Pinia                            前端状态
  HTTP       Axios                            API 请求
  图表       ECharts                          数据可视化
  后端       Spring Boot 3                    REST API 和业务逻辑
  ORM        MyBatis-Plus                     数据访问
  数据库     MySQL 8.0                        业务数据
  认证       Spring Security / JWT            登录认证与权限
  AI         在线大模型 API                   Agent 推理和内容生成
  文档解析   Apache Tika、PDFBox、POI 等      文档文本提取
  向量检索   Qdrant 等，可选                  RAG 检索
  文件存储   本地文件存储，后续可替换         用户资料
  测试       JUnit、MockMvc、Postman/Apifox   单元和接口测试
  版本管理   Git                              团队协作

具体依赖版本应在项目初始化时选择相互兼容的稳定版本，并锁定版本，不要在开发中随意升级。

## 5.2 架构风格

采用**模块化单体架构**，不使用微服务。

逻辑分层： 1. Vue 前端展示层； 2. Spring Boot Controller 接口层； 3.
Service 业务逻辑层； 4. Mapper/Repository 数据访问层； 5. Agent 编排层；
6. 大模型 API、文件解析和可选向量检索等外部服务。

## 5.3 后端建议目录

``` text
com.timesbuddy
├── common
├── config
├── security
├── controller
├── service
├── mapper
├── entity
├── dto
├── vo
├── task
├── schedule
├── agent
│   ├── orchestrator
│   ├── roles
│   ├── tools
│   ├── prompt
│   └── model
├── knowledge
├── goal
├── project
└── growth
```

## 5.4 前端建议页面

1.  登录注册页；
2.  首页仪表盘；
3.  任务管理页；
4.  任务详情和子任务页；
5.  日历页；
6.  AI 规划中心；
7.  Agent 会话和方案详情页；
8.  知识库文件列表页；
9.  知识问答页；
10. 目标管理页；
11. 项目空间页；
12. 成长档案页；
13. 个人偏好设置页。

------------------------------------------------------------------------

# 6. 数据库设计

建议使用 MySQL 8.0，先建立以下 14
张核心表。字段可根据实现需要细化，但不得破坏关键业务关系。

统一建议： - 主键使用 BIGINT； - 时间字段优先使用 DATETIME； -
重要业务表包含 create_time、update_time； - 用户私有数据包含 user_id
或可追溯的用户归属； - 常用过滤字段建立索引； -
对任务和文件删除优先考虑逻辑删除； - 所有业务查询必须验证当前用户权限。

## 6.1 表清单

  表名              用途
  ----------------- --------------------
  user              用户账号
  user_preference   用户时间和规划偏好
  task              任务主表
  task_subtask      任务子任务
  schedule          日程安排
  task_reminder     任务提醒
  agent_session     Agent 会话
  agent_message     Agent 角色消息
  agent_plan        AI 规划结果
  knowledge_file    知识文件
  knowledge_chunk   文档文本片段
  goal              个人目标
  project           个人项目
  growth_record     成长记录

## 6.2 主要字段

### user

-   id BIGINT PRIMARY KEY
-   username VARCHAR(50) UNIQUE
-   password VARCHAR(255)
-   nickname VARCHAR(50)
-   email VARCHAR(100)
-   avatar VARCHAR(255)
-   status TINYINT
-   create_time DATETIME
-   update_time DATETIME

### user_preference

-   id BIGINT PRIMARY KEY
-   user_id BIGINT UNIQUE
-   daily_available_minutes INT
-   preferred_start_time TIME
-   preferred_end_time TIME
-   rest_duration INT
-   planning_style VARCHAR(30)
-   preference_json JSON

### task

-   id BIGINT PRIMARY KEY
-   user_id BIGINT
-   project_id BIGINT NULL
-   title VARCHAR(200)
-   description TEXT
-   task_type VARCHAR(30)
-   priority TINYINT
-   status VARCHAR(30)
-   start_time DATETIME NULL
-   deadline DATETIME NULL
-   estimated_minutes INT NULL
-   actual_minutes INT DEFAULT 0
-   progress INT DEFAULT 0
-   risk_score DECIMAL(5,2)
-   source VARCHAR(30)
-   is_deleted TINYINT DEFAULT 0
-   create_time DATETIME
-   update_time DATETIME

### task_subtask

-   id BIGINT PRIMARY KEY
-   task_id BIGINT
-   title VARCHAR(200)
-   description TEXT
-   estimated_minutes INT
-   deadline DATETIME NULL
-   sort_order INT
-   status VARCHAR(30)
-   create_time DATETIME
-   update_time DATETIME

### schedule

-   id BIGINT PRIMARY KEY
-   user_id BIGINT
-   task_id BIGINT NULL
-   title VARCHAR(200)
-   start_time DATETIME
-   end_time DATETIME
-   schedule_date DATE
-   status VARCHAR(30)
-   source VARCHAR(30)
-   create_time DATETIME
-   update_time DATETIME

### task_reminder

-   id BIGINT PRIMARY KEY
-   task_id BIGINT
-   user_id BIGINT
-   remind_time DATETIME
-   remind_type VARCHAR(30)
-   status TINYINT
-   create_time DATETIME

### agent_session

-   id BIGINT PRIMARY KEY
-   user_id BIGINT
-   session_type VARCHAR(30)
-   title VARCHAR(200)
-   status VARCHAR(30)
-   create_time DATETIME
-   finish_time DATETIME NULL

### agent_message

-   id BIGINT PRIMARY KEY
-   session_id BIGINT
-   agent_role VARCHAR(50)
-   message_type VARCHAR(30)
-   content LONGTEXT
-   input_json JSON NULL
-   output_json JSON NULL
-   create_time DATETIME

### agent_plan

-   id BIGINT PRIMARY KEY
-   user_id BIGINT
-   session_id BIGINT
-   plan_title VARCHAR(200)
-   plan_content JSON
-   evaluation TEXT
-   status VARCHAR(30)
-   create_time DATETIME
-   confirm_time DATETIME NULL

计划状态建议： - PENDING：待确认； - CONFIRMED：已确认； -
REJECTED：已拒绝； - APPLIED：已应用； - FAILED：应用失败。

### knowledge_file

-   id BIGINT PRIMARY KEY
-   user_id BIGINT
-   file_name VARCHAR(255)
-   storage_name VARCHAR(255)
-   file_path VARCHAR(500)
-   file_type VARCHAR(30)
-   file_size BIGINT
-   parse_status VARCHAR(30)
-   summary TEXT
-   create_time DATETIME
-   update_time DATETIME

### knowledge_chunk

-   id BIGINT PRIMARY KEY
-   file_id BIGINT
-   chunk_index INT
-   content TEXT
-   vector_id VARCHAR(100) NULL
-   page_number INT NULL
-   create_time DATETIME

### goal

-   id BIGINT PRIMARY KEY
-   user_id BIGINT
-   title VARCHAR(200)
-   description TEXT
-   goal_type VARCHAR(30)
-   start_date DATE
-   target_date DATE
-   progress INT
-   status VARCHAR(30)
-   create_time DATETIME
-   update_time DATETIME

### project

-   id BIGINT PRIMARY KEY
-   user_id BIGINT
-   goal_id BIGINT NULL
-   name VARCHAR(200)
-   description TEXT
-   start_date DATE
-   end_date DATE
-   status VARCHAR(30)
-   progress INT
-   create_time DATETIME
-   update_time DATETIME

### growth_record

-   id BIGINT PRIMARY KEY
-   user_id BIGINT
-   record_type VARCHAR(30)
-   related_id BIGINT NULL
-   points INT
-   description VARCHAR(500)
-   create_time DATETIME

## 6.3 实体关系

``` mermaid
erDiagram
    USER ||--|| USER_PREFERENCE : has
    USER ||--o{ TASK : creates
    USER ||--o{ SCHEDULE : owns
    USER ||--o{ GOAL : sets
    USER ||--o{ PROJECT : creates
    USER ||--o{ AGENT_SESSION : starts
    USER ||--o{ KNOWLEDGE_FILE : uploads
    USER ||--o{ GROWTH_RECORD : earns
    TASK ||--o{ TASK_SUBTASK : contains
    TASK ||--o{ SCHEDULE : arranged_as
    TASK ||--o{ TASK_REMINDER : reminds
    PROJECT ||--o{ TASK : includes
    GOAL ||--o{ PROJECT : contains
    AGENT_SESSION ||--o{ AGENT_MESSAGE : contains
    AGENT_SESSION ||--o{ AGENT_PLAN : generates
    KNOWLEDGE_FILE ||--o{ KNOWLEDGE_CHUNK : splits_into
```

注意：如果项目需要目标直接关联任务，可以在后续版本给 task 增加
goal_id，或通过 project
关联；不要在不同模块中重复保存同一业务关系而不维护一致性。

------------------------------------------------------------------------

# 7. API 设计基线

统一前缀：`/api`

统一响应格式建议：

``` json
{
  "code": 0,
  "message": "success",
  "data": {},
  "timestamp": "2026-01-01T12:00:00"
}
```

分页接口统一参数： - page：页码； - size：每页条数； -
sort：排序字段（必须白名单校验）。

## 7.1 用户接口

  方法   路径                    说明
  ------ ----------------------- --------------
  POST   /api/auth/register      注册
  POST   /api/auth/login         登录
  POST   /api/auth/logout        退出
  GET    /api/user/profile       当前用户资料
  PUT    /api/user/profile       修改资料
  GET    /api/user/preferences   获取偏好
  PUT    /api/user/preferences   修改偏好

## 7.2 任务接口

  方法     路径                       说明
  -------- -------------------------- ----------------------
  GET      /api/tasks                 分页查询任务
  POST     /api/tasks                 创建任务
  GET      /api/tasks/{id}            任务详情
  PUT      /api/tasks/{id}            修改任务
  DELETE   /api/tasks/{id}            删除任务
  POST     /api/tasks/{id}/subtasks   添加子任务
  PUT      /api/subtasks/{id}         修改子任务
  DELETE   /api/subtasks/{id}         删除子任务
  GET      /api/tasks/risks           风险任务列表
  POST     /api/tasks/parse           自然语言解析任务草案

## 7.3 日程接口

  方法     路径                            说明
  -------- ------------------------------- ----------------
  GET      /api/schedules                  按日期范围查询
  POST     /api/schedules                  创建日程
  PUT      /api/schedules/{id}             修改日程
  DELETE   /api/schedules/{id}             删除日程
  POST     /api/schedules/check-conflict   检查冲突

## 7.4 Agent 接口

  方法   路径                            说明
  ------ ------------------------------- ------------------
  POST   /api/agent/chat                 发起 Agent 会话
  POST   /api/agent/planning             请求生成规划
  GET    /api/agent/sessions             查询会话列表
  GET    /api/agent/sessions/{id}        查询会话详情
  GET    /api/agent/plans/{id}           查询规划结果
  POST   /api/agent/plans/{id}/confirm   确认并应用方案
  POST   /api/agent/plans/{id}/reject    拒绝方案
  POST   /api/agent/replan               基于进度重新规划

## 7.5 知识库接口

  方法     路径                              说明
  -------- --------------------------------- ----------
  POST     /api/knowledge/upload             上传文件
  GET      /api/knowledge/files              文件列表
  GET      /api/knowledge/files/{id}         文件详情
  DELETE   /api/knowledge/files/{id}         删除文件
  POST     /api/knowledge/files/{id}/parse   触发解析
  POST     /api/knowledge/ask                知识问答

## 7.6 目标、项目和成长接口

  方法             路径                  说明
  ---------------- --------------------- --------------------
  GET/POST         /api/goals            查询/创建目标
  GET/PUT/DELETE   /api/goals/{id}       目标详情/修改/删除
  GET/POST         /api/projects         查询/创建项目
  GET/PUT/DELETE   /api/projects/{id}    项目详情/修改/删除
  GET              /api/growth/summary   成长统计
  GET              /api/growth/records   成长记录

接口字段、分页格式、错误码和鉴权要求应在前后端联调前固定，并维护
OpenAPI/Swagger 文档。

------------------------------------------------------------------------

# 8. 前端交互与视觉要求

## 8.1 整体风格

-   现代、清爽、可信赖的学习效率工具；
-   以浅色背景为主，蓝紫色作为主要强调色；
-   适度使用卡片、状态标签、图表和时间轴；
-   保持统一的间距、圆角、字体和按钮风格；
-   不要过度使用渐变、动效和装饰；
-   桌面端优先，同时保证常见平板宽度下布局可用。

## 8.2 首页建议布局

顶部： - 产品 Logo 和名称； - 全局搜索； - 通知入口； - 用户头像和设置。

侧边栏： - 工作台； - 任务管理； - 日历； - AI 规划； - 知识库； -
目标管理； - 项目空间； - 成长档案。

首页主体： - 今日概览； - 今日任务； - 近期 DDL； - 高风险任务； -
本周进度图表； - AI 每日建议。

## 8.3 AI 规划页面

必须能展示： - 用户输入； - Agent 执行进度； - 各 Agent
的角色、摘要和状态； - 生成的计划方案； - 任务时间安排； - 冲突提示； -
方案优缺点； - 编辑、确认、拒绝操作。

不能只做一个普通聊天窗口并将所有结果显示为长文本。

------------------------------------------------------------------------

# 9. 三人团队分工

## 成员 A：前端与交互负责人

主要职责： - Vue 3 项目初始化； - 登录注册页面； - 首页仪表盘； -
任务管理和日历页面； - AI 规划交互页面； -
知识库、目标、项目和成长页面； - ECharts 数据可视化； - 与后端联调。

## 成员 B：后端与数据库负责人

主要职责： - Spring Boot 项目初始化； - MySQL 数据库设计和建表； -
用户认证和权限； - 任务、DDL、日程和提醒服务； -
目标、项目和成长服务； - 文件元数据和业务接口； -
接口文档、部署和数据安全。

## 成员 C：AI Agent 与知识库负责人

主要职责： - 大模型 API 封装； - 总控 Agent； -
DDL、学习、时间、决策专业 Agent； - Prompt 和结构化输出； - Agent
工具调用； - 多方案比较和动态重规划； - 文件解析、摘要、知识问答； -
配合后端完成 Agent 数据持久化。

## 共同职责

-   需求分析和总体设计；
-   数据库和接口评审；
-   Git 代码审查；
-   系统测试；
-   四份课程设计报告；
-   答辩 PPT 和演示。

建议使用 Git 分支协作： - main：稳定版本； - develop：集成开发； -
feature/xxx：个人功能分支。

每个功能完成后通过 Pull Request 或合并请求集成，避免直接覆盖他人代码。

------------------------------------------------------------------------

# 10. 18 周开发计划

  周次       主要任务                                 交付成果
  ---------- ---------------------------------------- ------------------
  第 1 周    选题确认、用户需求梳理、竞品和场景分析   项目立项说明
  第 2 周    功能需求、用例图、非功能需求             需求分析报告初稿
  第 3 周    架构设计、E-R 图、页面原型、接口初稿     概要设计初稿
  第 4 周    Vue、Spring Boot、MySQL 项目初始化       前后端基础工程
  第 5 周    注册登录、认证、用户偏好                 用户模块
  第 6 周    任务 CRUD、分类、状态、搜索              任务管理模块
  第 7 周    子任务、日历、风险计算、提醒             DDL 核心模块
  第 8 周    大模型 API 封装、自然语言任务解析        AI 基础能力
  第 9 周    总控 Agent、DDL Agent、Study Agent       Agent 基础流程
  第 10 周   Time Agent、Decision Agent、结构化结果   多 Agent 协作
  第 11 周   工具调用、冲突检查、计划预览和确认       AI 规划闭环
  第 12 周   文件上传、文档解析、资料管理             知识库基础模块
  第 13 周   摘要、问答、目标和项目、成长统计         扩展模块初版
  第 14 周   全系统集成、异常处理、接口联调           集成版本
  第 15 周   功能、接口、权限、AI 异常测试            测试报告初稿
  第 16 周   缺陷修复、UI 优化、稳定性检查            稳定版本
  第 17 周   完善四份报告、使用说明、演示数据         文档交付版
  第 18 周   验收、答辩 PPT、演示彩排                 最终交付版本

## 10.1 关键里程碑

-   第 3 周：需求和设计基线冻结；
-   第 7 周：DDL 核心业务可运行；
-   第 11 周：多 Agent 规划闭环可运行；
-   第 13 周：知识库和扩展模块可演示；
-   第 14 周：功能冻结，进入集成测试；
-   第 16 周：功能和缺陷修复完成；
-   第 18 周：交付和答辩。

第 14 周后原则上不增加大型新功能。

------------------------------------------------------------------------

# 11. 测试与验收标准

## 11.1 核心功能验收

1.  用户可以注册、登录、退出。
2.  用户只能访问自己的任务、日程、资料和规划结果。
3.  用户可以创建、编辑、删除和完成任务。
4.  用户可以创建子任务并查看进度。
5.  系统能根据规则计算 DDL 风险等级。
6.  日历能正确显示任务和时间安排。
7.  用户可以通过自然语言生成待确认任务草案。
8.  至少三个专业 Agent 能参与一次完整规划流程。
9.  Agent 能调用查询任务、查询日程、风险计算或冲突检查等工具。
10. 系统能生成结构化计划并展示预览。
11. 未确认的计划不得修改正式日程。
12. 确认计划后能正确创建日程，重复请求不得重复创建。
13. 用户可以上传规定格式的学习资料。
14. 系统可以提取文本并生成摘要。
15. 知识问答能引用已上传文件中的相关内容。
16. 用户可以创建长期目标和个人项目。
17. 成长统计能基于真实任务数据计算。

## 11.2 核心测试场景

### 测试一：DDL 风险预警

创建一个距离截止日期 2
天、预计工作量较大的任务，检查风险分数、风险等级和解释是否合理。

### 测试二：多任务规划

创建三个不同截止日期的任务，并设置每日可用时间，检查 Agent
是否生成合理计划。

### 测试三：时间冲突

人为创建两个时间重叠的日程，检查冲突检测是否生效。

### 测试四：确认机制

生成 AI
计划但不点击确认，检查正式日历不发生变化；确认后检查日程是否正确写入。

### 测试五：动态重规划

将一个任务标记为延期或调整进度，重新规划后检查剩余任务安排。

### 测试六：知识库问答

上传课程资料，询问其中明确存在的知识点，检查回答和来源引用。

### 测试七：用户数据隔离

使用两个账号登录，尝试访问对方任务和文件，必须拒绝。

### 测试八：模型异常

模拟模型超时、返回无效 JSON 或 API Key
错误，系统应给出错误提示，不能产生脏数据。

------------------------------------------------------------------------

# 12. 课程设计文档交付

建议形成以下文档：

1.  **需求分析报告：**
    项目背景、用户需求、功能需求、非功能需求、用例图和用例描述。
2.  **概要设计报告：** 系统架构、模块划分、技术选型、数据库 E-R
    图、接口设计。
3.  **详细设计与实现报告：** 数据库表结构、核心算法、多 Agent
    流程、关键代码和页面实现。
4.  **测试报告：** 测试环境、测试用例、测试结果、缺陷记录和修复情况。
5.  软件使用说明书；
6.  项目部署说明；
7.  答辩 PPT；
8.  演示数据和演示脚本。

报告应随开发同步更新，不要等到最后一周才开始写。

------------------------------------------------------------------------

# 13. 答辩演示脚本

建议使用"考试和课程设计任务冲突"作为统一演示故事。

1.  用户登录进入个人工作台。
2.  添加计算机网络考试、软件工程课程设计和英语六级目标。
3.  上传计算机网络课程 PPT。
4.  系统展示解析摘要和知识点。
5.  用户请求 AI 规划。
6.  展示总控 Agent 和专业 Agent 的执行过程。
7.  展示 DDL 风险分析、时间冲突和方案比较。
8.  用户选择并确认计划。
9.  日历出现对应学习和项目安排。
10. 模拟用户某天未完成任务。
11. Agent 根据最新进度重新规划。
12. 展示成长档案和任务统计。

演示时要使用预先准备的测试数据，并准备 AI API
不可用时的备用演示方案。备用数据必须明确是预置演示结果，不能伪装成实时模型调用。

------------------------------------------------------------------------

# 14. 开发顺序与第一版范围

## 14.1 第一版必须完成

1.  用户注册登录；
2.  任务和 DDL 管理；
3.  子任务拆解；
4.  日历和风险预警；
5.  大模型 API 封装；
6.  至少三个专业 Agent；
7.  多 Agent 规划；
8.  计划预览、确认和应用；
9.  文件上传和文本解析；
10. AI 摘要和基础知识问答；
11. 个人目标和项目管理；
12. 基础成长统计。

## 14.2 可延期功能

-   向量数据库和完整 RAG；
-   复杂甘特图；
-   自动化多渠道提醒；
-   兴趣随机挑战；
-   积分商城；
-   时空胶囊；
-   复杂知识图谱；
-   多人团队协作。

## 14.3 明确不做

-   二手交易平台；
-   校园失物招领平台；
-   校园社交和即时通讯；
-   完整校园活动信息聚合平台；
-   自训练大模型；
-   微服务拆分；
-   复杂移动端 App。

------------------------------------------------------------------------

# 15. 建议的仓库结构

可以采用前后端分离的单仓库：

``` text
time-buddy/
├── README.md
├── .gitignore
├── docs/
│   ├── project-spec.md
│   ├── requirements.md
│   ├── architecture.md
│   ├── database-design.md
│   ├── api-design.md
│   └── test-plan.md
├── frontend/
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── api/
│       ├── assets/
│       ├── components/
│       ├── layouts/
│       ├── router/
│       ├── stores/
│       ├── views/
│       └── utils/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/
│       │   └── resources/
│       └── test/
├── database/
│   ├── schema.sql
│   └── seed.sql
└── deployment/
    └── README.md
```

实际仓库可以根据现有工程调整，不要求为了符合示例而重建目录。

------------------------------------------------------------------------

# 16. 推荐的 Codex / Claude Code 启动提示词

将本文件放入项目根目录，例如命名为
`PROJECT_SPEC.md`。然后把下面提示词交给 Codex 或 Claude Code。

``` text
你现在是本项目的资深全栈工程师和软件架构师。

请先完整阅读项目根目录中的 PROJECT_SPEC.md，并将其作为本项目的需求和技术约束基线。

开始工作前：
1. 检查当前仓库的目录结构、已有代码、依赖和配置。
2. 判断当前项目处于哪个开发阶段。
3. 不要未经确认覆盖已有代码。
4. 列出当前阶段最合理的下一步任务和涉及文件。
5. 如果存在需求冲突或信息缺失，先提出问题，不要自行编造关键业务规则。

开发要求：
- 前端使用 Vue 3、Vite、Element Plus、Pinia、Vue Router、Axios。
- 后端使用 Spring Boot 3、MyBatis-Plus、MySQL 8.0。
- 采用模块化单体架构。
- 遵循分层设计，Controller 不承载复杂业务逻辑。
- 所有用户私有数据必须进行后端身份和数据归属校验。
- 大模型 API Key 只能从环境变量读取。
- Agent 必须通过受控工具访问业务数据。
- Agent 生成的计划必须先保存为待确认方案，用户确认后才能应用。
- 模型输出必须进行结构校验和业务校验。
- 每完成一个功能，补充必要测试和文档。
- 不要一次性实现全部模块，按里程碑逐步交付。

请先执行“项目现状检查与第一阶段实施计划”，暂时不要大规模编写代码。输出：
A. 当前仓库结构和技术现状；
B. 与 PROJECT_SPEC.md 的差距；
C. 建议的开发顺序；
D. 第一项任务的具体实施步骤；
E. 需要我提供或确认的信息。
```

## 16.1 后续按阶段使用的提示词

### 初始化项目

``` text
按照 PROJECT_SPEC.md，完成前后端项目初始化、基础目录结构、统一配置、统一响应格式、异常处理和健康检查接口。不要提前实现所有业务模块。完成后提供启动和验证步骤。
```

### 开发 DDL 模块

``` text
按照 PROJECT_SPEC.md 实现任务与 DDL 模块。先检查数据库和现有代码，再设计实体、DTO、Mapper、Service、Controller 和前端页面。实现任务 CRUD、子任务、风险计算和分页查询。确保所有接口验证当前用户的数据归属，并补充测试。
```

### 开发多 Agent 模块

``` text
按照 PROJECT_SPEC.md 实现多 Agent 智能规划模块。先设计 AgentContext、AgentResult、统一模型客户端、角色 Agent、工具注册和总控调度器。实现至少三个专业 Agent 的真实协作流程。模型输出必须结构化并经过校验。生成的计划只能保存为待确认状态，用户确认后才能写入正式日程。补充模型失败、无效 JSON、时间冲突和重复确认测试。
```

### 开发知识库模块

``` text
按照 PROJECT_SPEC.md 实现知识库基础功能：文件上传、文件安全校验、文本解析、摘要、知识点提取和资料问答。先实现可稳定运行的基础检索链路，再评估是否引入向量数据库。回答应尽可能提供来源文件和页码/片段信息。补充文件权限和异常测试。
```

### 集成与测试

``` text
请依据 PROJECT_SPEC.md 对现有系统进行端到端检查。优先验证注册登录、任务创建、DDL 风险、Agent 规划、用户确认后应用计划、知识库问答和用户数据隔离。列出复现步骤、实际结果、预期结果和缺陷等级。修复问题时避免破坏已有功能。
```

------------------------------------------------------------------------

# 17. 项目成功标准

本项目不以页面数量作为成功标准，而以核心业务闭环是否稳定为准。

最终至少达到：

-   用户可以独立完成任务和 DDL 管理；
-   风险评估结果稳定且可解释；
-   多 Agent 不是静态展示，而是真实参与规划；
-   Agent 能调用受控工具查询任务和检测冲突；
-   规划结果结构化、可编辑、可确认；
-   未确认的 AI 方案不会改变正式数据；
-   用户能上传资料并完成基础知识问答；
-   任务、目标、项目和成长统计之间的数据关系一致；
-   账号之间的数据严格隔离；
-   系统有完整测试记录、部署说明和答辩演示流程。

**最终产品定位总结：**

时序搭子不是一个简单的待办事项应用，也不是一个套壳 AI
聊天机器人，而是一个以大学生个人任务和成长为中心、由多智能体协作驱动的智能规划平台。

它的核心价值是：帮助用户把复杂目标转化为可执行任务，把分散任务转化为合理日程，并在现实进度发生变化时持续调整计划。
