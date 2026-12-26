# 时序搭子 · 开发日志

> 每次开发会话结束更新一节。格式：日期 / 完成内容 / 踩坑 / 当前状态 / 下一步。

---

## 2026-12-24（深夜）小程序实调修复 + 一句话建任务

### 一、完成内容

- **一句话建任务（工作台新卡片）**：输入「我两周后要考信息安全」→ `POST /agent/parse-task` AI 解析出标题/类型/优先级/DDL/预估耗时 → 底部弹层**可修改确认**（全部字段可编辑）→ 确认创建后 toast 返回后端算好的风险分。弹层内含**实时风险预估**（与 RiskCalculator 同公式的前端镜像，新建场景 P=100、无 DDL 记 0 分），改「预计分钟」可看到风险分实时变化；标注"入库后以后端计算为准"
- **parse-task 提示词注入今天日期**：原来 LLM 不知道"今天"，无法换算"两周后/下周五"等相对时间；现在系统提示带 `LocalDate.now()` 并要求相对时间以今天为基准换算。实测「两周后考试」→ `2027-01-07 23:59:59`（精确 +14 天）、类型 EXAM、优先级 1
- **`uni.request` 全局参数清洗**（request.js `cleanParams`）：剔除 `undefined/null/''` 再发请求
- **知识库上传排障**：`chooseMessageFile` 补 fail 回调与 `[知识库]` 前缀日志；上传网络失败 toast 展示 errMsg（含"未勾选不校验合法域名"的针对性提示）
- **知识库解析两项修复**：① `ZipSecureFile.setMaxFileCount(20000)`——8.8MB 课件 zip 条目超 1000 被 POI 误判"恶意文件"；② 提取文本清洗（剔除私用区 U+E000-F8FF、控制符、U+FFFD，折叠 3+ 换行）——PDF 数学公式嵌入字体缺 ToUnicode 映射产生的乱码不再污染片段与 AI 摘要

### 二、踩坑

0. **AI 规划「全堆前三天、健身消失」三连环**（2026-12-26 真机实测暴露）：①`MAX_SCHEDULE_ITEMS=12` 截断**保前砍后**——LLM 生成覆盖两周的长清单，前 12 条恰是头三天复习块，后面的日程和健身全被砍掉（warnings 只有一句"已截断"）；②健身不是任务，校验 `taskId ∈ 用户任务` 直接把健身条目移除——修复：约定 **taskId=0/null = 自由时段**（schedule.task_id 本就可空），标题用 LLM 内容；③提示词没有分布策略、条目标题照抄任务名。修复：截断改**按日期轮转挑选**（每天出一条轮到上限，天然覆盖多日）；TimeAgent 上下文注入**规划硬性要求**（分布到最晚截止日、每天≤3条、同任务每天≤2条、标题写具体内容、健身用 taskId=0）；TimeAgent 动态计算规划期右边界（最晚 deadline）。回归：同场景重测，12 条分布 12-29→1-06 每天一条，含 2 条健身自由时段，标题带章节/题组。

