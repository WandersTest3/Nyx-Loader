import json,urllib.request,concurrent.futures as f
def get(u): return json.load(urllib.request.urlopen(u,timeout=60))
m=get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")
rel=[v for v in m["versions"] if v["type"]=="release"]
def one(v):
    d=get(v["url"]); c=d.get("downloads",{}).get("client")
    return (c["sha1"],v["id"]) if c else None
with f.ThreadPoolExecutor(12) as ex: rows=[r for r in ex.map(one,rel) if r]
open("nyx-loader/src/main/resources/nyx/versions.txt","w").write("".join(f"{a} {b}\n" for a,b in rows))
print(len(rows), rows[:6])
