package com.moonligh.contract.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 接口 DTO 不允许使用 Map，避免契约变成自由结构。
 */
class NoMapArchitectureTest {

    private static final Pattern MAP_FIELD = Pattern.compile(
            "^\\s*(private|protected|public).+\\bMap\\s*<");

    @Test
    void apiDtosMustNotDeclareMapFields() throws IOException {
        Path root = Path.of("..", "contract-review-api", "src", "main", "java",
                "com", "moonligh", "contract", "api");
        assertTrue(Files.isDirectory(root), "找不到 API 源码目录: " + root.toAbsolutePath());
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(root)) {
            stream.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                try {
                    List<String> lines = Files.readAllLines(path);
                    for (int i = 0; i < lines.size(); i++) {
                        String line = lines.get(i);
                        if (line.contains("import ") || line.trim().startsWith("//")
                                || line.trim().startsWith("*")) {
                            continue;
                        }
                        if (MAP_FIELD.matcher(line).find()) {
                            offenders.add(path.getFileName() + ":" + (i + 1) + " " + line.trim());
                        }
                    }
                } catch (IOException e) {
                    throw new IllegalStateException(path.toString(), e);
                }
            });
        }
        assertTrue(offenders.isEmpty(), "API DTO 出现 Map 字段:\n" + String.join("\n", offenders));
    }
}