1. **`onUnload` 未导入 → 整页按钮全死**：knowledge.vue 用了 `onUnload(stopPolling)` 但只 import 了 `onShow`，setup 最后一行抛 `ReferenceError` → 组件挂载失败 → **模板静态渲染正常但所有 @click 未绑定**，页面"看起来好好的"点什么都不响应。教训：uni-app 生命周期钩子漏导入的报错形态极具迷惑性，白屏/无反应先看 Console 有无 setup 报错。
2. **`uni.request` 把 `undefined` 序列化成字面量 `"undefined"`**：任务页「全部」筛选传 `status: undefined` → 后端收到 `status='undefined'` → 永远查空。网页版 axios 会自动丢弃 undefined 参数，所以双端行为不一致、只在小程序暴露。教训：封装请求层时在边界统一清洗参数。**二段坑：清洗函数 `typeof data === 'object'` 会把 JSON 数组 body 也命中**（数组也是 object），被重写成 `{0:…,1:…}` 对象，后端 `@RequestBody List` 反序列化报 500「Cannot deserialize ArrayList from Object」——AI 拆解"应用草案"即此。修复：`Array.isArray(data)` 直接放行。教训：统一清洗要区分"参数对象"与"请求体数组"。
3. **DevTools 模拟器 `chooseMessageFile` 不回传真实文件名**（tempFiles 无 name，落到后端的是哈希临时文件名），真机正常；顺带 `.ppt/.doc` 旧格式不支持，只收 `.pdf/.docx/.pptx`。
4. **Windows 控制台 curl 发中文按 GBK 编码**，后端 Jackson 报 `Invalid UTF-8 middle byte`——测试中文接口要用 Python urllib 或 UTF-8 文件 body，不是后端 bug。
5. **新页面白屏：DevTools 抢先创建占位文件**。在 pages.json 注册新页面的瞬间，微信开发者工具检测到 app.json 多了页面但产物未生成，会用自带默认模板**自动创建 guide.js/.wxml 占位文件**，与 uni-app watch 产物冲突 → 页面只有一行白字，看起来是白屏且零报错。修复：删掉 dist 里被占位的 guide.* 文件、重启 dev watch 完整重建。**预防：新增页面先建 .vue 文件、编译出产物后再注册 pages.json**。

### 三、当前状态

双端（Web + 小程序）与后端全链路联调通过：AI 规划、任务 CRUD+AI 拆解、一句话建任务、日程、知识库（含 8.8MB PPTX 51 片段解析）、成长积分。后端 8080 / Web 5173 / 小程序 dev watch 常驻后台。



### 一、完成内容

- **技术选型**：uni-app（Vue3 + Vite）+ Pinia，编译目标 `mp-weixin`；后端 API 完全复用——一套后端、Web + 小程序双客户端
- **位置**：`miniapp/`（uni-preset-vue#vite 模板起家，未用 uni-ui，全部原生组件 + 自写样式，零额外依赖）
- **7 个页面**（pages.json + tabBar 5 项，图标为 PIL 生成 `tools/gen_tab_icons.py`）：
  - login（登录/注册一体，注册自动登录）
  - workbench（统计四卡/快捷宫格/今日截止/高风险/AI 建议/近 7 天）
  - tasks（筛选 chips、卡片列表、新建/编辑底部弹层、详情含子任务勾选与 AI 拆解草案勾选应用、日期+时间双 picker 组合截止时间）
  - calendar（单日视图+前后翻日+日期 picker、新建日程含冲突拦截提示）
  - planning（目标输入→REPLAN 选项→1.5s 轮询 Agent 进度卡→方案预览→确认/拒绝闭环→历史会话）
  - knowledge（uni.chooseMessageFile 选文件上传→解析状态轮询→详情片段→问答对话框）
  - mine（用户头+成长积分统计+记录列表+资料/偏好编辑弹层+退出）
- **基础设施**：`utils/request.js`（uni.request 封装，401 统一 reLaunch 登录、code!==0 toast、uploadFile）、`api/index.js`（与 Web 端同构）、`stores/user.js`（pinia + uni storage）、`utils/format.js`（复用 Web 端）
- **manifest.json**：`urlCheck: false`（开发期不校验域名）；appid 留空（导入时用测试号）
- **验证**：`build:mp-weixin` 一次通过；`dev:mp-weixin` watch 模式常驻，产物 `miniapp/dist/dev/mp-weixin/`（app.json 7 页齐全、tab 图标已拷贝）

### 二、要点 / 踩坑

1. degit 拉 uni-preset-vue 模板 tar 下载失败会自动回退 git clone，属正常。
2. tabBar 图标必须真实 PNG 文件——用 PIL 画了 5×2 张（81px 透明底，灰/紫两态）。
3. 小程序里 `navigateTo` 不能跳 tabBar 页——工作台跳"AI 规划"必须 `uni.switchTab`。
4. 演示链路：开发者工具导入 `dist/dev/mp-weixin` → 详情→本地设置→勾选"不校验合法域名"→ BASE_URL 是 `localhost:8080`（真机预览需改为电脑局域网 IP 并保证同网）。
5. 登录方案：课程演示用账号密码登录（避开 wx.login/code2session 需要正式 AppID+AppSecret 的门槛）；wx 登录留作扩展点。

