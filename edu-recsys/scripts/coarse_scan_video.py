import urllib.request, re, csv, io, sys, json, time
from concurrent.futures import ThreadPoolExecutor
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")

URL = "https://lfs.aminer.cn/misc/moocdata/data/mooccube2/relations/user-video.json"
TOTAL = 3179221944
WIN = 131072  # 128KB probe window

def fetch_range(off, ln=WIN):
    end = min(TOTAL - 1, off + ln - 1)
    req = urllib.request.Request(URL, headers={"Range": f"bytes={off}-{end}"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.read()

def probe(off):
    try:
        t = fetch_range(off).decode("utf-8", errors="ignore")
        ids = re.findall(r'"user_id": "U_(\d+)"\}', t)
        if not ids:
            return None
        return int(ids[0])
    except Exception:
        return None

# coarse map: probe every 50MB in parallel (64 probes)
offs = [i * 50 * 1024 * 1024 for i in range(0, 64)]
t0 = time.time()
with ThreadPoolExecutor(max_workers=12) as ex:
    res = list(ex.map(probe, offs))
print(f"coarse scan done in {time.time()-t0:.0f}s")
for mb, r in zip([x / 1048576 for x in offs], res):
    if r is not None:
        print(f"  {int(mb):5d} MB -> U_{r}", end="")
        print()
