# 大学生教育资源推荐系统

基于混合协同过滤（UserCF + ItemCF + 内容）与可解释推荐的大学生教育资源推荐系统。

代码在 `edu-recsys/`，详细说明见 [edu-recsys/README.md](edu-recsys/README.md)。

## 别人拿到仓库后怎么直接用

业务数据没有放进 Git 仓库，而是作为 Release 附件发布：

- Release 页面：https://github.com/Awake-SGA/wxu/releases
- 数据文件：`edu_recsys.sql`

这份 SQL 已包含建库、表结构和课程、学生、选课、评分、推荐结果等数据。导入后不必再执行 `schema.sql`。`schema.sql` 会先删表，导入成功后再执行会把数据清空。

### 1. 下载数据

打开 https://github.com/Awake-SGA/wxu/releases ，下载最新 Release 里的 `edu_recsys.sql`。

### 2. 导入 MySQL

先启动 MySQL 8，再按实际路径执行。下面以 Windows 为例：

```powershell
mysql -u root -p --default-character-set=utf8mb4 -e "source D:/backup/edu_recsys.sql"
```

如果 `mysql` 不在 PATH 里，把命令换成 `mysql.exe` 的完整路径。账号密码不是 `root` 时，导入后还要改后端配置。

### 3. 检查导入结果

```powershell
mysql -u root -p -e "USE edu_recsys; SELECT COUNT(*) AS students FROM student; SELECT COUNT(*) AS resources FROM resource; SELECT COUNT(*) AS behaviors FROM behavior;"
```

正常情况下大约有 8000 名学生、543 门课程。

### 4. 修改数据库配置

打开 `edu-recsys/backend/src/main/resources/application.yml`，按本机 MySQL 修改：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/edu_recsys?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false
    username: root
    password: root
```

### 5. 启动项目

```powershell
cd edu-recsys/backend
mvn spring-boot:run
```

另开一个终端：

```powershell
cd edu-recsys/frontend
npm install
npm run dev
```

浏览器打开 http://127.0.0.1:5173 。

默认账号：

- 管理员：`admin / admin123`
- 导入学生：`U_xxx / 123456`，例如 `U_1547 / 123456`

## 数据来源

演示数据来自清华大学 THU-KEG 公开发布的 MOOCCubeX 数据集子集，仅供课程演示和学术研究使用。使用时请引用：

> Yu J, Wang Y, Zhong Q, et al. MOOCCubeX: A Large Knowledge-centered Repository for Adaptive Learning in MOOCs. CIKM, 2021.
