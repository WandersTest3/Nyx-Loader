import hashlib, json, sys, time, urllib.error, urllib.request

NYX = "WandersTest3/Nyx-Loader"
MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
FABRIC = "https://maven.fabricmc.net/"
LEGACY = "https://repo.legacyfabric.net/legacyfabric/"

def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": "nyx"})
    for attempt in range(5):
        try:
            return urllib.request.urlopen(request, timeout=60).read()
        except urllib.error.HTTPError as error:
            if error.code not in (429, 502, 503) or attempt == 4:
                raise
        except (urllib.error.URLError, TimeoutError):
            if attempt == 4:
                raise
        time.sleep(5 * (attempt + 1))

def artifact(name, repo, url=None, data=None):
    parts = name.split(":")
    group, art, ver = parts[:3]
    suffix = "-" + parts[3] if len(parts) > 3 else ""
    path = f"{group.replace('.', '/')}/{art}/{ver}/{art}-{ver}{suffix}.jar"
    url = url or repo + path
    data = data if data is not None else fetch(url)
    return {"name": name, "downloads": {"artifact": {"path": path, "url": url, "size": len(data),
            "sha1": hashlib.sha1(data).hexdigest()}}}

CACHE = {}

def cached(name, repo):
    if name not in CACHE:
        CACHE[name] = artifact(name, repo)
    return CACHE[name]

def unobfuscated(game):
    return int(game.split(".")[0]) >= 26

def intermediary(game, legacy, modern):
    if unobfuscated(game):
        return None
    if game in modern:
        return cached(f"net.fabricmc:intermediary:{game}:v2", FABRIC)
    if game in legacy:
        try:
            return cached(f"net.legacyfabric:intermediary:{game}:v2", LEGACY)
        except urllib.error.HTTPError:
            return cached(f"net.legacyfabric:intermediary:{game}", LEGACY)
    return None

def supported():
    manifest = json.loads(fetch(MANIFEST))
    modern = {v["version"] for v in json.loads(fetch("https://meta.fabricmc.net/v2/versions/game")) if v["stable"]}
    legacy = {v["version"] for v in json.loads(fetch("https://meta.legacyfabric.net/v2/versions/game")) if v["stable"]}
    return manifest, legacy, modern

def profile(game, nyx_version, jar, manifest, legacy, modern):
    entry = next(v for v in manifest["versions"] if v["id"] == game)
    data = json.loads(fetch(entry["url"]))
    mapping = intermediary(game, legacy, modern)
    if mapping is None and not unobfuscated(game):
        raise SystemExit(f"no intermediary mappings for {game}")
    path = f"maven/dev/nyx/nyx-loader/{nyx_version}/nyx-loader-{nyx_version}.jar"
    libraries = [artifact(f"dev.nyx:nyx-loader:{nyx_version}", None,
                          f"https://raw.githubusercontent.com/{NYX}/v{nyx_version}/{path}", jar)]
    for module in ("asm", "asm-tree", "asm-commons", "asm-util", "asm-analysis"):
        libraries.append(cached(f"org.ow2.asm:{module}:9.8", FABRIC))
    libraries.append(cached("net.fabricmc:sponge-mixin:0.17.5+mixin.0.8.7", FABRIC))
    if mapping:
        libraries.append(mapping)
    data["libraries"] = libraries + data["libraries"]
    data["id"] = f"Nyx-{game}"
    data["mainClass"] = "dev.nyx.loader.launch.NyxMain"
    required = data.get("javaVersion", {}).get("majorVersion", 8)
    if required <= 21:
        data["javaVersion"] = {"component": "java-runtime-delta", "majorVersion": 21}
    data.pop("jar", None)
    return data

if __name__ == "__main__":
    game, nyx_version, jar_path, out = sys.argv[1:5]
    with open(jar_path, "rb") as handle:
        jar = handle.read()
    json.dump(profile(game, nyx_version, jar, *supported()), open(out, "w"), indent=2)