### 三、真实 AI 闭环验证（已配置 DEEPSEEK_API_KEY，写入 application-local.yml）

`tools/ai_planning_test.py` 全流程通过：注册→建 2 个任务→发起规划→**4 Agent + 总控 9 秒完成**（DEADLINE 风险解释/STUDY 按章节拆 6 个子任务草案/TIME 排晚上时段且留 10 分钟休息/DECISION 汇总）→方案 PENDING→确认 APPLIED→5 条 AI_PLAN 日程落库→**重复确认幂等（仍 5 条）**。方案质量好：遵守"晚上学习"意图、跨天分配、章节化拆解。
注意：日程实体（entity）序列化时间是 ISO `T` 分隔（如 `2026-12-24T18:00:00`），与 plan_content 里的 `yyyy-MM-dd HH:mm:ss` 不同，前端展示时统一 `.replace('T',' ')`。

**踩坑（用户首次真实使用即暴露）：任务无截止时间 → 规划整体失败。** 根因：StudyAgent 用 `Comparator.comparing(t -> (String) map.getOrDefault("deadline","9999"))` 排序，但 queryTasks 的 map 里 deadline **键存在值为 null**（getOrDefault 对"键存在但值为 null"仍返回 null）→ `compareTo(null)` NPE「Cannot read field value because anotherString is null」，会话置 FAILED。修复：`Comparator.nullsLast` + 顶部任务文案判空。已用「无截止任务+有截止任务」混合场景回归通过（9s FINISHED，方案正常）。教训：**凡是 LLM/工具链路上的排序、比较，一律考虑 null 字段**。

### 四、下次建议

1. 导入微信开发者工具实际点一遍 7 个页面（我只验证到编译+产物层）
2. 注册微信小程序正式 AppID 后填入 manifest.json 的 `mp-weixin.appid`
3. 扩展：wx.login 静默登录（后端加 `/auth/wx-login`，code 换 openid 绑定 user 表）
4. 提交 Git 时注意 `miniapp/node_modules` 已被根 .gitignore 覆盖，确认无遗漏

---

## 2026-12-24 全项目开发：六大模块全部实现 + 端到端验证

### 一、完成内容（单次会话完成整个项目主体）

**后端（Spring Boot 3.5.7，新增约 45 个 Java 文件）：**

1. **安全与用户模块**：`spring-boot-starter-security` + `jjwt 0.12.6`（BCrypt 存储、JWT 签发）；`JwtAuthFilter` + `UserContext`（ThreadLocal，所有归属校验的数据源）；`/auth/register|login|logout`、`/user/profile`、`/user/preferences`（GET/PUT）；注册时自动初始化默认偏好行；未认证统一返回 401 JSON。
2. **任务与日程**：Task/Subtask/Schedule/TaskReminder 四实体；任务分页筛选（类型/状态/优先级/关键词）、逻辑删除、状态机校验（TODO→IN_PROGRESS→COMPLETED，未完成可 CANCELLED）；**风险算法 `RiskCalculator`：R=0.40U+0.35W+0.25P**（U=剩余工作量/剩余时间，W=预计耗时映射，P=100-progress，权重走配置，AI 不改分）；子任务完成自动联动任务进度并重算风险；日程增删改查 + 时间重叠冲突检测；`/workbench/today` 聚合（今日日程/今日截止/近 7 天 DDL/高风险 Top5/统计）。
3. **多 Agent 规划（核心创新点）**：统一 `Agent` 接口 + `AgentContext`/`AgentResult`；`LlmClient`（OpenAI 兼容，RestClient，超时 30s，JSON 模式 + 围栏剥离 + 校验失败即拒绝）；`AgentToolService` 8 个受控工具（5 只读 + 2 草案 + applyPlan 需确认），全部强制 userId 条件；4 个专业 Agent（Deadline 算分解释/Study 拆解草案+风格建议/Time 日程草案/Decision 汇总权衡）；`OrchestratorAgent` 编排（每步持久化 agent_message）+ 方案结构/业务校验（过滤无效 taskId、非法时间、与已有日程或方案内冲突项，写 warnings）；`PlanningService` 异步编排（4 线程池，会话 RUNNING→FINISHED/FAILED）、方案 PENDING，**confirmPlan 单事务写 schedule(AI_PLAN)+子任务且幂等（CONFIRMED/APPLIED 直接返回）**；`/agent/planning`、`sessions`、`plans/{id}/confirm|reject`、`parse-task`、`subtasks/generate`、`daily-advice`（无 Key 降级为规则建议）。
4. **知识库**：PDFBox(PDF)/POI(DOCX/PPTX) 文本提取；上传校验扩展名与 20MB、UUID 存储名防路径穿越；异步解析分块（800 字符/重叠 100）；AI 摘要（无 Key 降级为首段预览）；问答=关键词打分 Top5 检索 + LLM 带引用回答（Qdrant 留作可选扩展）。
5. **目标/项目/成长**：Goal/Project CRUD 与关联校验；目标达成 → GOAL_DONE+20；任务完成 → TASK_DONE+5、截止前完成再 +NO_DELAY+10；`/growth/summary`（总积分/分类计数/最近 20 条）。

