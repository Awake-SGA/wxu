# -*- coding: utf-8 -*-
"""
MOOCCubeX 子集化脚本（选课行为线）

输入：原始 MOOCCubeX 文件（默认 D:\tools\downloads\mooccubex）
输出：edu-recsys 子集 CSV（默认 scripts\output）

筛选规则：
1. 资源池 = course-field.json 有学科标注 ∩ course.json ∩ concept-course.txt 有知识点关联
2. 学生池 = 在资源池内选课数 >= MIN_ENROLL_PER_USER（默认 5）的用户中随机抽样 SAMPLE_USERS（默认 5000）
3. 知识点裁剪 = 保留在资源池内被至少 MIN_COURSE_PER_CONCEPT（默认 2）门课程引用的知识点
4. 行为 = 抽样用户在资源池内的选课记录（enroll_time 为时间戳）

输出 CSV：
  teachers.csv               教师
  resources.csv              课程资源（type=COURSE）
  concepts.csv               知识点
  resource_concepts.csv      课程-知识点关联（weight = 1 / 归一化频次）
  users.csv                  学生（科学上网脱敏后的 U_xxx 作为 username）
  behaviors.csv              选课行为（ENROLL）
  resource_prerequisites.csv 课程级先修关系（由知识点先修关系推断）
  meta.json                  统计信息（供论文引用）
"""
import argparse
import collections
import csv
import json
import os
import random
import sys
import io

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")

DEFAULT_INPUT = r"D:\tools\downloads\mooccubex"
DEFAULT_OUTPUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "output")


def read_jsonl(path):
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line:
                continue
            try:
                yield json.loads(line)
            except json.JSONDecodeError:
                continue


