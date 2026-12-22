package dev.nyx.installer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

final class Net {

    private static final int TIMEOUT = 30000;
    private static final int ATTEMPTS = 5;

    private static SSLSocketFactory systemCertificates;
    private static boolean systemChecked;

    private Net() {
    }

    static String text(String url) throws IOException {
        return new String(bytes(url), StandardCharsets.UTF_8);
    }

    static byte[] bytes(String url) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            try {
                return request(url);
            } catch (Permanent error) {
                throw error;
            } catch (IOException error) {
                last = error;
                if (error instanceof SSLException && systemCertificates == null && !useSystemCertificates()) {
                    throw error;
                }
            }
            try {
                Thread.sleep(700L * (attempt + 1));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted");
            }
        }
        throw last;
    }

    private static final class Permanent extends IOException {
        private static final long serialVersionUID = 1L;

        Permanent(String message) {
            super(message);
        }
    }

    private static byte[] request(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        if (systemCertificates != null && connection instanceof HttpsURLConnection) {
            ((HttpsURLConnection) connection).setSSLSocketFactory(systemCertificates);
        }
        connection.setConnectTimeout(TIMEOUT);
        connection.setReadTimeout(TIMEOUT);
        connection.setRequestProperty("User-Agent", "NyxInstaller");
        try {
            int status = connection.getResponseCode();
            if (status != 200) {
                String message = "HTTP " + status + ": " + url;
                throw status == 429 || status >= 500 ? new IOException(message) : new Permanent(message);
            }
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[16384];
                int read;
                while ((read = input.read(buffer)) > 0) {
                    output.write(buffer, 0, read);
                }
                return output.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    private static synchronized boolean useSystemCertificates() {
        if (systemChecked || !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            return systemCertificates != null;
        }
        systemChecked = true;
        try {
            KeyStore store = KeyStore.getInstance("Windows-ROOT");
            store.load(null, null);
            TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trust.init(store);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trust.getTrustManagers(), null);
            systemCertificates = context.getSocketFactory();
            return true;
        } catch (Exception error) {
            return false;
        }
    }

    static void download(String url, Path target, String sha1) throws IOException {
        if (Files.isRegularFile(target) && sha1(Files.readAllBytes(target)).equalsIgnoreCase(sha1)) {
            return;
        }
        byte[] data = bytes(url);
        String actual = sha1(data);
        if (!actual.equalsIgnoreCase(sha1)) {
            throw new IOException("SHA-1 mismatch: " + url + " (" + actual + ")");
        }
        write(target, data);
    }

    static void write(Path target, byte[] data) throws IOException {
        Files.createDirectories(target.toAbsolutePath().getParent());
        Path temp = target.resolveSibling(target.getFileName() + ".part");
        Files.write(temp, data);
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    static void write(Path target, String text) throws IOException {
        write(target, text.getBytes(StandardCharsets.UTF_8));
    }

    static String sha1(byte[] data) throws IOException {
        try {
            StringBuilder out = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-1").digest(data)) {
                out.append(String.format("%02x", b));
            }
            return out.toString();
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IOException(error);
        }
    }
}
