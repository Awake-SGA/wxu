# 大学生教育资源推荐系统 (edu-recsys)

基于混合协同过滤（UserCF + ItemCF + 内容）与可解释推荐的大学生教育资源推荐系统。

## 技术栈

- 后端：Spring Boot 3.2.x + JDK 17 + Spring Data JPA + MySQL 8.4 + Spring Security 6 + JWT + springdoc-openapi 2.x
- 前端：Vue 3 + Vite + Element Plus + ECharts
- 数据处理：Python 3 + pandas

## 目录结构

```
edu-recsys/
├── backend/                  # Spring Boot 后端
│   └── src/main/
│       ├── java/com/wxu/edurecsys/
│       │   ├── config/       # Security / OpenAPI / 配置属性
│       │   ├── common/       # 统一响应 / 异常
│       │   ├── security/     # JWT
│       │   ├── entity/       # 实体
│       │   ├── repository/   # JPA Repository
│       │   ├── dto/          # 传输对象
│       │   ├── service/      # 业务逻辑
│       │   ├── controller/   # REST 接口
│       │   └── recommender/  # 推荐核心（待实现）
│       └── resources/
│           ├── application.yml
│           └── db/schema.sql
└── docs/                     # 开题报告、技术方案
```

## 已有接口

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| POST | `/api/auth/register` | 公开 | 注册学生 |
| POST | `/api/auth/login` | 公开 | 登录返回 JWT |
| GET | `/api/health` | 登录 | 健康检查 |
| GET | `/api/students/me` | 登录 | 我的信息 |
| PUT | `/api/students/me` | 登录 | 更新我的信息 |
| GET | `/api/students` | ADMIN | 学生列表 |
| GET/POST/PUT/DELETE | `/api/teachers[/{id}]` | 读:登录 / 写:ADMIN | 教师 CRUD |
| GET/POST/PUT/DELETE | `/api/concepts[/{id}]` | 读:登录 / 写:ADMIN | 知识点 CRUD |
| GET | `/api/resources` | 登录 | 分页检索（keyword/type/subject/status） |
| GET/POST/PUT/DELETE | `/api/resources[/{id}]` | 读:登录 / 写:ADMIN | 资源 CRUD |
| GET/PUT | `/api/resources/{id}/concepts` | 读:登录 / 写:ADMIN | 资源知识点关联（全量覆盖） |
| GET/PUT | `/api/resources/{id}/prerequisites` | 读:登录 / 写:ADMIN | 先修关系（全量覆盖） |
| POST | `/api/behaviors` | 登录 | 上报行为（ENROLL/PLAY/ANSWER/FAVORITE） |
| GET | `/api/behaviors/me` | 登录 | 我的行为记录 |
| POST | `/api/ratings` | 登录 | 提交评分（0-5） |
| GET | `/api/ratings/me` | 登录 | 我的评分记录 |

> 默认管理员：`admin / admin123`（首次启动自动创建）。
> 本轮实现了：资源、知识点、先修关系、行为上报、评分、个人资料。下一轮补充：推荐结果接口、管理员基础数据导入/批量操作。

## 前端（Vue3）

```powershell
cd D:\learning\project\wxu\edu-recsys\frontend
npm install
npm run dev
```

浏览器打开 http://127.0.0.1:5173 （Vite 已配置 `/api` 代理到 8080 后端）。

页面：

| 页面 | 路由 | 说明 |
|---|---|---|
| 登录/注册 | `/login` `/register` | 管理员 admin/admin123；MOOC 学生 U_xxx/123456 |
| 为你推荐 | `/recommend` | 离线/实时两种模式、Top-K、推荐理由、三路分值标签、选课/收藏 |
| 资源库 | `/resources` | 关键词/类型/学科检索、分页、选课、评分、详情（知识点+先修） |
| 个人中心 | `/profile` | 资料编辑、我的行为记录 |
| 资源管理（ADMIN） | `/admin/resources` | 资源 CRUD、知识点关联、先修关系维护 |
| 推荐管理（ADMIN） | `/admin/recommend` | 效果统计（学生数/推荐数/解释覆盖率/资源覆盖率）、一键离线重建、覆盖率饼图 |
| 离线评测（ADMIN） | `/admin/evaluation` | 运行对比+消融评测、融合权重网格搜索、柱状图 |

## 本地启动

别人直接使用时，请导入 Release 里的完整数据，不要只建空表。

1. 启动 MySQL 8。
2. 从 https://github.com/Awake-SGA/wxu/releases 下载 `edu_recsys.sql`，然后导入：

```powershell
mysql -u root -p --default-character-set=utf8mb4 -e "source D:/backup/edu_recsys.sql"
```

这份 SQL 已包含 `edu_recsys` 库、表结构和业务数据。导入成功后不要再执行 `backend/src/main/resources/db/schema.sql`，因为该脚本会先删除已有表。

3. 如本机 MySQL 账号不是 `root/root`，修改 `backend/src/main/resources/application.yml` 中的 `username` 和 `password`。
4. 启动后端：

```powershell
cd backend
mvn spring-boot:run
```

5. 启动前端：

```powershell
cd frontend
npm install
npm run dev
```

6. 浏览器打开 http://127.0.0.1:5173 。接口文档：http://localhost:8080/swagger-ui.html

默认账号：管理员 `admin / admin123`；导入学生 `U_xxx / 123456`。

如果只想从空库开始，才执行：

```powershell
mysql -u root -p < backend/src/main/resources/db/schema.sql
```

空库启动后只有管理员账号，推荐页和资源库没有课程数据。

数据来自 MOOCCubeX 公开数据集子集，仅供课程演示和学术研究使用。
