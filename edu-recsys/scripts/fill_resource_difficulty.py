# -*- coding: utf-8 -*-
"""一次性脚本：为资源补全 difficulty(1-5) 与 min_grade(1-4)，用于前端「难度 / 年级适配」展示。
规则（启发式）：
- difficulty 依据知识点数量分位：<=50->1, <=120->2, <=300->3, <=800->4, 其余->5
- min_grade 依据 difficulty 映射：1->1, 2->1, 3->2, 4->3, 5->4
"""
import io, sys
import pymysql

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")

conn = pymysql.connect(host="localhost", port=3306, user="root",
                       password="root", database="edu_recsys", charset="utf8mb4")
cur = conn.cursor()

cur.execute("""
    SELECT r.id, COALESCE(rc.cnt, 0) AS cnt
    FROM resource r
    LEFT JOIN (SELECT resource_id, COUNT(*) cnt FROM resource_concept GROUP BY resource_id) rc
      ON rc.resource_id = r.id
    ORDER BY r.id
""")
rows = cur.fetchall()
updated = 0
for rid, cnt in rows:
    if cnt <= 50:
        diff = 1
    elif cnt <= 120:
        diff = 2
    elif cnt <= 300:
        diff = 3
    elif cnt <= 800:
        diff = 4
    else:
        diff = 5
    min_grade = {1: 1, 2: 1, 3: 2, 4: 3, 5: 4}[diff]
    cur.execute("UPDATE resource SET difficulty=%s, min_grade=%s WHERE id=%s AND (difficulty IS NULL OR min_grade IS NULL)",
                (diff, min_grade, rid))
    updated += cur.rowcount
conn.commit()
cur.execute("SELECT difficulty, COUNT(*) FROM resource GROUP BY difficulty ORDER BY difficulty")
print("updated", updated, "distribution:", cur.fetchall())
cur.execute("SELECT min_grade, COUNT(*) FROM resource GROUP BY min_grade ORDER BY min_grade")
print("min_grade distribution:", cur.fetchall())
cur.close(); conn.close()