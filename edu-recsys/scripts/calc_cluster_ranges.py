import urllib.request, re, csv, io, sys, time
from concurrent.futures import ThreadPoolExecutor
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")

URL = "https://lfs.aminer.cn/misc/moocdata/data/mooccube2/relations/user-video.json"
TOTAL = 3179221944

def fetch(off, ln=131072):
    end = min(TOTAL - 1, off + ln - 1)
    req = urllib.request.Request(URL, headers={"Range": f"bytes={off}-{end}"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.read()

def probe_uid(off):
    try:
        t = fetch(off).decode("utf-8", errors="ignore")
        ids = re.findall(r'"user_id": "U_(\d+)"\}', t)
        return int(ids[0]) if ids else None
    except Exception:
        return None

# finer coarse map: every 20MB
offs = [i * 20 * 1024 * 1024 for i in range(160)]
t0 = time.time()
with ThreadPoolExecutor(max_workers=16) as ex:
    res = list(ex.map(probe_uid, offs))
print(f"scan done in {time.time()-t0:.0f}s")
known = [(off, uid) for off, uid in zip(offs, res) if uid is not None]
print("known points:", len(known))
# print monotonic check
prev = -1; bad = 0
for off, uid in known:
    if uid < prev: bad += 1
    prev = uid
print("non-monotonic:", bad)

# sample clusters
users = []
for r in csv.DictReader(open(r"D:\learning\project\wxu\edu-recsys\scripts\output\users.csv", encoding="utf-8")):
    users.append(int(r["username"][2:]))
users.sort()
clusters = []
s = p = users[0]; c = 1
for x in users[1:]:
    if x - p > 50000:
        clusters.append((s, p, c)); s = x; c = 0
    p = x; c += 1
clusters.append((s, p, c))
clusters = [cl for cl in clusters if cl[2] >= 10]
clusters.sort(key=lambda x: -x[2])
print("clusters:", len(clusters), "users:", sum(c for _,_,c in clusters))

# for each cluster, find bracketing coarse offsets
def bracket(uid):
    lo = None; hi = None
    for off, u in known:
        if u <= uid: lo = (off, u)
        if u >= uid and hi is None: hi = (off, u)
    return lo, hi

total_mb = 0
for a, b, c in clusters[:20]:
    la, ha = bracket(a)
    lb, hb = bracket(b)
    if la is None or ha is None or lb is None or hb is None:
        print(f"users {a}~{b} ({c}) => UNBOUNDED")
        continue
    size_mb = (hb[0] - la[0]) / 1048576
    total_mb += size_mb
    print(f"users {a:>9}~{b:<9} ({c:>4} users) => {la[0]/1048576:6.0f}MB ~ {hb[0]/1048576:6.0f}MB  size~{size_mb:.0f}MB")
print(f"first 20 clusters total ~{total_mb:.0f}MB")
