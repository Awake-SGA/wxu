import csv, json, io, sys, os
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")

base = r"D:\tools\downloads\mooccubex"
outdir = r"D:\learning\project\wxu\edu-recsys\scripts\output"

# 1. Reconstruct same resource mapping as subset script
labeled = {}
for line in open(os.path.join(base, "course-field.json"), encoding="utf-8"):
    line = line.strip()
    if not line: continue
    o = json.loads(line)
    labeled[int(o["course_id"])] = o.get("field") or []

courses = {}
for line in open(os.path.join(base, "course.json"), encoding="utf-8"):
    o = json.loads(line)
    courses[int(o["id"][2:])] = o

course_concepts = set()
for line in open(os.path.join(base, "concept-course.txt"), encoding="utf-8"):
    p = line.strip().split("\t")
    if len(p) == 2:
        course_concepts.add(int(p[1][2:]))

resource_ids = sorted(c for c in labeled if c in courses and c in course_concepts)
cid2rid = {c: i+1 for i, c in enumerate(resource_ids)}
print("resource mapping size:", len(cid2rid))

# 2. video_id -> course resource id, and total videos per course
video2rid = {}
course_video_total = {}
for c in resource_ids:
    rid = cid2rid[c]
    cnt = 0
    for r in courses[c].get("resource") or []:
        vid = str(r.get("resource_id", ""))
        if vid.startswith("V_"):
            video2rid[vid] = rid
            cnt += 1
    course_video_total[rid] = cnt
print("video->resource entries:", len(video2rid), "courses with videos:", sum(1 for v in course_video_total.values() if v > 0))

# 3. sampled users
uid2sid = {}
for r in csv.DictReader(open(os.path.join(outdir, "users.csv"), encoding="utf-8")):
    uid2sid[r["username"]] = int(r["id"])
print("sampled users:", len(uid2sid))

import pickle
with open(r"D:\tools\downloads\mooccubex\video_map.pkl", "wb") as f:
    pickle.dump({"video2rid": video2rid, "course_video_total": course_video_total, "uid2sid": uid2sid}, f)
print("mapping saved")
