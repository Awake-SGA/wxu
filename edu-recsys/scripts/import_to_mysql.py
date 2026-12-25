# -*- coding: utf-8 -*-
"""
将 subset_mooccubex.py 生成的 CSV 导入 MySQL（edu_recsys 库）

用法（先确保 MySQL 已启动）：
    python import_to_mysql.py --host localhost --port 3306 --user root --password root --db edu_recsys

导入前会清空业务表（保留 admin 账号）。
学生初始密码统一为 123456（bcrypt 存储）。
"""
import argparse
import csv
import io
import os
import sys

import bcrypt
import pymysql

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")


def read_csv(path):
    with open(path, encoding="utf-8", newline="") as f:
        yield from csv.DictReader(f)


def main():
    base_dir = os.path.dirname(os.path.abspath(__file__))
    ap = argparse.ArgumentParser()
    ap.add_argument("--input", default=os.path.join(base_dir, "output"))
    ap.add_argument("--host", default="localhost")
    ap.add_argument("--port", type=int, default=3306)
    ap.add_argument("--user", default="root")
    ap.add_argument("--password", default="root")
    ap.add_argument("--db", default="edu_recsys")
    ap.add_argument("--default-password", default="123456")
    args = ap.parse_args()
    inp = args.input

    conn = pymysql.connect(
        host=args.host, port=args.port, user=args.user, password=args.password,
        database=args.db, charset="utf8mb4", autocommit=False,
        cursorclass=pymysql.cursors.DictCursor,
    )
    cur = conn.cursor()

    try:
        # ---- 清空业务表（学生全部清空，admin 由后端启动时 AdminInitializer 自动重建） ----
        cur.execute("SET FOREIGN_KEY_CHECKS = 0")
        for t in ["recommendation", "resource_prerequisite", "rating", "behavior",
                  "resource_concept", "concept", "resource", "teacher", "student"]:
            cur.execute(f"TRUNCATE TABLE {t}")
        cur.execute("SET FOREIGN_KEY_CHECKS = 1")

        # ---- 教师 ----
        teachers = list(read_csv(os.path.join(inp, "teachers.csv")))
        cur.executemany(
            "INSERT INTO teacher (id, name, org_name) VALUES (%s, %s, %s)",
            [(int(r["id"]), r["name"], r["org_name"] or None) for r in teachers],
        )
        print(f"teacher: {len(teachers)}")

        # ---- 资源 ----
        resources = list(read_csv(os.path.join(inp, "resources.csv")))
        cur.executemany(
            "INSERT INTO resource (id, title, type, subject, description, teacher_id, status, created_at) "
            "VALUES (%s, %s, %s, %s, %s, %s, 1, NOW())",
            [(int(r["id"]), r["title"], r["type"], r["subject"] or None,
              r["description"] or None,
              int(r["teacher_id"]) if r["teacher_id"] else None) for r in resources],
        )
        print(f"resource: {len(resources)}")

        # ---- 知识点 ----
        concepts = list(read_csv(os.path.join(inp, "concepts.csv")))
        cur.executemany(
            "INSERT INTO concept (id, name, subject) VALUES (%s, %s, %s)",
            [(int(r["id"]), r["name"], r["subject"] or None) for r in concepts],
        )
        print(f"concept: {len(concepts)}")

        # ---- 资源-知识点 ----
        rc = list(read_csv(os.path.join(inp, "resource_concepts.csv")))
        batch = []
        for i, r in enumerate(rc, 1):
            batch.append((int(r["resource_id"]), int(r["concept_id"]), float(r["weight"])))
            if len(batch) >= 5000:
                cur.executemany(
                    "INSERT INTO resource_concept (resource_id, concept_id, weight) VALUES (%s, %s, %s)",
                    batch)
                batch.clear()
        if batch:
            cur.executemany(
                "INSERT INTO resource_concept (resource_id, concept_id, weight) VALUES (%s, %s, %s)",
                batch)
        print(f"resource_concept: {len(rc)}")

        # ---- 先修关系 ----
        prereq = list(read_csv(os.path.join(inp, "resource_prerequisites.csv")))
        cur.executemany(
            "INSERT INTO resource_prerequisite (resource_id, prerequisite_id, confidence) "
            "VALUES (%s, %s, %s)",
            [(int(r["resource_id"]), int(r["prerequisite_id"]), float(r["confidence"]))
             for r in prereq],
        )
        print(f"resource_prerequisite: {len(prereq)}")

        # ---- 学生 ----
        users = list(read_csv(os.path.join(inp, "users.csv")))
        hashed = bcrypt.hashpw(args.default_password.encode("utf-8"), bcrypt.gensalt(rounds=10)).decode("utf-8")
        cur.executemany(
            "INSERT INTO student (id, username, password, real_name, major, grade, interest_tags, role, status, created_at) "
            "VALUES (%s, %s, %s, %s, NULL, NULL, NULL, 'STUDENT', 1, NOW())",
            [(int(r["id"]), r["username"], hashed, r["username"]) for r in users],
        )
        print(f"student: {len(users)} (初始密码: {args.default_password})")

        # ---- 行为 ----
        behaviors = list(read_csv(os.path.join(inp, "behaviors.csv")))
        batch = []
        for r in behaviors:
            ts = r["created_at"] or "2020-01-01 00:00:00"
            batch.append((int(r["student_id"]), int(r["resource_id"]), r["action"],
                          float(r["value"]), ts))
            if len(batch) >= 5000:
                cur.executemany(
                    "INSERT INTO behavior (student_id, resource_id, action, value, created_at) "
                    "VALUES (%s, %s, %s, %s, %s)", batch)
                batch.clear()
        if batch:
            cur.executemany(
                "INSERT INTO behavior (student_id, resource_id, action, value, created_at) "
                "VALUES (%s, %s, %s, %s, %s)", batch)
        print(f"behavior: {len(behaviors)}")

        # ---- 重置自增（保持与导入数据一致） ----
        cur.execute("ALTER TABLE teacher AUTO_INCREMENT = %s", (len(teachers) + 1,))
        cur.execute("ALTER TABLE resource AUTO_INCREMENT = %s", (len(resources) + 1,))
        cur.execute("ALTER TABLE concept AUTO_INCREMENT = %s", (len(concepts) + 1,))
        cur.execute("ALTER TABLE student AUTO_INCREMENT = %s", (len(users) + 1,))

        conn.commit()
        print("导入完成 ✅")
    except Exception as e:
        conn.rollback()
        print("导入失败，已回滚:", repr(e))
        raise
    finally:
        cur.close()
        conn.close()


if __name__ == "__main__":
    main()
