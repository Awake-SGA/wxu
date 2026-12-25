# -*- coding: utf-8 -*-
"""一次性脚本：为 major 为空的导入学生按 id 取模均匀分配专业池（resource 表的 distinct subject）"""
import io
import os
import sys

import pymysql

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")


def main():
    conn = pymysql.connect(host="localhost", port=3306, user="root",
                           password="root", database="edu_recsys", charset="utf8mb4")
    cur = conn.cursor()

    # 专业池：resource 表 distinct subject（兼容逗号拆分后的单个学科，去重排序）
    cur.execute("SELECT DISTINCT subject FROM resource WHERE subject IS NOT NULL AND subject <> ''")
    pool = set()
    for (s,) in cur.fetchall():
        for part in s.replace("，", ",").split(","):
            part = part.strip()
            if part:
                pool.add(part)
    pool = sorted(pool)
    print("major pool size = {}".format(len(pool)))
    if not pool:
        print("FAIL: empty major pool")
        return 1

    # 所有学生（含 admin），按 id 取模；已填写 major 的学生不覆盖
    cur.execute("SELECT id FROM student WHERE major IS NULL OR major = '' ORDER BY id")
    ids = [r[0] for r in cur.fetchall()]
    print("students without major = {}".format(len(ids)))

    updated = 0
    for sid in ids:
        major = pool[(sid - 1) % len(pool)]
        cur.execute("UPDATE student SET major = %s WHERE id = %s AND (major IS NULL OR major = '')",
                    (major, sid))
        updated += cur.rowcount
    conn.commit()

    cur.execute("SELECT COUNT(*) FROM student WHERE major IS NULL OR major = ''")
    left = cur.fetchone()[0]
    cur.execute("SELECT major, COUNT(*) c FROM student GROUP BY major ORDER BY c DESC LIMIT 8")
    print("updated = {}, still empty = {}".format(updated, left))
    for name, c in cur.fetchall():
        print("  {}: {}".format(name, c))
    cur.close()
    conn.close()
    return 0 if left == 0 else 1


if __name__ == "__main__":
    sys.exit(main())