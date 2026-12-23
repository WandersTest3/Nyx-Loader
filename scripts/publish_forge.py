import hashlib, json, os, shutil, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_profile as P
import make_forge_profile as F

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = "https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/v{ver}/launcher/{path}"

def main():
    nyx, jar_path = sys.argv[1], sys.argv[2]
    with open(jar_path, "rb") as handle:
        jar = handle.read()
    target = os.path.join(ROOT, "maven/dev/nyx/nyx-forge", nyx)
    os.makedirs(target, exist_ok=True)
    shutil.copy(jar_path, os.path.join(target, f"nyx-forge-{nyx}.jar"))
    with open(os.path.join(ROOT, "launcher/index.json")) as handle:
        index = json.load(handle)
    entries = {(v["game"], v["version"]): v for v in index["versions"]}
    manifest = json.loads(P.fetch(P.MANIFEST))
    for pair in sys.argv[3:]:
        game, forge = pair.split(":")
        path = f"versions/{game}/{nyx}-forge.json"
        data = F.profile(game, forge, nyx, jar, manifest)
        with open(os.path.join(ROOT, "launcher", path), "w") as handle:
            json.dump(data, handle, indent=2)
        entries[(game, nyx)].update({"forgeInstall": RAW.format(ver=nyx, path=path), "forgeVersion": forge,
                                "forgeAuto": True, "forgeFabric": game in F.FABRIC_MODS})
        print("forge", game, forge, flush=True)
    with open(os.path.join(ROOT, "launcher/index.json"), "w") as handle:
        json.dump(index, handle, indent=2)
        handle.write("\n")

if __name__ == "__main__":
    main()
