import argparse
import copy
import json
import os
import shutil

RAW = "https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/{ref}/launcher/{path}"


def key(entry):
    return [int(part) for part in entry["game"].split(".")], [int(part) for part in entry["version"].split(".")]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--mc", required=True)
    parser.add_argument("--nyx-version", required=True)
    parser.add_argument("--full", required=True)
    parser.add_argument("--fabric", required=True)
    parser.add_argument("--ref", required=True)
    parser.add_argument("--launcher-dir", default="launcher")
    args = parser.parse_args()

    with open(args.fabric) as handle:
        fabric = json.load(handle)
    patch = copy.deepcopy(next(p for p in fabric["patches"] if p["id"] == "nyx"))
    patch["priority"] = 31000

    paths = {
        "url": "patches/{}/{}.json".format(args.mc, args.nyx_version),
        "full": "versions/{}/{}.json".format(args.mc, args.nyx_version),
        "fullFabric": "versions/{}/{}-fabric.json".format(args.mc, args.nyx_version),
    }
    for path in paths.values():
        os.makedirs(os.path.dirname(os.path.join(args.launcher_dir, path)), exist_ok=True)
    with open(os.path.join(args.launcher_dir, paths["url"]), "w") as handle:
        json.dump(patch, handle, indent=2)
    shutil.copyfile(args.full, os.path.join(args.launcher_dir, paths["full"]))
    shutil.copyfile(args.fabric, os.path.join(args.launcher_dir, paths["fullFabric"]))

    index_path = os.path.join(args.launcher_dir, "index.json")
    with open(index_path) as handle:
        index = json.load(handle)
    versions = [v for v in index["versions"] if (v["game"], v["version"]) != (args.mc, args.nyx_version)]
    entry = {"game": args.mc, "version": args.nyx_version}
    entry.update({name: RAW.format(ref=args.ref, path=path) for name, path in paths.items()})
    versions.append(entry)
    for version in versions:
        for name in ("url", "full", "fullFabric"):
            if name in version:
                version[name] = RAW.format(ref=args.ref, path=version[name].split("/launcher/", 1)[1])
    index["versions"] = sorted(versions, key=key)
    with open(index_path, "w") as handle:
        json.dump(index, handle, indent=2)
        handle.write("\n")
    print("indexed", args.mc, args.nyx_version)


if __name__ == "__main__":
    main()