**前端（Vue 3 + Element Plus，新增约 20 个文件）：**
- `MainLayout`（顶栏+侧边导航 8 项）、路由守卫（无 token→/login）、`stores/user.js`、`request.js` 401 统一跳转、`api/index.js` 全量接口封装
- 11 个页面：登录/注册（注册自动登录）、工作台（统计卡/NL 快捷创建/今日任务/时间轴/高风险/AI 建议）、任务管理（筛选+详情抽屉+子任务+AI 拆解草案勾选应用+风险解释卡）、日历（日/周/月三视图+新建日程）、AI 规划中心（目标输入→Agent 进度卡轮询→方案预览→确认/拒绝/重规划闭环+历史）、知识库（拖拽上传/状态轮询/摘要/片段/问答对话框）、目标/项目/成长/设置
- Element Plus 图标全局注册；主题色 #5B5BD6

### 二、端到端验证结果（tools/smoke_test.py，35 项全过）

健康检查/401/注册/登录/资料/偏好/任务 CRUD+筛选+风险/子任务联动/数据隔离/日程冲突/工作台聚合/目标+项目+成长积分/Agent 降级/知识库上传解析分块隔离删除——全部 PASS。
前端 `npm run build` 通过；`5173` 代理 `/api` → `8080` 验证连通。

### 三、踩坑（重要）

1. **@MapperScan 指向不存在的包**：原 `@MapperScan("com.timesbuddy.mapper")` 是一期占位，新 mapper 都在模块子包，导致 mapper bean 全部缺失启动失败——已改为显式列出 5 个 mapper 包。
2. **Spring Security + Java 8 时间序列化**：401 入口点里 `new ObjectMapper()` 缺少 jackson-datatype-jsr310，序列化 `Result.timestamp`(LocalDateTime) 直接 500——必须注入 Spring 容器的 ObjectMapper。
3. **`-parameters` 编译参数缺失**：阿里云 initializr 的 compiler 配置没带 `<parameters>true</parameters>`，Spring 6.1+ 解析 `@RequestParam` 参数名失败报 500——pom 已加。
4. **PUT 子任务不能 @Valid**：状态切换请求只带 status，`@NotBlank title` 会误拦——去掉 @Valid，标题判空移到 service。
5. mvn spring-boot:run 被杀后 java 子进程残留（老坑复现）：先 `netstat -ano | findstr :8080` 再 `taskkill /F /PID`。

### 四、当前状态

- MySQL（后台）、后端 8080（后台）、前端 5173（后台）全部在跑，浏览器打开 http://localhost:5173 即可演示
- **AI 功能需要配置 `DEEPSEEK_API_KEY` 环境变量**（JWT 密钥可选 `JWT_SECRET`）后重启后端；未配置时规划/解析/问答均返回友好提示并降级，不会产生脏数据
- 代码未提交 Git（工作树有大量新增文件 + devlog 改动 + backend/frontend .gitignore 未跟踪）

