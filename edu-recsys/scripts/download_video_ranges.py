import io, sys, time, os
from concurrent.futures import ThreadPoolExecutor
import urllib.request
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")

URL = "https://lfs.aminer.cn/misc/moocdata/data/mooccube2/relations/user-video.json"
TOTAL = 3179221944
outdir = r"D:\tools\downloads\mooccubex\video_ranges"
os.makedirs(outdir, exist_ok=True)

ranges = []
for line in open(r"D:\tools\downloads\uv_ranges.csv", encoding="utf-8"):
    s, e, c = line.strip().split(",")
    ranges.append((int(s), int(e)))

CHUNK = 8 * 1024 * 1024  # 8MB per request
tasks = []
for ri, (s, e) in enumerate(ranges):
    pos = s
    while pos < e:
        chunk_end = min(e - 1, pos + CHUNK - 1)
        tasks.append((ri, pos, chunk_end))
        pos = chunk_end + 1
print(f"total tasks: {len(tasks)}, chunks of {CHUNK//1048576}MB")

def download(task):
    ri, s, e = task
    path = os.path.join(outdir, f"r{ri}_{s}.part")
    if os.path.exists(path) and os.path.getsize(path) == e - s + 1:
        return path, e - s + 1, True
    for attempt in range(3):
        try:
            req = urllib.request.Request(URL, headers={"Range": f"bytes={s}-{e}"})
            with urllib.request.urlopen(req, timeout=120) as r:
                data = r.read()
            if len(data) == e - s + 1:
                with open(path, "wb") as f:
                    f.write(data)
                return path, len(data), False
        except Exception as ex:
            time.sleep(2)
    return path, 0, False

t0 = time.time()
done = 0; total_bytes = 0
with ThreadPoolExecutor(max_workers=12) as ex:
    for path, size, cached in ex.map(download, tasks):
        done += 1
        total_bytes += size
        if done % 10 == 0 or done == len(tasks):
            el = time.time() - t0
            print(f"{done}/{len(tasks)} chunks, {total_bytes/1048576:.0f}MB, {el:.0f}s, {total_bytes/1048576/max(el,1):.2f}MB/s")
print("DOWNLOAD DONE")
