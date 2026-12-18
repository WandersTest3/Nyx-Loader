package com.gtnewhorizon.gtnhmixins.builders;

import java.util.List;
import java.util.function.Predicate;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

public interface ITargetMod {

    TargetModBuilder getBuilder();

    class Predicates {

        public Predicates() {
        }

        public static Predicate<String> equals(String value) {
            return text -> text != null && text.equals(value);
        }

        public static Predicate<String> contains(String value) {
            return text -> text != null && text.contains(value);
        }

        public static Predicate<String> endsWith(String value) {
            return text -> text != null && text.endsWith(value);
        }

        public static Predicate<String> startsWith(String value) {
            return text -> text != null && text.startsWith(value);
        }

        public static Predicate<String> matches(String regex) {
            return text -> text != null && text.matches(regex);
        }

        public static Predicate<String> versionGreater(String version) {
            return text -> text != null && compareVersions(text, version) > 0;
        }

        public static Predicate<String> versionLower(String version) {
            return text -> text != null && compareVersions(text, version) < 0;
        }

        public static Predicate<ClassNode> testModAnnotation(Predicate<String> modId, Predicate<String> name,
                Predicate<String> version) {
            return node -> {
                AnnotationNode mod = findModAnnotation(node);
                if (mod == null) {
                    return false;
                }
                return test(modId, value(mod, "modid")) && test(name, value(mod, "name"))
                        && test(version, value(mod, "version"));
            };
        }

        private static boolean test(Predicate<String> predicate, String value) {
            return predicate == null || predicate.test(value);
        }

        private static AnnotationNode findModAnnotation(ClassNode node) {
            if (node == null) {
                return null;
            }
            for (List<AnnotationNode> list : java.util.Arrays.asList(node.visibleAnnotations, node.invisibleAnnotations)) {
                if (list == null) {
                    continue;
                }
                for (AnnotationNode annotation : list) {
                    if ("Lcpw/mods/fml/common/Mod;".equals(annotation.desc)) {
                        return annotation;
                    }
                }
            }
            return null;
        }

        private static String value(AnnotationNode annotation, String key) {
            if (annotation.values == null) {
                return null;
            }
            for (int i = 0; i + 1 < annotation.values.size(); i += 2) {
                if (key.equals(annotation.values.get(i))) {
                    Object value = annotation.values.get(i + 1);
                    return value == null ? null : String.valueOf(value);
                }
            }
            return null;
        }

        static int compareVersions(String left, String right) {
            String[] a = left.split("[.\\-_+ ]");
            String[] b = right.split("[.\\-_+ ]");
            for (int i = 0; i < Math.max(a.length, b.length); i++) {
                String x = i < a.length ? a[i] : "0";
                String y = i < b.length ? b[i] : "0";
                boolean numX = x.matches("\\d+");
                boolean numY = y.matches("\\d+");
                int result;
                if (numX && numY) {
                    result = new java.math.BigInteger(x).compareTo(new java.math.BigInteger(y));
                } else if (numX) {
                    result = 1;
                } else if (numY) {
                    result = -1;
                } else {
                    result = x.compareToIgnoreCase(y);
                }
                if (result != 0) {
                    return result;
                }
            }
            return 0;
        }
    }
}
