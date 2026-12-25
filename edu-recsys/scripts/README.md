# MOOCCubeX 数据集子集化与导入

## 数据来源

清华大学 THU-KEG 公开数据集 **MOOCCubeX**（学堂在线真实数据）：

- 项目：https://github.com/THU-KEG/MOOCCubeX
- 数据下载：`https://lfs.aminer.cn/misc/moocdata/data/mooccube2/`

本项目使用以下文件（选课行为线）：

| 文件 | 大小 | 用途 |
|---|---|---|
| `entities/course.json` | 43M | 课程信息、学科领域、资源条目 |
| `entities/teacher.json` | 8.7M | 教师信息 |
| `relations/course-teacher.txt` | 1.5M | 课程-教师对应 |
| `relations/course-field.json` | 62K | 人工标注学科领域 |
| `relations/concept-course.txt` | 19M | 课程-知识点关联 |
| `prerequisites/cs.json` | 90M | 计算机领域知识点先修关系 |
| `entities/user.json` | 770M | 学生画像 + 选课记录 + 选课时间 |

> 未使用的行为文件（`user-video.json` 3G、`user-problem.json` 21G、`comment.json` 2.1G）因下载速度约 0.2MB/s，本次不纳入。

## 脚本用法

### 1. 子集化

```powershell
cd D:\learning\project\wxu\edu-recsys\scripts
python subset_mooccubex.py --input D:\tools\downloads\mooccubex --output output
```

参数：

| 参数 | 默认 | 说明 |
|---|---|---|
| `--sample-users` | 8000 | 抽样学生数 |
| `--min-enroll-per-user` | 5 | 学生至少选了多少门资源池内课程 |
| `--min-course-per-concept` | 2 | 知识点至少被多少门课程引用 |
| `--seed` | 2026 | 随机种子（可复现） |

### 2. 导入 MySQL

```powershell
python import_to_mysql.py --host localhost --port 3306 --user root --password root --db edu_recsys
```

> 导入会清空业务表；学生初始密码统一为 `123456`（bcrypt 存储）。`admin` 管理员由后端启动时自动重建。
> 需要 `pip install pymysql bcrypt`。

## 输出文件与表映射

| CSV | MySQL 表 | 说明 |
|---|---|---|
| `teachers.csv` | `teacher` | 教师 |
| `resources.csv` | `resource` | 课程资源（`type=COURSE`），`subject` 为学科领域逗号分隔 |
| `concepts.csv` | `concept` | 知识点（从 `K_{名称}_{领域}` 解析） |
| `resource_concepts.csv` | `resource_concept` | 课程-知识点，`weight = 1 / ln(1 + 引用课程数)` |
| `resource_prerequisites.csv` | `resource_prerequisite` | 课程级先修关系（由知识点先修关系推断，置信度过滤） |
| `users.csv` | `student` | 学生（`username = U_xxx` 原 ID） |
| `behaviors.csv` | `behavior` | 选课行为（`action=ENROLL`, `value=1.0`），带真实选课时间 |
| `meta.json` | — | 统计信息（供论文引用） |

## 子集统计（论文可引用）

| 指标 | 数值 |
|---|---|
| 课程资源 | 543 门（有学科标注 ∩ 有课程详情 ∩ 有知识点） |
| 知识点 | 37,825 个（至少被 2 门课程引用） |
| 课程-知识点关联 | 115,089 条 |
| 学生 | 8,000 人（从 153,219 个活跃用户中按种子 2026 随机抽样） |
| 选课行为 | 76,936 条（时间跨度 2019-08 ~ 2020-12） |
| 课程级先修关系 | 411 条（由 cs.json 知识点先修对推断，去除有向环） |
| 评分矩阵密度 | 1.77%（稀疏度 98.23%） |

## 学科分布

课程池为"有学科领域标注"的 543 门课，覆盖 82 个学科（教育部 1997 学科目录），其中计算机科学与技术 63 门、数学 21 门、物理学 20 门、外国语言文学 34 门等。
