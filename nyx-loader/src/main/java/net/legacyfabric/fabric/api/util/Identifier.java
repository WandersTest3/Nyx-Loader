package net.legacyfabric.fabric.api.util;

import java.util.Locale;

public class Identifier implements Comparable<Identifier> {

    private final String namespace;
    private final String path;

    public Identifier(String id) {
        this(parseString(id));
    }

    public Identifier(Object id) {
        this(id.toString());
    }

    public Identifier(String namespace, String path) {
        this(namespace, path, true);
    }

    public Identifier(String namespace, String path, boolean lowercase) {
        String space = namespace == null || namespace.isEmpty() ? "minecraft" : namespace;
        this.namespace = lowercase ? space.toLowerCase(Locale.ROOT) : space;
        this.path = lowercase ? path.toLowerCase(Locale.ROOT) : path;
    }

    private Identifier(String[] parts) {
        this(parts[0], parts[1]);
    }

    protected static String[] parseString(String id) {
        String[] parts = new String[] {"minecraft", id};
        int colon = id.indexOf(':');
        if (colon >= 0) {
            parts[1] = id.substring(colon + 1);
            if (colon > 0) {
                parts[0] = id.substring(0, colon);
            }
        }
        return parts;
    }

    public String getPath() {
        return path;
    }

    public String getNamespace() {
        return namespace;
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }

    public String toTranslationKey() {
        return namespace + "." + path;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Identifier)) {
            return false;
        }
        Identifier identifier = (Identifier) other;
        return namespace.equals(identifier.namespace) && path.equals(identifier.path);
    }

    @Override
    public int hashCode() {
        return 31 * namespace.hashCode() + path.hashCode();
    }

    @Override
    public int compareTo(Identifier other) {
        int result = path.compareTo(other.path);
        return result != 0 ? result : namespace.compareTo(other.namespace);
    }
}
