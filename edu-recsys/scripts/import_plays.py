# -*- coding: utf-8 -*-
"""把 plays.csv 中的 PLAY 行为导入 behavior 表（不清理已有数据，幂等）"""
import argparse
import csv
import io
import os
import sys

import pymysql

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")


def main():
    base = os.path.dirname(os.path.abspath(__file__))
    ap = argparse.ArgumentParser()
    ap.add_argument("--input", default=os.path.join(base, "output", "plays.csv"))
    ap.add_argument("--host", default="localhost")
    ap.add_argument("--port", type=int, default=3306)
    ap.add_argument("--user", default="root")
    ap.add_argument("--password", default="root")
    ap.add_argument("--db", default="edu_recsys")
    args = ap.parse_args()

    conn = pymysql.connect(host=args.host, port=args.port, user=args.user,
                           password=args.password, database=args.db, charset="utf8mb4")
    cur = conn.cursor()
    cur.execute("DELETE FROM behavior WHERE action = 'PLAY'")
    print("cleared existing PLAY rows")

    batch = []
    total = 0
    with open(args.input, encoding="utf-8", newline="") as f:
        for r in csv.DictReader(f):
            batch.append((int(r["student_id"]), int(r["resource_id"]), r["action"],
                          float(r["value"]), r["created_at"]))
            total += 1
            if len(batch) >= 5000:
                cur.executemany(
                    "INSERT INTO behavior (student_id, resource_id, action, value, created_at) "
                    "VALUES (%s, %s, %s, %s, %s)", batch)
                batch.clear()
    if batch:
        cur.executemany(
            "INSERT INTO behavior (student_id, resource_id, action, value, created_at) "
            "VALUES (%s, %s, %s, %s, %s)", batch)
    conn.commit()
    print(f"inserted PLAY rows: {total}")
    cur.execute("SELECT action, COUNT(*) FROM behavior GROUP BY action")
    for action, cnt in cur.fetchall():
        print(f"  {action}: {cnt}")
    cur.close()
    conn.close()


if __name__ == "__main__":
    main()
