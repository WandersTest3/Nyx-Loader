package dev.nyx.installer.android;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

final class Tree {

    private static final String BINARY = "application/octet-stream";
    private static final String[] GAME_FOLDERS = {
        ".minecraft", "files/.minecraft", "android_data/files/.minecraft", "FCL/.minecraft",
        "games/PojavLauncher/.minecraft"
    };

    private final ContentResolver resolver;
    private final Uri tree;

    Tree(ContentResolver resolver, Uri tree) {
        this.resolver = resolver;
        this.tree = tree;
    }

    Uri root() {
        return DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
    }

    Uri game() throws IOException {
        Uri root = root();
        String name = name(root);
        if (".minecraft".equals(name)) {
            return root;
        }
        for (String path : GAME_FOLDERS) {
            Uri current = root;
            for (String part : path.split("/")) {
                current = current == null ? null : child(current, part);
            }
            if (current != null) {
                return current;
            }
        }
        return child(root, "versions") != null ? root : null;
    }

    private String name(Uri document) throws IOException {
        try (Cursor cursor = resolver.query(document, new String[] {Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) {
                throw new FileNotFoundException(String.valueOf(document));
            }
            return cursor.getString(0);
        } catch (RuntimeException error) {
            throw new IOException(error);
        }
    }

    Uri child(Uri parent, String name) throws IOException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parent));
        String[] columns = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME};
        try (Cursor cursor = resolver.query(children, columns, null, null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                if (name.equals(cursor.getString(1))) {
                    return DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0));
                }
            }
            return null;
        } catch (RuntimeException error) {
            throw new IOException(error);
        }
    }

    Map<String, Uri> children(Uri parent) throws IOException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parent));
        String[] columns = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME};
        Map<String, Uri> result = new TreeMap<>();
        try (Cursor cursor = resolver.query(children, columns, null, null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                result.put(cursor.getString(1), DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0)));
            }
            return result;
        } catch (RuntimeException error) {
            throw new IOException(error);
        }
    }

    Uri folder(Uri parent, String name) throws IOException {
        Uri existing = child(parent, name);
        return existing != null ? existing : create(parent, Document.MIME_TYPE_DIR, name);
    }

    private Uri create(Uri parent, String type, String name) throws IOException {
        Uri created;
        try {
            created = DocumentsContract.createDocument(resolver, parent, type, name);
        } catch (RuntimeException error) {
            throw new IOException(error);
        }
        if (created == null || !name.equals(name(created))) {
            throw new IOException(name);
        }
        return created;
    }

    void write(Uri parent, String name, byte[] data) throws IOException {
        Uri file = child(parent, name);
        if (file == null) {
            file = create(parent, BINARY, name);
        }
        write(resolver, file, data);
        if (!Arrays.equals(read(file), data)) {
            throw new IOException(name);
        }
    }

    static void write(ContentResolver resolver, Uri file, byte[] data) throws IOException {
        try (OutputStream output = resolver.openOutputStream(file, "wt")) {
            if (output == null) {
                throw new FileNotFoundException(String.valueOf(file));
            }
            output.write(data);
        } catch (RuntimeException error) {
            throw new IOException(error);
        }
    }

    byte[] read(Uri file) throws IOException {
        try (InputStream input = resolver.openInputStream(file)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384];
            int read;
            while (input != null && (read = input.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        } catch (RuntimeException error) {
            throw new IOException(error);
        }
    }
}