def parse_concept(cid):
    """K_{name}_{field} -> (name, field)"""
    body = cid[2:] if cid.startswith("K_") else cid
    if "_" in body:
        name, field = body.rsplit("_", 1)
        return name, field
    return body, ""


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--input", default=DEFAULT_INPUT)
    ap.add_argument("--output", default=DEFAULT_OUTPUT)
    ap.add_argument("--sample-users", type=int, default=8000)
    ap.add_argument("--min-enroll-per-user", type=int, default=5)
    ap.add_argument("--min-course-per-concept", type=int, default=2)
    ap.add_argument("--seed", type=int, default=2026)
    args = ap.parse_args()

    inp, out = args.input, args.output
    os.makedirs(out, exist_ok=True)

    # ---------- 1. 学科标注 ----------
    labeled = {}
    for o in read_jsonl(os.path.join(inp, "course-field.json")):
        labeled[int(o["course_id"])] = o.get("field") or []
    print(f"[1] labeled courses: {len(labeled)}")

    # ---------- 2. course.json ----------
    courses = {}
    for o in read_jsonl(os.path.join(inp, "course.json")):
        courses[int(o["id"][2:])] = o
    print(f"[2] courses in course.json: {len(courses)}")

    # ---------- 3. concept-course ----------
    course_concepts = collections.defaultdict(list)
    with open(os.path.join(inp, "concept-course.txt"), encoding="utf-8") as f:
        for line in f:
            p = line.strip().split("\t")
            if len(p) == 2:
                course_concepts[int(p[1][2:])].append(p[0])
    print(f"[3] courses with concepts: {len(course_concepts)}")

    # ---------- 4. 资源池 ----------
    resource_ids = sorted(c for c in labeled if c in courses and c in course_concepts)
    resource_set = set(resource_ids)
    print(f"[4] resource pool (labeled ∩ course ∩ concepts): {len(resource_ids)}")

    # 知识点裁剪：被 >= K 门资源引用
    concept_course_count = collections.Counter()
    for c in resource_ids:
        for k in set(course_concepts[c]):
            concept_course_count[k] += 1
    kept_concepts = {k for k, v in concept_course_count.items()
                     if v >= args.min_course_per_concept}
    print(f"[4a] concepts total={len(concept_course_count)}, "
          f"kept(>= {args.min_course_per_concept} courses)={len(kept_concepts)}")

    # ---------- 5. 处理 teacher ----------
    teachers = {}
    for o in read_jsonl(os.path.join(inp, "teacher.json")):
        tids = int(o["id"][2:])
        teachers[tids] = {
            "name": o.get("name") or "",
            "org": o.get("org_name") or "",
        }
    # course-teacher.txt: 一门课多个教师，取第一个
    course_teacher = {}
    with open(os.path.join(inp, "course-teacher.txt"), encoding="utf-8") as f:
        for line in f:
            p = line.strip().split("\t")
            if len(p) == 2:
                c = int(p[0][2:])
                if c in resource_set and c not in course_teacher:
                    t = int(p[1][2:]) if p[1].startswith("T_") else None
                    if t is not None and t in teachers:
                        course_teacher[c] = t
    print(f"[5] resources with teacher: {len(course_teacher)}")

    # ---------- 6. 学生抽样 ----------
    # 主题抽前扫一遍：记录用户在资源池内的选课数和选课时间
    candidate_users = []
    for o in read_jsonl(os.path.join(inp, "user.json")):
        uid = o["id"]
        course_order = o.get("course_order") or []
        enroll_time = o.get("enroll_time") or []
        if len(course_order) != len(enroll_time):
            continue
        matched = [(c, t) for c, t in zip(course_order, enroll_time) if c in resource_set]
        if len(matched) >= args.min_enroll_per_user:
            candidate_users.append((uid, o.get("school") or "", matched))
    print(f"[6] candidate users (>= {args.min_enroll_per_user} enrolls): {len(candidate_users)}")

    rnd = random.Random(args.seed)
    sampled = rnd.sample(candidate_users, min(args.sample_users, len(candidate_users)))
    sampled.sort(key=lambda x: int(x[0][2:]))
    print(f"[6a] sampled users: {len(sampled)}")

    # ---------- 7. 写文件 ----------
    # teachers.csv
    used_teachers = sorted(set(course_teacher.values()))
    t_index = {tid: i + 1 for i, tid in enumerate(used_teachers)}
    with open(os.path.join(out, "teachers.csv"), "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["id", "name", "org_name"])
        for tid in used_teachers:
            w.writerow([t_index[tid], teachers[tid]["name"], teachers[tid]["org"]])

    # resources.csv
    r_index = {c: i + 1 for i, c in enumerate(resource_ids)}
    with open(os.path.join(out, "resources.csv"), "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["id", "title", "type", "subject", "description", "teacher_id"])
        for c in resource_ids:
            o = courses[c]
            fields = labeled.get(c) or []
            desc = (o.get("about") or "").replace("\r", " ").replace("\n", " ")[:450]
            w.writerow([
                r_index[c],
                o.get("name") or f"C_{c}",
                "COURSE",
                ",".join(fields),
                desc,
                t_index.get(course_teacher.get(c), "")
            ])

    # concepts.csv + resource_concepts.csv
    c_index = {}
    c_id = 0
    kept_concepts_sorted = sorted(kept_concepts)
    for k in kept_concepts_sorted:
        c_id += 1
        c_index[k] = c_id
    with open(os.path.join(out, "concepts.csv"), "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["id", "name", "subject"])
        for k in kept_concepts_sorted:
            name, field = parse_concept(k)
            w.writerow([c_index[k], name, field])

    # 权重：同一课程内知识点按 TF-IDF 的简单形式 weight = 1 / log(1 + 引用课程数)
    import math
    with open(os.path.join(out, "resource_concepts.csv"), "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["resource_id", "concept_id", "weight"])
        rows = 0
        for c in resource_ids:
            seen = set()
            for k in course_concepts[c]:
                if k not in c_index or k in seen:
                    continue
                seen.add(k)
                df = concept_course_count[k]
                weight = round(1.0 / math.log(1 + df), 4)
                w.writerow([r_index[c], c_index[k], weight])
                rows += 1
    print(f"[7a] resource_concepts rows: {rows}")

    # users.csv + behaviors.csv
    u_index = {}
    with open(os.path.join(out, "users.csv"), "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["id", "username", "school"])
        for i, (uid, school, _) in enumerate(sampled):
            u_index[uid] = i + 1
            w.writerow([u_index[uid], uid, school])

    behavior_rows = 0
    with open(os.path.join(out, "behaviors.csv"), "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["student_id", "resource_id", "action", "value", "created_at"])
        for uid, school, matched in sampled:
            sid = u_index[uid]
            for c, t in matched:
                ts = (t or "").replace("T", " ")
                if len(ts) < 19:
                    ts = "2020-01-01 00:00:00"
                ts = ts[:19]
                w.writerow([sid, r_index[c], "ENROLL", 1.0, ts])
                behavior_rows += 1
    print(f"[7b] behaviors rows: {behavior_rows}")

    # ---------- 8. 课程级先修关系推断 ----------
    # 来源：prerequisites-cs.json 中 ground_truth=1 的知识点对（c1 -> c2）
    # 若课程 A 包含 c1 且课程 B 包含 c2，则记 A 为 B 的先修，置信度 = 命中对数 / sqrt(min(两课程知识点数))
    course_concept_names = {}
    for c in resource_ids:
        names = {parse_concept(k)[0] for k in course_concepts[c]}
        course_concept_names[c] = names

    concept_to_courses = collections.defaultdict(list)
    for c in resource_ids:
        for k in set(course_concepts[c]):
            if k in c_index:
                nm = parse_concept(k)[0]
                concept_to_courses[nm].append(c)

    prereq_pairs = collections.Counter()
    prereq_path = os.path.join(inp, "prerequisites-cs.json")
    if os.path.exists(prereq_path):
        for o in read_jsonl(prereq_path):
            if o.get("ground_truth") != 1:
                continue
            c1, c2 = o.get("c1"), o.get("c2")
            if not c1 or not c2:
                continue
            for ca in concept_to_courses.get(c1, []):
                for cb in concept_to_courses.get(c2, []):
                    if ca != cb:
                        prereq_pairs[(ca, cb)] += 1

    # 归一化置信度：pair 命中数 / sqrt(min(两课程知识点数))
    # 先修关系应有向无环：若 (A,B) 与 (B,A) 同时出现则只保留命中数更高的一方，相等则双向丢弃
    def resolve(a, b):
        ab = prereq_pairs.get((a, b), 0)
        ba = prereq_pairs.get((b, a), 0)
        if ab > ba:
            return ab
        if ba > ab:
            return 0
        return 0

    prereq_rows = 0
    written = set()
    with open(os.path.join(out, "resource_prerequisites.csv"), "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["resource_id", "prerequisite_id", "confidence"])
        for (ca, cb), hits in prereq_pairs.most_common():
            if (ca, cb) in written:
                continue
            effective = resolve(ca, cb)
            if effective == 0:
                continue
            denom = math.sqrt(min(len(course_concept_names[ca]), len(course_concept_names[cb])))
            conf = min(1.0, round(effective / denom, 4))
            if conf < 0.05:
                continue
            written.add((ca, cb))
            w.writerow([r_index[cb], r_index[ca], conf])
            prereq_rows += 1
    print(f"[8] resource_prerequisites rows: {prereq_rows}")

    # ---------- 9. meta.json ----------
    active_users = len(sampled)
    n_res = len(resource_ids)
    density = behavior_rows / (active_users * n_res) if active_users and n_res else 0
    meta = {
        "source": "MOOCCubeX (THU-KEG) entities/course.json + course-field.json + user.json + concept-course.txt",
        "resource_count": n_res,
        "concept_count": len(kept_concepts_sorted),
        "resource_concept_links": rows,
        "user_count": active_users,
        "behavior_count": behavior_rows,
        "prerequisite_count": prereq_rows,
        "rating_density": round(density, 6),
        "sparsity": round(1 - density, 6),
        "sample_seed": args.seed,
        "min_enroll_per_user": args.min_enroll_per_user,
        "min_course_per_concept": args.min_course_per_concept,
        "users_pool_size": len(candidate_users),
    }
    with open(os.path.join(out, "meta.json"), "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, indent=2)
    print("[9] meta:", json.dumps(meta, ensure_ascii=False))


if __name__ == "__main__":
    main()
