package com.moonligh.contract.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 审查阻断修复的规范门禁。
 */
class NormGateTest {

    @Test
    void committedYmlMustNotContainSecretKeys() throws IOException {
        Path yml = resolve("src/main/resources/application.yml");
        String text = Files.readString(yml);
        assertFalse(text.matches("(?m)^\\s*jwt-secret\\s*:.*"), "application.yml 仍含 jwt-secret");
        assertFalse(text.matches("(?m)^\\s*password\\s*:.*"), "application.yml 仍含 password");
    }

    @Test
    void serviceMustNotUseSynchronized() throws IOException {
        List<String> hits = grepJava("synchronized", Path.of("src/main/java"));
        assertTrue(hits.isEmpty(), "仍含 synchronized: " + hits);
    }

    @Test
    void serviceMustNotThrowIllegalArgumentException() throws IOException {
        List<String> hits = grepJava("IllegalArgumentException", Path.of("src/main/java"));
        assertTrue(hits.isEmpty(), "仍含 IllegalArgumentException: " + hits);
    }

    @Test
    void entityAndApiMustNotHandWriteSetters() throws IOException {
        List<String> hits = new ArrayList<>();
        hits.addAll(grepJava("public void set", Path.of("../contract-review-api/src/main/java")));
        hits.addAll(grepJava("public void set",
                Path.of("src/main/java/com/moonligh/contract/persistence/entity")));
        assertTrue(hits.isEmpty(), "仍含手写 set: " + hits);
    }

    @Test
    void controllersAndServicesMustHaveClassJavadoc() throws IOException {
        List<Path> roots = List.of(
                Path.of("src/main/java/com/moonligh/contract/web"),
                Path.of("src/main/java/com/moonligh/contract/service"));
        List<String> missing = new ArrayList<>();
        for (Path root : roots) {
            Path resolved = resolve(root.toString());
            if (!Files.isDirectory(resolved)) {
                continue;
            }
            try (Stream<Path> paths = Files.walk(resolved)) {
                paths.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                    try {
                        String text = Files.readString(p);
                        if (!text.contains("/**")) {
                            missing.add(p.getFileName().toString());
                        }
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                });
            }
        }
        assertTrue(missing.isEmpty(), "缺少类/方法注释: " + missing);
    }

    private static List<String> grepJava(String needle, Path relativeRoot) throws IOException {
        Path root = resolve(relativeRoot.toString());
        List<String> hits = new ArrayList<>();
        if (!Files.exists(root)) {
            return hits;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            paths.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                try {
                    String text = Files.readString(p);
                    if (text.contains(needle)) {
                        hits.add(p.getFileName().toString());
                    }
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
        return hits;
    }

    private static Path resolve(String relative) {
        Path p = Path.of(relative);
        if (Files.exists(p)) {
            return p;
        }
        Path alt = Path.of("contract-review-service").resolve(relative);
        if (Files.exists(alt)) {
            return alt;
        }
        return p;
    }
}
