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

# fine scan every 10MB in 0-700MB + 800-900MB
offs = [i * 10 * 1048576 for i in range(90)]
with ThreadPoolExecutor(max_workers=16) as ex:
    res = list(ex.map(probe_uid, offs))
known = [(o, u) for o, u in zip(offs, res) if u is not None]
for o, u in known: print(f"  {o/1048576:5.0f} MB -> U_{u}")
with open(r"D:\tools\downloads\uv_offsets.csv", "w", encoding="utf-8") as f:
    for o, u in known: f.write(f"{o},{u}\n")
print("saved offsets:", len(known))
