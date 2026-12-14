package com.moonligh.contract.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 规范门禁：Mapper XML 禁止 SELECT *。
 */
class MapperNoSelectStarTest {

    @Test
    void mapperXmlMustNotUseSelectStar() throws IOException {
        Path mapperDir = Path.of("src/main/resources/mapper");
        if (!Files.isDirectory(mapperDir)) {
            mapperDir = Path.of("contract-review-service/src/main/resources/mapper");
        }
        List<String> hits = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(mapperDir)) {
            paths.filter(p -> p.toString().endsWith(".xml")).forEach(p -> {
                try {
                    String text = Files.readString(p);
                    if (text.matches("(?s)(?i).*\\bSELECT\\s+\\*.*")
                            || text.matches("(?s)(?i).*\\bSELECT\\s+\\w+\\.\\*.*")) {
                        hits.add(p.getFileName().toString());
                    }
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        }
        assertTrue(hits.isEmpty(), "Mapper 仍含 SELECT *: " + hits);
    }
}
