package com.frozenheart.backend.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Check source imports too, since javac inlines constants shared across packages. */
class PackageDependencyTest {
    private static final Path ROOT = Path.of("src/main/java/com/frozenheart/backend");
    private static final Pattern IMPORT = Pattern.compile(
            "(?m)^\\s*import\\s+(?:static\\s+)?com\\.frozenheart\\.backend\\.([\\w.*]+);");

    @Test
    void dependenciesPointInOneDirection() throws IOException {
        Map<String, Set<String>> components = new TreeMap<>();
        Map<String, Set<String>> packages = new TreeMap<>();
        List<String> violations = new ArrayList<>();
        try (var sources = Files.walk(ROOT)) {
            for (Path file : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                String from = ROOT.relativize(file.getParent()).toString().replace('\\', '.');
                var imports = IMPORT.matcher(Files.readString(file));
                while (imports.find()) {
                    String to = packageOf(imports.group(1));
                    if (from.equals(to)) continue;
                    String source = component(from);
                    String target = component(to);
                    if (!source.equals(target)) {
                        components.computeIfAbsent(source, k -> new TreeSet<>()).add(target);
                    }
                    // Bidirectional JPA mappings form a single persistence model.
                    if (!from.startsWith("core.entity.") || !to.startsWith("core.entity.")) {
                        packages.computeIfAbsent(from, k -> new TreeSet<>()).add(to);
                    }
                    if (source.equals("core") && !target.equals("core")
                            || source.equals("persistence") && !Set.of("core", "persistence").contains(target)
                            || from.contains(".controller") && target.equals("persistence")
                            || to.endsWith(".service.impl")
                            || !source.equals(target) && to.contains(".controller")) {
                        violations.add(file.getFileName() + " imports " + imports.group(1));
                    }
                }
            }
        }
        assertFalse(components.isEmpty());
        assertTrue(violations.isEmpty(), () -> String.join("\n", violations));
        checkCycles(components);
        checkCycles(packages);
    }

    private static String packageOf(String imported) {
        // Imports can refer to nested classes, constants, or whole packages.
        int end = imported.indexOf('.');
        while (end >= 0 && Character.isLowerCase(imported.charAt(end + 1))) {
            end = imported.indexOf('.', end + 1);
        }
        return end < 0 ? imported : imported.substring(0, end);
    }

    private static String component(String pkg) {
        String[] parts = pkg.split("\\.", 3);
        return parts[0].equals("modules") ? parts[0] + "." + parts[1] : parts[0];
    }

    private static void checkCycles(Map<String, Set<String>> edges) {
        Set<String> checked = new HashSet<>();
        for (String root : edges.keySet()) visit(root, edges, checked, new ArrayList<>());
    }

    private static void visit(String current, Map<String, Set<String>> edges,
                              Set<String> checked, List<String> path) {
        if (checked.contains(current)) return;
        assertFalse(path.contains(current), () -> String.join(" -> ", path) + " -> " + current);
        path.add(current);
        for (String next : edges.getOrDefault(current, Set.of())) visit(next, edges, checked, path);
        path.removeLast();
        checked.add(current);
    }
}
