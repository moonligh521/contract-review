package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 嵌套表格里有业务文字时不能进入审查。 */
class NestedTableTest {

    @Test
    void plainBodyUploads() throws IOException {
        ContractRepository.StoredDocument stored = upload(docx(false, null));
        assertTrue(stored.canonicalText().contains("正文条款。"));
    }

    @Test
    void emptyNestedTableKeepsTheBody() throws IOException {
        ContractRepository.StoredDocument stored = upload(docx(true, ""));
        assertTrue(stored.canonicalText().contains("正文条款。"));
    }

    @Test
    void nestedTableWithTextIsRejected() throws IOException {
        BusinessException error = assertThrows(BusinessException.class, () -> upload(docx(true, "嵌套价款一百。")));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED.getCode(), error.getCode());
    }

    private static byte[] docx(boolean nested, String innerText) throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("正文条款。");
            if (nested) {
                XWPFTableCell cell = document.createTable(1, 1).getRow(0).getCell(0);
                var inner = cell.getCTTc().addNewTbl();
                if (innerText != null && !innerText.isEmpty()) {
                    inner.addNewTr().addNewTc().addNewP().addNewR().addNewT().setStringValue(innerText);
                }
            }
            document.write(out);
            return out.toByteArray();
        }
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("嵌套表格");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-nested");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-nested", DocumentRole.MAIN,
                new MockMultipartFile("file", "nested.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
