package com.moonligh.contract.persistence;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 按主键读文档时不把原始文件一并查出。 */
class DocumentQueryColumnTest {

    @Test
    void findByIdDoesNotSelectOriginalBytes() throws Exception {
        Path xml = Path.of("src/main/resources/mapper/DocumentMapper.xml");
        if (!Files.isRegularFile(xml)) {
            xml = Path.of("contract-review-service/src/main/resources/mapper/DocumentMapper.xml");
        }
        String text = Files.readString(xml);
        int start = text.indexOf("id=\"findById\"");
        int end = text.indexOf("</select>", start);
        String select = text.substring(start, end);
        assertFalse(select.replace("OCTET_LENGTH(original_bytes)", "").contains("original_bytes"));
        assertTrue(select.contains("OCTET_LENGTH(original_bytes)"));
        assertTrue(text.contains("id=\"findOriginalBytes\""));
    }
}
