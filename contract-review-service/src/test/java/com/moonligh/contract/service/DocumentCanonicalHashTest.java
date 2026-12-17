package com.moonligh.contract.service;

import com.moonligh.consult.framework.Digests;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentCanonicalHashTest {

    private static final String ACCOUNT = "acct-hash";
    private static final Pattern HEX_64 = Pattern.compile("[0-9a-f]{64}");
    private static final byte[] RAW = "第一条 付款\r\n\r\n三十日内支付货款。"
            .getBytes(StandardCharsets.UTF_8);

    private InMemoryContractStore store;
    private DocumentService documents;
    private long matterId;

    @BeforeEach
    void setUp() {
        store = new InMemoryContractStore();
        MatterDetail matter = new MatterDetail();
        matterId = store.nextId();
        matter.setMatterId(matterId);
        matter.setTitle("哈希验收");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy(ACCOUNT);
        store.saveMatter(matter);
        documents = new DocumentService(store);
    }

    @Test
    void uploadTxtHashesCanonicalTextNotRawBytes() {
        DocumentUpload upload = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", "sale.txt", "text/plain", RAW));
        ContractRepository.StoredDocument stored = store.findDocument(upload.getDocumentId());
        String canonicalHash = Digests.sha256Hex(stored.canonicalText().getBytes(StandardCharsets.UTF_8));

        assertTrue(HEX_64.matcher(upload.getContentSha256()).matches());
        assertEquals(canonicalHash, upload.getContentSha256());
        assertEquals(canonicalHash, documents.get(upload.getDocumentId(), ACCOUNT).getContentSha256());
    }

    @Test
    void contentHashDiffersFromRawFileBytes() {
        DocumentUpload upload = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", "sale.txt", "text/plain", RAW));
        assertNotEquals(Digests.sha256Hex(RAW), upload.getContentSha256());
    }

    @Test
    void clauseOffsetsStayInsideCurrentCanonicalText() {
        DocumentUpload upload = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", "sale.txt", "text/plain", RAW));
        ContractRepository.StoredDocument stored = store.findDocument(upload.getDocumentId());
        String canonical = stored.canonicalText();
        for (long clauseId : stored.clauseIds()) {
            ContractRepository.Clause clause = store.findClause(clauseId);
            assertTrue(clause.start() >= 0 && clause.end() <= canonical.length());
            assertEquals(clause.text(), canonical.substring(clause.start(), clause.end()));
        }
    }
}
