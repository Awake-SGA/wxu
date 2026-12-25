import csv, io, sys
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")
known = []
for line in open(r"D:\tools\downloads\uv_offsets.csv", encoding="utf-8"):
    o, u = line.strip().split(",")
    known.append((int(o), int(u)))

users = sorted(int(r["username"][2:]) for r in csv.DictReader(
    open(r"D:\learning\project\wxu\edu-recsys\scripts\output\users.csv", encoding="utf-8")))

# For each cluster, find which known-bucket it lands in
clusters = []
s = p = users[0]; c = 1
for x in users[1:]:
    if x - p > 50000:
        clusters.append((s, p, c)); s = x; c = 0
    p = x; c += 1
clusters.append((s, p, c))
clusters = [cl for cl in clusters if cl[2] >= 20]
clusters.sort(key=lambda x: -x[2])

def bracket(uid):
    lo = hi = None
    for i, (o, u) in enumerate(known):
        if u <= uid: lo = i
        elif hi is None: hi = i
    return lo, hi

ranges = []
for a, b, c in clusters:
    la, ha = bracket(a)
    lb, hb = bracket(b)
    if la is None or ha is None or lb is None or hb is None:
        continue
    start = known[la][0] - 2*1048576
    end = known[hb][0] + 2*1048576
    ranges.append((max(0,start), min(3179221944, end), c))

# merge overlapping ranges
ranges.sort()
merged = []
for s_, e_, c in ranges:
    if merged and s_ <= merged[-1][1] + 2*1048576:
        merged[-1] = (merged[-1][0], max(merged[-1][1], e_), merged[-1][2] + c)
    else:
        merged.append((s_, e_, c))

total = 0; covered = 0
for s_, e_, c in merged:
    size = (e_ - s_) / 1048576
    total += size; covered += c
    print(f"  {s_/1048576:6.0f}MB ~ {e_/1048576:6.0f}MB  ({size:5.0f}MB)  users={c}")
print(f"TOTAL: {total:.0f}MB, covered users={covered}/{len(users)} ({covered/len(users)*100:.0f}%)")

with open(r"D:\tools\downloads\uv_ranges.csv", "w", encoding="utf-8") as f:
    for s_, e_, c in merged:
        f.write(f"{s_},{e_},{c}\n")
