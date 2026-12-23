import copy, hashlib, json, os, shutil, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_profile as P

RAW = "https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/v{ver}/launcher/{path}"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PREVIOUS = "0.0.15"

def write(path, data):
    full = os.path.join(ROOT, "launcher", path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as handle:
        json.dump(data, handle, indent=2)

def fabric_only(game, nyx, jar, info):
    merged = P.profile(game, nyx, jar, *info)
    manifest = info[0]
    vanilla = json.loads(P.fetch(next(v for v in manifest["versions"] if v["id"] == game)["url"]))
    added = merged["libraries"][:len(merged["libraries"]) - len(vanilla["libraries"])]
    patch = {"id": "nyx", "version": nyx, "priority": 30000, "libraries": added,
             "mainClass": merged["mainClass"], "javaVersion": merged["javaVersion"],
             "releaseTime": merged["releaseTime"], "time": merged["time"], "type": merged["type"]}
    if "minecraftArguments" in merged:
        patch["minecraftArguments"] = merged["minecraftArguments"]
    base = copy.deepcopy(vanilla)
    base.update({"id": "game", "version": game, "priority": 0})
    merged.update({"jar": merged["id"], "root": True, "patches": [base, patch]})
    return merged, dict(patch, priority=31000)

def loader_update(node, nyx, jar):
    if isinstance(node, list):
        for item in node:
            loader_update(item, nyx, jar)
    elif isinstance(node, dict):
        if node.get("id") == "nyx":
            node["version"] = nyx
        name = str(node.get("name", ""))
        if name.startswith("dev.nyx:nyx-loader:"):
            path = f"dev/nyx/nyx-loader/{nyx}/nyx-loader-{nyx}.jar"
            node["name"] = f"dev.nyx:nyx-loader:{nyx}"
            node["downloads"]["artifact"] = {"path": path, "size": len(jar), "sha1": hashlib.sha1(jar).hexdigest(),
                    "url": f"https://raw.githubusercontent.com/{P.NYX}/v{nyx}/maven/{path}"}
        elif name.startswith("org.ow2.asm:"):
            artifact = node["downloads"]["artifact"]
            artifact["url"] = P.FABRIC + artifact["path"]
        else:
            for value in node.values():
                loader_update(value, nyx, jar)

def main():
    nyx, jar_path = sys.argv[1], sys.argv[2]
    games = sys.argv[3:]
    with open(jar_path, "rb") as handle:
        jar = handle.read()
    target = os.path.join(ROOT, "maven/dev/nyx/nyx-loader", nyx)
    os.makedirs(target, exist_ok=True)
    shutil.copy(jar_path, os.path.join(target, f"nyx-loader-{nyx}.jar"))
    with open(os.path.join(ROOT, "launcher/index.json")) as handle:
        index = json.load(handle)
    entries = {(v["game"], v["version"]): v for v in index["versions"]}
    info = P.supported()
    for game in games:
        entry = {"game": game, "version": nyx}
        paths = {"url": f"patches/{game}/{nyx}.json", "fullFabric": f"versions/{game}/{nyx}-fabric.json"}
        if game == "1.7.10":
            paths["full"] = f"versions/{game}/{nyx}.json"
            sources = {"url": f"patches/{game}/{PREVIOUS}.json", "full": f"versions/{game}/{PREVIOUS}.json",
                       "fullFabric": f"versions/{game}/{PREVIOUS}-fabric.json"}
            for key, source in sources.items():
                with open(os.path.join(ROOT, "launcher", source)) as handle:
                    data = json.load(handle)
                loader_update(data, nyx, jar)
                write(paths[key], data)
        else:
            full, patch = fabric_only(game, nyx, jar, info)
            write(paths["fullFabric"], full)
            write(paths["url"], patch)
        entry.update(paths)
        entries[(game, nyx)] = entry
        print("profile", game, flush=True)
    for entry in entries.values():
        for key in ("url", "full", "fullFabric"):
            if key in entry:
                entry[key] = RAW.format(ver=nyx, path=entry[key].split("/launcher/", 1)[-1])
    number = lambda value: [int(part) for part in value.split(".")]
    index["versions"] = sorted(entries.values(), key=lambda v: (number(v["game"]), number(v["version"])))
    with open(os.path.join(ROOT, "launcher/index.json"), "w") as handle:
        json.dump(index, handle, indent=2)
        handle.write("\n")

if __name__ == "__main__":
    main()
