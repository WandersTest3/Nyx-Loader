import argparse
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_fcl_json as base

RAW = "https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/{ref}/launcher/patches/{mc}/{v}.json"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--mc", required=True)
    parser.add_argument("--nyx-version", required=True)
    parser.add_argument("--jar", required=True)
    parser.add_argument("--ref", default="main")
    parser.add_argument("--launcher-dir", default="launcher")
    args = parser.parse_args()

    manifest = base.fetch_json(base.MANIFEST)
    entry = next(v for v in manifest["versions"] if v["id"] == args.mc)
    game = base.fetch_json(entry["url"])

    libraries = [base.nyx_library(args.jar, args.nyx_version)] + [base.maven_library(*lib) for lib in base.LIBRARIES]
    patch = {
        "id": "nyx",
        "version": args.nyx_version,
        "priority": 31000,
        "libraries": libraries,
        "mainClass": base.LAUNCH_MAIN,
        "minecraftArguments": game["minecraftArguments"],
        "javaVersion": {"component": "java-runtime-delta", "majorVersion": base.JAVA_MAJOR},
        "releaseTime": game["releaseTime"],
        "time": game["time"],
        "type": game["type"],
    }

    patch_dir = os.path.join(args.launcher_dir, "patches", args.mc)
    os.makedirs(patch_dir, exist_ok=True)
    patch_path = os.path.join(patch_dir, args.nyx_version + ".json")
    with open(patch_path, "w") as handle:
        json.dump(patch, handle, indent=2)

    index_path = os.path.join(args.launcher_dir, "index.json")
    index = {"versions": []}
    if os.path.exists(index_path):
        with open(index_path) as handle:
            index = json.load(handle)
    index["versions"] = [v for v in index["versions"] if not (v["game"] == args.mc and v["version"] == args.nyx_version)]
    index["versions"].append({"game": args.mc, "version": args.nyx_version, "url": RAW.format(ref=args.ref, mc=args.mc, v=args.nyx_version)})
    with open(index_path, "w") as handle:
        json.dump(index, handle, indent=2)
    print("wrote", patch_path, index_path)


if __name__ == "__main__":
    main()