### 五、下次建议

1. 在 GitHub 上把仓库名 `-` 改为 `time-buddy`，`git remote set-url`
2. 提交本次全部代码（分模块提交更清晰）；把三份报告 docx 也放进 `docs/course-materials/`
3. 配置 DEEPSEEK_API_KEY 后跑一次真实 AI 规划闭环（发起→确认→日历看到 AI_PLAN 日程）
4. 测试双账号数据隔离的场景化用例（规格 §11 的 8 个测试场景）
5. 答辩 PPT + 报告四

---

## 2026-12-12 同步 GitHub 仓库 + Git 初始化

### 一、完成内容

1. **本地 `time-buddy` 已成为 git 仓库**并关联远程 `https://github.com/waxingxia-sudo/-`（`main` 分支，已设 upstream）。
2. 同步了同伴推到远程的更新：
   - `README.md`、`deployment/README.md` 重写为团队通用版（**移除了本机路径和 root 密码**，更适合共享；本机密码见本地 `application-local.yml`）
   - 新增 `docs/PROJECT_SPEC.md`（正式项目开发规格说明书）
   - 新增 `docs/course-materials/`：9 张 UML/原型图（用例图、类图、顺序图、状态图、原型图等）+ 2 份 docx（软件需求规格说明书、软件领域调研与需求构思）
3. 除上述文件外，代码部分（前后端、schema 等）与本地完全一致——此前 diff 显示"全部不同"仅是 CRLF/LF 换行符差异。

### 二、注意

- 远程仓库名目前是 `-`（URL 为 `github.com/waxingxia-sudo/-`），建议在 GitHub 上改名为 `time-buddy`，改名后本地执行 `git remote set-url origin <新地址>`。
- `backend/.gitignore`、`frontend/.gitignore` 本地存在但仓库未跟踪，根 `.gitignore` 已覆盖主要忽略规则，影响不大；下次提交可顺手带上。

### 三、下次直接做（第 5 周里程碑：用户模块）

（沿用 2026-10-30 节的清单：注册登录 + JWT + 用户偏好，见下节"六"。）

---

## 2026-10-30 环境搭建 + 第一阶段项目初始化

### 一、开发环境（全部免安装版，位于 `D:\dev`，不影响系统原有 JDK 8）

| 组件 | 版本 | 位置 | 备注 |
| ---- | ---- | ---- | ---- |
| JDK | 17.0.20.1 (Temurin) | `D:\dev\jdk-17.0.20.1+1` | `JAVA_HOME` 已设为用户变量 |
| Maven | 3.9.16 | `D:\dev\apache-maven-3.9.16` | 已配阿里云镜像；用户 PATH 已加 bin |
| MySQL | 8.0.45 | `D:\dev\mysql-8.0.45-winx64` | 免服务模式，`mysql-start.bat` / `mysql-stop.bat` 启停 |
| Node | 24.12.0 | 系统自带 | npm install 用 `--registry=https://registry.npmmirror.com` |

数据库：库名 `timesbuddy`（utf8mb4），root 密码见 `deployment/README.md`（本地开发用）。

### 二、仓库与工程（`time-buddy/`）

1. **目录骨架**：`docs/`（含规格书 project-spec.md）、`frontend/`、`backend/`、`database/`、`deployment/`；根 `.gitignore` 已排除密钥文件、上传目录、target/node_modules。
2. **后端**（Spring Boot 3.5.7 + MyBatis-Plus 3.5.12，阿里云 initializr 生成）：
   - 统一响应 `common/Result.java`（code/message/data/timestamp，成功 code=0）
   - 全局异常 `common/GlobalExceptionHandler.java`（业务/参数校验/404/兜底）
   - 配置：分页插件（MybatisPlusConfig）、createTime/updateTime 自动填充（MyMetaObjectHandler）、CORS（WebConfig）
   - 健康检查 `GET /api/health`（返回应用/数据库状态和数据库时间）
   - 端口 8080，context-path `/api`；文件日志 `backend/logs/backend.log`
   - 数据库密码放 `application-local.yml`（已 gitignore），仓库只留 `application-local.example.yml` 模板
