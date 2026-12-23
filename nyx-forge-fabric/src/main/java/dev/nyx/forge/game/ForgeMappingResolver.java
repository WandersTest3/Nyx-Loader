package dev.nyx.forge.game;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.MappingResolver;

final class ForgeMappingResolver implements MappingResolver {

    private static final String INTERMEDIARY = "intermediary";
    private static final String RUNTIME = "mojang";

    private final Map<String, String> classes = new HashMap<>();
    private final Map<String, String> originals = new HashMap<>();
    private final Map<String, String> members = new HashMap<>();

    ForgeMappingResolver(String table) {
        for (String line : table.split("\n")) {
            String[] parts = line.split(" ");
            if (parts.length != 3) {
                continue;
            }
            if (parts[0].equals("c")) {
                classes.put(parts[1].replace('/', '.'), parts[2].replace('/', '.'));
                originals.put(parts[2].replace('/', '.'), parts[1].replace('/', '.'));
            } else {
                members.put(parts[1], parts[2]);
            }
        }
    }

    @Override
    public Collection<String> getNamespaces() {
        return Arrays.asList(INTERMEDIARY, RUNTIME);
    }

    @Override
    public String getCurrentRuntimeNamespace() {
        return RUNTIME;
    }

    @Override
    public String mapClassName(String namespace, String className) {
        return namespace.equals(INTERMEDIARY) ? classes.getOrDefault(className, className) : className;
    }

    @Override
    public String unmapClassName(String targetNamespace, String className) {
        return targetNamespace.equals(INTERMEDIARY) ? originals.getOrDefault(className, className) : className;
    }

    @Override
    public String mapFieldName(String namespace, String owner, String name, String descriptor) {
        return namespace.equals(INTERMEDIARY) ? members.getOrDefault(name, name) : name;
    }

    @Override
    public String mapMethodName(String namespace, String owner, String name, String descriptor) {
        return namespace.equals(INTERMEDIARY) ? members.getOrDefault(name, name) : name;
    }
}
