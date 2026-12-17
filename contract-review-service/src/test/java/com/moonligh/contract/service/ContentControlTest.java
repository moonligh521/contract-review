package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSdtBlock;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSdtContentBlock;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 内容控件里的正文按文档顺序进入规范文本。空控件不占一行。 */
class ContentControlTest {

    @Test
    void controlBetweenParagraphsStaysInPlace() throws IOException {
        String canonical = upload(controlDocx("付款期限为九十日。")).canonicalText();
        int payment = canonical.indexOf("付款期限为九十日。");
        int second = canonical.indexOf("第二条 争议。");
        assertTrue(payment >= 0);
        assertTrue(payment < second);
    }

    @Test
    void emptyControlDoesNotAddALine() throws IOException {
        String canonical = upload(controlDocx("")).canonicalText();
        assertTrue(canonical.indexOf("第一条 总则。") < canonical.indexOf("第二条 争议。"));
        assertFalse(canonical.contains("\n\n"));
    }

    private static byte[] controlDocx(String controlText) throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("第一条 总则。");
            CTSdtBlock control = document.getDocument().getBody().addNewSdt();
            CTSdtContentBlock content = control.addNewSdtContent();
            if (!controlText.isEmpty()) {
                content.addNewP().addNewR().addNewT().setStringValue(controlText);
            }
            document.createParagraph().createRun().setText("第二条 争议。");
            document.write(out);
            return out.toByteArray();
        }
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("内容控件");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-sdt");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-sdt", DocumentRole.MAIN,
                new MockMultipartFile("file", "control.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
