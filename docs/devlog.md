# 时序搭子 · 开发日志

> 每次开发会话结束更新一节。格式：日期 / 完成内容 / 踩坑 / 当前状态 / 下一步。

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
- 尚未初始化 Git 仓库（团队协作前需 `git init` + 推到远程）
