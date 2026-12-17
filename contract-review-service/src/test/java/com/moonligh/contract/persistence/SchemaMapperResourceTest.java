package com.moonligh.contract.persistence;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 校验 SchemaMapper XML 已按挂号风格落地。
 */
class SchemaMapperResourceTest {

    @Test
    void schemaMapperXmlShouldContainTwentyFourTables() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/mapper/ContractReviewSchemaMapper.xml")) {
            assertNotNull(in);
            String xml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(xml.contains("CREATE TABLE IF NOT EXISTS matter"));
            assertTrue(xml.contains("CREATE TABLE IF NOT EXISTS review_job"));
            assertTrue(xml.contains("CREATE TABLE IF NOT EXISTS idempotency_record"));
            assertTrue(xml.contains("CREATE TABLE IF NOT EXISTS id_alloc"));
            assertTrue(xml.contains("CREATE TABLE IF NOT EXISTS audit_read"));
            int count = xml.split("CREATE TABLE IF NOT EXISTS ").length - 1;
            assertTrue(count == 26, "expected 26 tables but was " + count);
        }
    }
}
