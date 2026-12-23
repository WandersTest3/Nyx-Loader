import copy, hashlib, io, json, sys, zipfile

import make_profile as P

FORGE = "https://maven.minecraftforge.net/net/minecraftforge/forge/"
FABRIC_MODS = {"1.21.1": 34, "1.21.3": 42, "1.21.4": 46, "1.21.5": 55, "1.21.6": 63,
               "1.21.7": 64, "1.21.8": 64, "1.21.9": 69, "1.21.10": 69, "1.21.11": 75, "26.1": 84, "26.1.1": 84,
               "26.1.2": 84, "26.2": 88, "26.3": 97}

def coordinate(library):
    parts = library["name"].split("@")[0].split(":")
    return tuple(parts[:2] + parts[3:4])

def forge_version_json(game, forge):
    full = f"{game}-{forge}"
    data = P.fetch(f"{FORGE}{full}/forge-{full}-installer.jar")
    with zipfile.ZipFile(io.BytesIO(data)) as installer:
        return json.loads(installer.read("version.json")), hashlib.sha1(data).hexdigest()

def profile(game, forge, nyx_version, jar, manifest):
    entry = next(v for v in manifest["versions"] if v["id"] == game)
    vanilla = json.loads(P.fetch(entry["url"]))
    patch, installer_sha1 = forge_version_json(game, forge)
    path = f"maven/dev/nyx/nyx-forge/{nyx_version}/nyx-forge-{nyx_version}.jar"
    nyx = P.artifact(f"dev.nyx:nyx-forge:{nyx_version}", None,
                     f"https://raw.githubusercontent.com/{P.NYX}/v{nyx_version}/{path}", jar)
    libraries, seen, generated = [nyx], set(), []
    for library in patch["libraries"] + vanilla["libraries"]:
        key = (coordinate(library), json.dumps(library.get("rules")), "natives" in library)
        if key not in seen:
            seen.add(key)
            if library.get("downloads", {}).get("artifact", {}).get("url") == "":
                generated.append(library["name"])
            else:
                libraries.append(library)
    data = copy.deepcopy(vanilla)
    data["libraries"] = libraries
    data["id"] = f"Nyx-{game}-forge"
    data["time"] = patch["time"]
    data["releaseTime"] = patch["releaseTime"]
    arguments = patch.get("arguments", {})
    jvm = list(arguments.get("jvm", []))
    for index, value in enumerate(jvm):
        if isinstance(value, str) and value.startswith("-DignoreList="):
            jvm[index] = value + ",nyx-forge-"
    if (patch["mainClass"] == "net.minecraftforge.bootstrap.ForgeBootstrap"
            and not any(str(value).startswith("-DlibraryDirectory=") for value in jvm)):
        jvm.append("-DlibraryDirectory=${library_directory}")
    jvm.append("-Dnyx.forge.main=" + patch["mainClass"])
    jvm.append("-Dnyx.forge.game=" + game)
    jvm.append("-Dnyx.forge.version=" + forge)
    full = f"{game}-{forge}"
    client = vanilla["downloads"]["client"]
    jvm.append(f"-Dnyx.forge.installer={FORGE}{full}/forge-{full}-installer.jar;{installer_sha1}")
    jvm.append(f"-Dnyx.forge.client={client['url']};{client['sha1']}")
    jvm.append("-Dnyx.forge.classpath=" + ",".join(generated))
    if patch["mainClass"] == "cpw.mods.bootstraplauncher.BootstrapLauncher":
        jvm.append("--add-exports=cpw.mods.bootstraplauncher/cpw.mods.bootstraplauncher=ALL-UNNAMED")
    if game in FABRIC_MODS:
        if P.unobfuscated(game):
            jvm.append("-Dnyx.forge.intermediary=none")
            jvm.append("-Dnyx.forge.mojang=none")
        else:
            intermediary = P.cached(f"net.fabricmc:intermediary:{game}:v2", P.FABRIC)["downloads"]["artifact"]
            mojang = vanilla["downloads"]["client_mappings"]
            jvm.append(f"-Dnyx.forge.intermediary={intermediary['url']};{intermediary['sha1']}")
            jvm.append(f"-Dnyx.forge.mojang={mojang['url']};{mojang['sha1']}")
        jvm.append(f"-Dnyx.forge.packFormat={FABRIC_MODS[game]}")
    data["arguments"] = {"game": data["arguments"]["game"] + arguments.get("game", []),
                         "jvm": data["arguments"]["jvm"] + jvm}
    data["mainClass"] = "dev.nyx.forge.ForgeMain"
    data.pop("jar", None)
    return data

if __name__ == "__main__":
    game, forge, nyx_version, jar_path, out = sys.argv[1:6]
    with open(jar_path, "rb") as handle:
        jar = handle.read()
    manifest = json.loads(P.fetch(P.MANIFEST))
    json.dump(profile(game, forge, nyx_version, jar, manifest), open(out, "w"), indent=2)
