# Nyx launcher format

Open format so any launcher can offer Nyx like Forge or Fabric.

## Index

`https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/main/launcher/index.json`

```json
{"versions": [{"game": "1.7.10", "version": "0.0.14", "url": "<patch json url>"}]}
```

## Patch

Each `url` is a Mojang-style version fragment: `id` (`nyx`), `version`, `priority` (31000), `mainClass`, `minecraftArguments`, `javaVersion` and `libraries` with `downloads.artifact` (`path`, `url`, `sha1`, `size`). It contains only Nyx libraries; Forge libraries come from the Forge installation.

A launcher merges it over the game version (and Forge, when present) using `priority`, downloads the libraries and launches `mainClass`. Nyx is incompatible with Fabric, Legacy Fabric, Quilt and OptiFine installed as separate loaders.

## Installer

`java -jar NyxInstaller-<version>.jar [--mc 1.7.10] [--mc-dir <dir>] [--inherits <version id>] [--list]`

Creates `versions/Nyx-<mc>/Nyx-<mc>.json` (with `inheritsFrom`), downloads libraries with SHA-1 verification and adds a profile to `launcher_profiles.json` (backup kept). Requires Java 21.
