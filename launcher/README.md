# Nyx launcher format

Open format so any launcher can offer Nyx like Forge or Fabric.

## Index

`https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/main/launcher/index.json`

```json
{"versions": [{"game": "1.7.10", "version": "0.0.15", "url": "<patch>", "full": "<full version, Forge + Fabric>", "fullFabric": "<full version, Fabric only>"}]}
```

## Patch

Each `url` is a Mojang-style version fragment: `id` (`nyx`), `version`, `priority` (31000), `mainClass`, `minecraftArguments`, `javaVersion` and `libraries` with `downloads.artifact` (`path`, `url`, `sha1`, `size`). It contains only Nyx libraries; Forge libraries come from the Forge installation.

A launcher merges it over the game version (and Forge, when present) using `priority`, downloads the libraries and launches `mainClass`. Nyx is incompatible with Fabric, Legacy Fabric, Quilt and OptiFine installed as separate loaders.

## Full versions

`full` and `fullFabric` are complete version files (vanilla libraries included) ready for `versions/<id>/<id>.json`. They also carry HMCL style `patches` (`game` and `nyx`).

## Installer

`installer/NyxInstaller-<version>.exe` or `.jar` opens a window: Minecraft version, Nyx version, launcher. Console use:

`java -jar NyxInstaller-<version>.jar --launcher official|prism|multimc|hmcl|other|json [--dir <folder>] [--mc 1.7.10] [--version <nyx>] [--no-forge] [--shared] [--libraries]`

The installer runs on Java 8 or newer. The game needs Java 21, or Java 25 on Minecraft 26.x. Since 0.0.16 only the 1.7.10 entries have `full` (Forge); other game versions have `url` and `fullFabric`.
