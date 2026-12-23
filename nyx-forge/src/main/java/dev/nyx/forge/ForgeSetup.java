package dev.nyx.forge;

import dev.nyx.installer.Json;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class ForgeSetup {

    private static final String[] OUTPUTS = {"PATCHED", "MC_SRG", "MC_EXTRA"};

    private final File libraries;
    private final String game;
    private final String full;

    private ForgeSetup(File libraries, String game, String forge) {
        this.libraries = libraries;
        this.game = game;
        this.full = game + "-" + forge;
    }

    static ClassLoader run(String game, String forge) throws Exception {
        String installer = System.getProperty("nyx.forge.installer");
        String client = System.getProperty("nyx.forge.client");
        if (installer == null || client == null) {
            return ClassLoader.getSystemClassLoader();
        }
        ForgeSetup setup = new ForgeSetup(librariesDirectory(), game, forge);
        setup.prepare(installer.split(";"), client.split(";"));
        return setup.extendClasspath(System.getProperty("nyx.forge.classpath", ""));
    }

    private static File librariesDirectory() throws Exception {
        File file = new File(ForgeSetup.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        for (int i = 0; i < 5; i++) {
            file = file.getParentFile();
        }
        return file;
    }

    private void prepare(String[] installerSource, String[] clientSource) throws Exception {
        File folder = new File(libraries, "net/minecraftforge/forge/" + full);
        File done = new File(folder, "nyx-ready");
        File pending = new File(folder, "nyx-pending");
        if (done.isFile()) {
            return;
        }
        File installer = fetch(new File(folder, "forge-" + full + "-installer.jar"), installerSource[0],
                installerSource[1]);
        try (ZipFile zip = new ZipFile(installer)) {
            extractEmbedded(zip);
            Map<String, Object> profile = Json.object(Json.parse(text(zip, "install_profile.json")));
            Map<String, Object> data = Json.object(profile.get("data"));
            if (!pending.isFile() && complete(data)) {
                touch(done);
                return;
            }
            System.out.println("[Nyx] Preparing Forge " + full + " for the first time, this can take a few minutes");
            touch(pending);
            for (Object value : Json.array(profile.get("libraries"))) {
                library(Json.object(value));
            }
            File client = client(clientSource);
            File work = new File(folder, "nyx-work");
            List<Object> processors = Json.array(profile.get("processors"));
            for (int i = 0; i < processors.size(); i++) {
                Map<String, Object> processor = Json.object(processors.get(i));
                Object sides = processor.get("sides");
                if (sides != null && !Json.array(sides).contains("client")) {
                    continue;
                }
                System.out.println("[Nyx] Forge setup step " + (i + 1) + "/" + processors.size());
                execute(zip, processor, data, client, installer, work);
            }
            if (!complete(data)) {
                throw new IOException("Forge setup finished without creating its files");
            }
            delete(work);
        }
        Files.delete(pending.toPath());
        touch(done);
        System.out.println("[Nyx] Forge is ready");
    }

    private boolean complete(Map<String, Object> data) {
        for (String key : OUTPUTS) {
            Object value = data.get(key);
            if (value != null) {
                String path = (String) Json.object(value).get("client");
                if (!new File(libraries, path(unwrap(path))).isFile()) {
                    return false;
                }
            }
        }
        return true;
    }

    private void execute(ZipFile zip, Map<String, Object> processor, Map<String, Object> data, File client,
            File installer, File work) throws Exception {
        File jar = new File(libraries, path((String) processor.get("jar")));
        List<URL> urls = new ArrayList<>();
        urls.add(jar.toURI().toURL());
        for (Object name : Json.array(processor.get("classpath"))) {
            urls.add(new File(libraries, path((String) name)).toURI().toURL());
        }
        List<String> arguments = new ArrayList<>();
        for (Object value : Json.array(processor.get("args"))) {
            arguments.add(argument(zip, (String) value, data, client, installer, work));
        }
        String main;
        try (JarFile file = new JarFile(jar)) {
            main = file.getManifest().getMainAttributes().getValue("Main-Class");
        }
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(urls.toArray(new URL[0]),
                ClassLoader.getSystemClassLoader().getParent())) {
            thread.setContextClassLoader(loader);
            Class.forName(main, true, loader).getMethod("main", String[].class)
                    .invoke(null, (Object) arguments.toArray(new String[0]));
        } catch (InvocationTargetException error) {
            throw new IOException("Forge setup step failed: " + main, error.getCause());
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    private String argument(ZipFile zip, String value, Map<String, Object> data, File client, File installer,
            File work) throws IOException {
        if (value.startsWith("[")) {
            return new File(libraries, path(unwrap(value))).getAbsolutePath();
        }
        if (!value.startsWith("{")) {
            return value;
        }
        String key = value.substring(1, value.length() - 1);
        switch (key) {
            case "SIDE":
                return "client";
            case "MINECRAFT_JAR":
                return client.getAbsolutePath();
            case "MINECRAFT_VERSION":
                return game;
            case "INSTALLER":
                return installer.getAbsolutePath();
            case "ROOT":
                return libraries.getParentFile().getAbsolutePath();
            case "LIBRARY_DIR":
                return libraries.getAbsolutePath();
            default:
                break;
        }
        Object entry = data.get(key);
        if (entry == null) {
            throw new IOException("Unknown Forge setup value " + key);
        }
        String text = (String) Json.object(entry).get("client");
        if (text.startsWith("[")) {
            return new File(libraries, path(unwrap(text))).getAbsolutePath();
        }
        if (text.startsWith("'")) {
            return unwrap(text);
        }
        File target = new File(work, text.substring(1));
        copy(zip, text.substring(1), target);
        return target.getAbsolutePath();
    }

    private File client(String[] source) throws Exception {
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            File file = new File(entry);
            if (entry.endsWith(".jar") && file.isFile() && source[1].equals(sha1(file))) {
                return file;
            }
        }
        return fetch(new File(libraries, "net/minecraft/client/" + game + "/nyx-client-" + game + ".jar"),
                source[0], source[1]);
    }

    private void library(Map<String, Object> library) throws Exception {
        Map<String, Object> artifact = Json.object(Json.object(library.get("downloads")).get("artifact"));
        File target = new File(libraries, (String) artifact.get("path"));
        String url = (String) artifact.get("url");
        if (url == null || url.isEmpty()) {
            if (!target.isFile()) {
                throw new IOException("Forge installer does not include " + library.get("name"));
            }
            return;
        }
        fetch(target, url, (String) artifact.get("sha1"));
    }

    private void extractEmbedded(ZipFile zip) throws IOException {
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            String name = entry.getName();
            if (!entry.isDirectory() && name.startsWith("maven/") && !name.contains("..")) {
                File target = new File(libraries, name.substring("maven/".length()));
                if (!target.isFile() || target.length() != entry.getSize()) {
                    copy(zip, name, target);
                }
            }
        }
    }

    private ClassLoader extendClasspath(String names) throws Exception {
        List<String> paths = new ArrayList<>();
        for (String name : names.split(",")) {
            if (name.isEmpty()) {
                continue;
            }
            File file = new File(libraries, path(name));
            if (!file.isFile()) {
                throw new IOException(file + " is missing, delete " + new File(file.getParentFile(), "nyx-ready")
                        + " and start the game again");
            }
            paths.add(file.getAbsolutePath());
        }
        ClassLoader system = ClassLoader.getSystemClassLoader();
        if (paths.isEmpty()) {
            return system;
        }
        int generated = paths.size();
        Collections.addAll(paths, System.getProperty("java.class.path").split(File.pathSeparator));
        System.setProperty("java.class.path", String.join(File.pathSeparator, paths));
        if (system instanceof URLClassLoader) {
            Method add = URLClassLoader.class.getDeclaredMethod("addURL", URL.class);
            add.setAccessible(true);
            for (String entry : paths.subList(0, generated)) {
                add.invoke(system, new File(entry).toURI().toURL());
            }
            return system;
        }
        URL[] urls = new URL[paths.size()];
        for (int i = 0; i < urls.length; i++) {
            urls[i] = new File(paths.get(i)).toURI().toURL();
        }
        return new URLClassLoader(urls, system.getParent());
    }

    static String path(String coordinate) {
        String extension = "jar";
        int at = coordinate.indexOf('@');
        if (at >= 0) {
            extension = coordinate.substring(at + 1);
            coordinate = coordinate.substring(0, at);
        }
        String[] parts = coordinate.split(":");
        String file = parts[1] + "-" + parts[2] + (parts.length > 3 ? "-" + parts[3] : "") + "." + extension;
        return parts[0].replace('.', '/') + "/" + parts[1] + "/" + parts[2] + "/" + file;
    }

    private static String unwrap(String value) {
        return value.substring(1, value.length() - 1);
    }

    private static File fetch(File target, String url, String sha1) throws Exception {
        if (target.isFile() && (sha1 == null || sha1.equals(sha1(target)))) {
            return target;
        }
        Files.createDirectories(target.getParentFile().toPath());
        File part = new File(target.getPath() + ".part");
        IOException failure = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(60000);
                connection.setRequestProperty("User-Agent", "Nyx-Loader");
                try (InputStream input = connection.getInputStream()) {
                    Files.copy(input, part.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                if (sha1 != null && !sha1.equals(sha1(part))) {
                    throw new IOException("Wrong checksum for " + url);
                }
                Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                return target;
            } catch (IOException error) {
                failure = error;
            }
        }
        throw new IOException("Could not download " + url, failure);
    }

    private static String sha1(File file) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[65536];
            int read;
            while ((read = input.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
        }
        StringBuilder text = new StringBuilder();
        for (byte value : digest.digest()) {
            text.append(String.format("%02x", value & 0xff));
        }
        return text.toString();
    }

    private static String text(ZipFile zip, String name) throws IOException {
        try (InputStream input = zip.getInputStream(zip.getEntry(name))) {
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[65536];
            int read;
            while ((read = input.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void copy(ZipFile zip, String name, File target) throws IOException {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null) {
            throw new IOException(name + " is missing from the Forge installer");
        }
        Files.createDirectories(target.getParentFile().toPath());
        try (InputStream input = zip.getInputStream(entry)) {
            Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void touch(File file) throws IOException {
        Files.createDirectories(file.getParentFile().toPath());
        try (OutputStream output = Files.newOutputStream(file.toPath())) {
            output.flush();
        }
    }

    private static void delete(File file) throws IOException {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                delete(child);
            }
        }
        Files.deleteIfExists(file.toPath());
    }
}