3. **数据库**：`database/schema.sql` 完成规格书 6 节全部 **14 张表**，已导入验证。
4. **前端**（Vite 7 + Vue 3.5 + Element Plus 全量引入 zh-cn + Pinia + Vue Router + Axios + ECharts）：
   - Axios 封装 `src/api/request.js`：统一拦截 code!==0 弹错，token 头占位（JWT 模块时启用）
   - 演示页 `src/views/HomeView.vue`：展示后端/数据库连接状态
   - Vite 代理 `/api` → `http://localhost:8080`

### 三、联调验证结果

- `GET http://localhost:8080/api/health` → `{"code":0,...,"db":"UP","status":"UP"}`
- `GET http://localhost:5173/api/health`（走 Vite 代理）→ 同上，前端全部模块编译 200

### 四、踩坑与解决（重要，避免重复踩）

1. **MyBatis-Plus 3.5.9+ 分页插件被拆分**：`PaginationInnerInterceptor` 不在主包里，pom 必须额外引入 `com.baomidou:mybatis-plus-jsqlparser`（版本与 MP 一致）。
2. **JDBC URL 编码参数**：必须写 `characterEncoding=UTF-8`；写 `utf8mb4` 驱动直接抛 `Unsupported character encoding`（驱动会自动映射到 MySQL 的 utf8mb4）。
3. **Windows 端口残留**：`mvn spring-boot:run` 被强停后 java 子进程残留占 8080。处理：`netstat -ano | findstr :8080` 找 PID → `taskkill /F /PID xxx`。
4. **start.spring.io 已不再生成 Spring Boot 3**（只支持 4.0+），用 `start.aliyun.com` 生成 3.5.7；其模板自带 demos 示例代码和 `<skip>true</skip>`（会禁用 repackage），已删除/修正。
5. 本机 PATH 中 Oracle JDK 8 shim 优先级高，终端 `java -version` 显示 1.8 属正常现象，本项目走 Maven/JAVA_HOME（`mvn -v` 显示 Java 17 即正确）。

### 五、启动方式（速查）

```bash
# 1. 启动 MySQL（若未运行）
D:\dev\mysql-start.bat

# 2. 后端
cd backend && mvn spring-boot:run
#    验证：curl http://localhost:8080/api/health

# 3. 前端
cd frontend && npm run dev
#    验证：浏览器 http://localhost:5173
```

### 六、下次直接做（第 5 周里程碑：用户模块）

1. **数据库**：`user` 表已建好，无需改动。
2. **后端**：
   - 引入 `spring-boot-starter-security` + `jjwt`（0.12.x），JWT 密钥走环境变量（`application-local.yml` 可临时存放，严禁提交）
   - 注册接口 `POST /api/auth/register`：用户名唯一校验、BCrypt 加密存储
   - 登录接口 `POST /api/auth/login`：签发 JWT，返回 token
   - 登出、`GET/PUT /api/user/profile`、`GET/PUT /api/user/preferences`
   - Security 配置：`/api/auth/**` 放行，其余需认证；从 token 解析 userId 的工具类 + 请求上下文（后续所有"数据归属校验"都依赖它）
   - `user_preference` 注册时自动初始化默认行
3. **前端**：登录/注册页、路由守卫（无 token 跳登录）、Pinia 用户 store、request.js 401 处理
4. **验收**：注册→登录→带 token 访问 profile→改偏好，双账号数据隔离留给任务模块再测

### 七、已知限制 / 未完成

- DeepSeek API Key 未配置（第 8 周 AI 能力开发前，放环境变量）
- 前端仅一个演示页，布局（侧边栏/顶栏）随任务管理页一起做
- ~~尚未初始化 Git 仓库~~（2026-12-12 已完成：本地已关联 `github.com/waxingxia-sudo/-`）
