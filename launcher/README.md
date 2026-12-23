# Nyx launcher format

Open format so any launcher can offer Nyx like Forge or Fabric.

## Index

`https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/main/launcher/index.json`

```json
{"versions": [{"game": "1.7.10", "version": "0.0.15", "url": "<patch>", "full": "<full version, Forge + Fabric>", "fullFabric": "<full version, Fabric only>", "forgeInstall": "<full version, Forge 1.13+>", "forgeVersion": "<required Forge build>"}]}
```

## Patch

Each `url` is a Mojang-style version fragment: `id` (`nyx`), `version`, `priority` (31000), `mainClass`, `minecraftArguments`, `javaVersion` and `libraries` with `downloads.artifact` (`path`, `url`, `sha1`, `size`). It contains only Nyx libraries; Forge libraries come from the Forge installation.

A launcher merges it over the game version (and Forge, when present) using `priority`, downloads the libraries and launches `mainClass`. Nyx is incompatible with Fabric, Legacy Fabric, Quilt and OptiFine installed as separate loaders.

## Full versions

`full` and `fullFabric` are complete version files (vanilla libraries included) ready for `versions/<id>/<id>.json`. They also carry HMCL style `patches` (`game` and `nyx`).

## Forge 1.13+

`forgeInstall` is a complete version file for the Forge build in `forgeVersion`. With `forgeAuto` (0.0.18+) nothing has to be installed first: on the first launch Nyx downloads the official Forge installer, runs its client processors inside the game's JVM and then starts Forge. `forgeFabric` marks builds that also load Fabric mods. Without `forgeAuto`, the Forge build must already be installed. The launcher must substitute `${library_directory}`, `${classpath_separator}` and `${version_name}` in the JVM arguments, as it does for Forge itself. Java: 8 up to 1.16.5, 17 for 1.17 to 1.20.4, 21 for 1.20.6 to 1.21.11, 25 for 26.x.

## Installer

`installer/NyxInstaller-<version>.exe` or `.jar` opens a window: Minecraft version, Nyx version, launcher. Console use:

`java -jar NyxInstaller-<version>.jar --launcher official|prism|multimc|hmcl|other|json [--dir <folder>] [--mc 1.7.10] [--version <nyx>] [--no-forge] [--forge] [--shared] [--libraries]`

The installer runs on Java 8 or newer. Without Forge, the game needs Java 21, or Java 25 on Minecraft 26.x. Since 0.0.16 only the 1.7.10 entries have `full`; other game versions have `url`, `fullFabric` and, since 0.0.17, `forgeInstall`. On 1.13+ the installer only adds Forge when asked (checkbox or `--forge`).
