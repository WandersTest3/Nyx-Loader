package dev.nyx.installer;

import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NyxInstaller {

    private NyxInstaller() {
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> options = new LinkedHashMap<String, String>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--help") || arg.equals("-h")) {
                usage();
                return;
            }
            if (!arg.startsWith("--")) {
                fail("Unexpected argument: " + arg);
            }
            String key = arg.substring(2);
            if (key.equals("list") || key.equals("no-forge") || key.equals("forge") || key.equals("shared") || key.equals("libraries")) {
                options.put(key, "true");
            } else {
                if (i + 1 >= args.length) {
                    fail("Missing value for " + arg);
                }
                options.put(key, args[++i]);
            }
        }
        if (options.containsKey("lang")) {
            Text.language(options.get("lang"));
        }
        boolean window = !options.containsKey("list") && !options.containsKey("launcher") && !options.containsKey("dir");
        if (window && !GraphicsEnvironment.isHeadless()) {
            InstallerWindow.open(options.get("index"));
            return;
        }
        if (window) {
            usage();
            return;
        }
        console(options);
    }

    private static void console(Map<String, String> options) throws Exception {
        List<Catalog.Entry> entries = Catalog.load(options.get("index"));
        if (options.containsKey("list")) {
            for (Catalog.Entry entry : entries) {
                System.out.println("Minecraft " + entry.game + "  Nyx " + entry.version);
            }
            return;
        }
        Installer.Request request = new Installer.Request();
        for (Catalog.Entry entry : entries) {
            boolean game = !options.containsKey("mc") || entry.game.equals(options.get("mc"));
            boolean version = !options.containsKey("version") || entry.version.equals(options.get("version"));
            if (game && version) {
                request.entry = entry;
                break;
            }
        }
        if (request.entry == null) {
            fail("No Nyx build found for these options");
        }
        request.launcher = Launcher.byId(options.containsKey("launcher") ? options.get("launcher") : "other");
        if (request.launcher == null) {
            fail("Unknown launcher: " + options.get("launcher"));
        }
        Path folder = options.containsKey("dir") ? Paths.get(options.get("dir")) : request.launcher.defaultFolder();
        request.folder = folder.toAbsolutePath();
        request.forge = request.entry.forgeVersion == null || request.entry.forgeFabric ? !options.containsKey("no-forge")
                : options.containsKey("forge");
        request.separate = !options.containsKey("shared");
        request.libraries = options.containsKey("libraries");
        Installer.Result result = Installer.install(request, (percent, message) -> System.out.println("[" + percent
                + "%] " + message));
        System.out.println("Installed " + result.name + " (Nyx " + request.entry.version + "): " + result.file);
        if (request.forge && request.entry.forgeVersion != null) {
            System.out.println(String.format(Text.get(request.entry.forgeAuto ? "forge_first" : "forge_note"),
                    request.entry.forgeVersion));
        }
        if (result.mods != null) {
            System.out.println("Mods: " + result.mods);
        }
    }

    private static void usage() {
        System.out.println("NyxInstaller                      open the window");
        System.out.println("NyxInstaller --list               list the versions");
        System.out.println("NyxInstaller --launcher official|prism|multimc|hmcl|other|json [--dir <folder>] [--mc 1.7.10]"
                + " [--version <nyx>] [--no-forge] [--forge] [--shared] [--libraries] [--index <url>] [--lang pt|en]");
    }

    private static void fail(String message) {
        System.err.println(message);
        usage();
        System.exit(1);
    }
}
