# -*- coding: utf-8 -*-
"""
解析分段下载的 user-video.json，生成 PLAY 行为 CSV（只保留抽样学生、资源池课程的视频）

说明：user-video.json 中的 video_id 与 course.json 的 video_id 属不同开课批次，
需经 video_id -> ccid（video_id-ccid.txt）-> 资源池 ccid 映射到课程资源。

输出: scripts/output/plays.csv (student_id, resource_id, action, value, created_at)
  value      = 该学生在该课程观看过的视频数 / 该课程视频总数（截断 1.0）
  created_at = 该学生-课程最早观看时间
"""
import csv
import io
import json
import os
import pickle
import re
import sys
from collections import defaultdict
from datetime import datetime

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")

RANGE_DIR = r"D:\tools\downloads\mooccubex\video_ranges"
MAP_PKL = r"D:\tools\downloads\mooccubex\video_map.pkl"
CCID_FILE = r"D:\tools\downloads\mooccubex\video_id-ccid.txt"
OUT_CSV = os.path.join(os.path.dirname(os.path.abspath(__file__)), "output", "plays.csv")

UID_RE = re.compile(r'"user_id": "U_(\d+)"\}\s*$')
VID_RE = re.compile(r'"video_id": "(V_\d+)"')
TS_RE = re.compile(r'"local_start_time": (\d+)')


def load_video_map():
    with open(MAP_PKL, "rb") as f:
        m = pickle.load(f)
    pool = m["video2rid"]
    vid2ccid = {}
    with open(CCID_FILE, encoding="utf-8", errors="ignore") as f:
        for line in f:
            p = line.strip().split("\t")
            if len(p) == 2:
                vid2ccid[p[0]] = p[1]
    pool_ccids = {}
    for v, rid in pool.items():
        c = vid2ccid.get(v)
        if c:
            pool_ccids[c] = rid
    vid2rid = {}
    for v, c in vid2ccid.items():
        if c in pool_ccids:
            vid2rid[v] = pool_ccids[c]
    print(f"vid2ccid={len(vid2ccid)}, pool_ccids={len(pool_ccids)}, vid2rid={len(vid2rid)}")
    return vid2rid, m


def iter_lines():
    files = [f for f in os.listdir(RANGE_DIR) if f.endswith(".part")]
    groups = defaultdict(list)
    for fn in files:
        m = re.match(r"r(\d+)_(\d+)\.part$", fn)
        if m:
            groups[int(m.group(1))].append((int(m.group(2)), fn))
    for ri in sorted(groups):
        carry = ""
        for _, fn in sorted(groups[ri]):
            with open(os.path.join(RANGE_DIR, fn), encoding="utf-8", errors="ignore") as f:
                data = carry + f.read()
            lines = data.split("\n")
            carry = lines[-1]
            for line in lines[:-1]:
                yield line.strip()
        if carry.strip():
            yield carry.strip()


def main():
    vid2rid, m = load_video_map()
    uid2sid = m["uid2sid"]
    course_video_total = m["course_video_total"]

    watched = defaultdict(set)
    earliest = {}
    parsed = 0
    matched = set()

    for line in iter_lines():
        if not line.startswith('{"seq"'):
            continue
        mm = UID_RE.search(line)
        if not mm:
            continue
        parsed += 1
        uid = "U_" + mm.group(1)
        sid = uid2sid.get(uid)
        if sid is None:
            continue
        matched.add(uid)
        # 逐 video 块解析（避免整行 json.loads 大对象开销）
        # 用 split 定位每个 "video_id" 及其后的 segment 时间
        if "video_id" not in line:
            continue
        obj = None
        try:
            obj = json.loads(line)
        except json.JSONDecodeError:
            continue
        for item in obj.get("seq") or []:
            vid = item.get("video_id")
            if not vid:
                continue
            rid = vid2rid.get(vid)
            if rid is None:
                continue
            key = (sid, rid)
            watched[key].add(vid)
            for seg in item.get("segment") or []:
                ts = seg.get("local_start_time")
                if ts:
                    ts_ms = int(ts * 1000)
                    old = earliest.get(key)
                    if old is None or ts_ms < old:
                        earliest[key] = ts_ms

    print(f"parsed user lines: {parsed}, matched sampled users: {len(matched)}")
    print(f"student-course pairs watched: {len(watched)}")

    os.makedirs(os.path.dirname(OUT_CSV), exist_ok=True)
    rows = 0
    with open(OUT_CSV, "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["student_id", "resource_id", "action", "value", "created_at"])
        for (sid, rid), vids in watched.items():
            total = course_video_total.get(rid, 0)
            progress = 1.0 if total <= 0 else min(1.0, len(vids) / total)
            ts_ms = earliest.get((sid, rid))
            d = datetime.fromtimestamp(ts_ms / 1000.0) if ts_ms else datetime(2020, 1, 1)
            w.writerow([sid, rid, "PLAY", round(progress, 4), d.strftime("%Y-%m-%d %H:%M:%S")])
            rows += 1
    print(f"wrote {rows} PLAY rows -> {OUT_CSV}")


if __name__ == "__main__":
    main()