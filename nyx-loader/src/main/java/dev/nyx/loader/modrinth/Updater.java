package dev.nyx.loader.modrinth;

import java.io.File;
import java.io.IOException;
import java.util.List;

public final class Updater {

    private Updater() {
    }

    public static final class Result {
        public final boolean known;
        public final Modrinth.Version newer;

        Result(boolean known, Modrinth.Version newer) {
            this.known = known;
            this.newer = newer;
        }
    }

    public static Result check(File jar, List<String> loaders) throws IOException {
        String sha1 = Modrinth.sha1(jar);
        Modrinth.Version latest = Modrinth.latestFor(sha1, loaders);
        if (latest == null) {
            return new Result(false, null);
        }
        boolean same = latest.file.sha1 != null && latest.file.sha1.equalsIgnoreCase(sha1);
        return new Result(true, same ? null : latest);
    }

    public static File apply(Result result, File oldJar, Modrinth.Progress progress) throws IOException {
        File directory = oldJar.getParentFile();
        File downloaded = Modrinth.download(result.newer.file, directory, progress);
        if (!downloaded.equals(oldJar) && !oldJar.delete()) {
            oldJar.deleteOnExit();
        }
        return downloaded;
    }
}
