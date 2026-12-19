# Nyx Loader

Client-side mod loader for Minecraft Java Edition. In development.

**Current version: 0.0.2** — supports only Minecraft **1.7.10**, with **Java 8**.

## How it works

Nyx runs on top of LaunchWrapper 1.12 (`net.minecraft.launchwrapper.Launch`), the same mechanism Forge uses in that version.

1. The launcher starts the game with `net.minecraft.launchwrapper.Launch` and `--tweakClass dev.nyx.loader.NyxTweaker`.
2. `NyxTweaker` registers the bytecode transformer, looks for mods in `<game folder>/mods/*.jar` and hands execution over to `net.minecraft.client.main.Main`.
3. `NyxClassTransformer` injects two hooks into the game class (`bao`) using ASM:
   - end of initialization (`ag()V`), where the mods are initialized;
   - start of each client tick (`p()V`).
4. If the expected methods are not found (another build of the game), the hook is not applied and a warning appears in the log.

The obfuscated names above were verified in the `client.jar` of Minecraft 1.7.10 (sha1 `e80d9b3bf5085002218d4be59e668bac718abbc6`).

## Creating a mod

Minimal structure of the `.jar`:

```
nyx.mod.properties
seu/pacote/MeuMod.class
```

`nyx.mod.properties`:

```
id=meu-mod
name=Meu Mod
version=0.0.1
entrypoint=seu.pacote.MeuMod
```

`id` accepts only `a-z`, `0-9`, `_` and `-`. `name` and `version` are optional.

```java
public class MeuMod implements NyxMod {

    @Override
    public void onInitialize() {
        Nyx.onClientTick(this::tick);
    }

    private void tick() {
    }
}
```

API of 0.0.2 (`dev.nyx.api.Nyx`): `onClientTick(Runnable)`, `getGameDirectory()`, `getModsDirectory()`, `isModLoaded(String)`, `log(String)`.

LWJGL 2 classes (`Display`, `Keyboard`, `Mouse`, `GL11`) can be used directly. Minecraft classes are obfuscated in this version and there is no mapping layer yet.

Mod dependencies (`provided` scope): `dev.nyx:nyx-loader` and `org.lwjgl.lwjgl:lwjgl:2.9.1`. See `examples/`.

## Examples

- `examples/hello-nyx`: writes to the log and changes the window title.
- `examples/session-timer`: shows the session time in the window title, updated by the tick hook.
- `examples/log-probe`: creates `logs/nyx-probe.log` in the game folder (version, Java, folder and ticks), useful to confirm that Nyx is running.

## Build

Requires JDK 17 or higher, Maven and Python 3.

```
mvn package
bash scripts/package-release.sh 0.0.2
```

The output goes to `dist/`. GitHub Actions does the same on every push and, when a `v*` tag is pushed, publishes a Release.

## Install on Fold Craft Launcher (FCL)

1. In FCL, install the normal Minecraft **1.7.10** with the name **Nyx-1.7.10** and open it once.
2. Download `Nyx-0.0.2-install.zip` from the Releases page.
3. Extract the zip into the FCL game folder (the one containing `versions` and `libraries`), merging the folders and replacing `Nyx-1.7.10.json`.
4. Refresh the version list, select **Nyx-1.7.10** and use Java 8.
5. The example mods go to `versions/Nyx-1.7.10/mods` (isolated version). Without isolation, copy them to `mods/` in the root.
6. Look for lines starting with `[Nyx]` in the log, or the file `logs/nyx-probe.log`.

`Nyx-1.7.10.json` uses FCL's format: the vanilla version goes in the `game` patch and Nyx (LaunchWrapper, ASM and `nyx-loader`) in the `nyx` patch, with `mainClass` `net.minecraft.launchwrapper.Launch` and `--tweakClass dev.nyx.loader.NyxTweaker` in the arguments.

## Limitations of 0.0.2

- Only Minecraft 1.7.10 and only the client.
- No mapping layer and no rendering or GUI hooks.
- No dependency checking between mods.
- Tested on Linux with Java 8; not yet tested on Android launchers.

## License

See `License.txt`.
