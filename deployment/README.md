# 本地部署说明

## 环境准备

| 组件 | 建议版本 |
|---|---|
| JDK | 17 |
| Maven | 3.9+ |
| Node.js | 20+ |
| npm | 随 Node.js 安装 |
| MySQL | 8.0+ |

## 数据库初始化

创建数据库：

```sql
CREATE DATABASE timesbuddy DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

导入表结构：

```bash
mysql -u root -p timesbuddy < database/schema.sql
```

需要演示数据时，先检查 `database/seed.sql` 内容，再导入。`schema.sql` 包含删除并重建数据表的语句，仅适用于开发数据库。

## 后端启动

macOS / Linux：

```bash
cp backend/src/main/resources/application-local.example.yml backend/src/main/resources/application-local.yml
```

Windows PowerShell：

```powershell
Copy-Item backend/src/main/resources/application-local.example.yml backend/src/main/resources/application-local.yml
```

编辑本地配置中的数据库连接信息，之后执行：

```bash
cd backend
mvn spring-boot:run
```

默认端口 `8080`，上下文路径 `/api`。

## 前端启动

```bash
cd frontend
npm install
npm run dev
```

按终端显示的 Vite 地址访问。

## 检查

```bash
cd frontend && npm run build
cd ../backend && mvn test
```

当前代码以基础工程骨架为主。部署和验收时请以实际存在的页面、Controller、业务实现和测试为准，不要将规格文档中的规划功能视为已交付。
