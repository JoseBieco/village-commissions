package com.josebieco.vpmissions.core.model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class CoreIsolationTest {
    @Test void coreHasNoMinecraftImports() throws IOException {
        Path root = Paths.get("src/main/java/com/josebieco/vpmissions/core");
        assertTrue(Files.isDirectory(root), "core dir missing: " + root.toAbsolutePath());
        List<String> bad = new ArrayList<>();
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : (Iterable<Path>) s.filter(f -> f.toString().endsWith(".java"))::iterator) {
                int n = 0;
                for (String line : Files.readAllLines(p)) {
                    n++;
                    String t = line.stripLeading();
                    if (t.startsWith("import net.minecraft") || t.startsWith("import net.minecraftforge")) {
                        bad.add(p + ":" + n + ": " + t);
                    }
                }
            }
        }
        assertTrue(bad.isEmpty(), "Minecraft imports in core: " + bad);
    }
}
