package dev.nyx.forge.fabric;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Mappings {

    private static final Pattern MEMBER = Pattern.compile("(method|field|comp)_\\d+");
    private static final Pattern TOKEN = Pattern.compile(
            "net([/.])minecraft(?:\\1[a-z0-9_]+)*\\1class_\\d+(?:\\$[A-Za-z0-9_]+)*|(?:method|field|comp)_\\d+");

    final Map<String, String> classes = new HashMap<>();
    final Map<String, String> members = new HashMap<>();

    String name(String value) {
        return members.getOrDefault(value, value);
    }

    String type(String internal) {
        return classes.getOrDefault(internal, internal);
    }

    String text(String value) {
        if (value.indexOf('_') < 0) {
            return value;
        }
        Matcher matcher = TOKEN.matcher(value);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            String found = matcher.group();
            String replacement;
            if (matcher.group(1) != null) {
                String mapped = classes.get(found.replace('.', '/'));
                replacement = mapped == null ? found : mapped.replace('/', matcher.group(1).charAt(0));
            } else {
                replacement = name(found);
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    static Mappings read(String intermediaryTiny, String mojangProguard) throws IOException {
        Map<String, String> namedToOfficial = new HashMap<>();
        for (String line : mojangProguard.split("\n")) {
            if (line.startsWith("#") || line.startsWith(" ") || line.isEmpty()) {
                continue;
            }
            int arrow = line.indexOf(" -> ");
            namedToOfficial.put(line.substring(0, arrow).replace('.', '/'),
                    line.substring(arrow + 4, line.length() - 1).replace('.', '/'));
        }
        Map<String, String> officialClasses = new HashMap<>();
        namedToOfficial.forEach((named, official) -> officialClasses.put(official, named));
        Map<String, String> officialMembers = new HashMap<>();
        String owner = null;
        for (String line : mojangProguard.split("\n")) {
            if (line.startsWith("#") || line.isEmpty()) {
                continue;
            }
            int arrow = line.indexOf(" -> ");
            if (!line.startsWith(" ")) {
                owner = line.substring(arrow + 4, line.length() - 1).replace('.', '/');
                continue;
            }
            String left = line.substring(0, arrow).trim();
            String official = line.substring(arrow + 4).trim();
            left = left.substring(left.lastIndexOf(':') + 1);
            int space = left.indexOf(' ');
            String result = left.substring(0, space);
            String rest = left.substring(space + 1);
            int open = rest.indexOf('(');
            if (open < 0) {
                officialMembers.put(owner + " " + official + " " + descriptor(result, namedToOfficial), rest);
            } else {
                StringBuilder desc = new StringBuilder("(");
                String parameters = rest.substring(open + 1, rest.indexOf(')'));
                if (!parameters.isEmpty()) {
                    for (String parameter : parameters.split(",")) {
                        desc.append(descriptor(parameter, namedToOfficial));
                    }
                }
                desc.append(')').append(descriptor(result, namedToOfficial));
                officialMembers.put(owner + " " + official + " " + desc, rest.substring(0, open));
            }
        }
        Mappings mappings = new Mappings();
        String officialOwner = null;
        List<String> lines = new ArrayList<>(java.util.Arrays.asList(intermediaryTiny.split("\n")));
        if (lines.isEmpty() || !lines.get(0).startsWith("tiny\t2\t0\tofficial\tintermediary")) {
            throw new IOException("Unexpected intermediary mappings header");
        }
        for (String line : lines) {
            String[] parts = line.split("\t");
            if (parts.length >= 3 && parts[0].equals("c")) {
                officialOwner = parts[1];
                String named = officialClasses.get(officialOwner);
                if (named != null) {
                    mappings.classes.put(parts[2].trim(), named);
                }
            } else if (parts.length >= 5 && parts[0].isEmpty() && (parts[1].equals("m") || parts[1].equals("f"))) {
                String intermediary = parts[4].trim();
                if (!MEMBER.matcher(intermediary).matches()) {
                    continue;
                }
                String named = officialMembers.get(officialOwner + " " + parts[3] + " " + parts[2]);
                if (named != null) {
                    mappings.members.put(intermediary, named);
                    if (intermediary.startsWith("field_")) {
                        mappings.members.putIfAbsent("comp_" + intermediary.substring(6), named);
                    }
                }
            }
        }
        return mappings;
    }

    private static String descriptor(String type, Map<String, String> namedToOfficial) {
        int arrays = 0;
        while (type.endsWith("[]")) {
            type = type.substring(0, type.length() - 2);
            arrays++;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < arrays; i++) {
            out.append('[');
        }
        switch (type) {
            case "void":
                return out.append('V').toString();
            case "boolean":
                return out.append('Z').toString();
            case "byte":
                return out.append('B').toString();
            case "char":
                return out.append('C').toString();
            case "short":
                return out.append('S').toString();
            case "int":
                return out.append('I').toString();
            case "long":
                return out.append('J').toString();
            case "float":
                return out.append('F').toString();
            case "double":
                return out.append('D').toString();
            default:
                String internal = type.replace('.', '/');
                return out.append('L').append(namedToOfficial.getOrDefault(internal, internal)).append(';').toString();
        }
    }
}
