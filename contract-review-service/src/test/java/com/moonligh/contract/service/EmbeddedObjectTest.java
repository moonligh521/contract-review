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
import org.apache.xmlbeans.XmlCursor;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.xml.namespace.QName;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 嵌入对象里有业务文字时不能进入审查。 */
class EmbeddedObjectTest {

    @Test
    void plainBodyUploads() throws IOException {
        ContractRepository.StoredDocument stored = upload(docx(null));
        assertTrue(stored.canonicalText().contains("正文条款。"));
    }

    @Test
    void emptyObjectKeepsTheBody() throws IOException {
        ContractRepository.StoredDocument stored = upload(docx(""));
        assertTrue(stored.canonicalText().contains("正文条款。"));
    }

    @Test
    void objectWithTextIsRejected() throws IOException {
        BusinessException error = assertThrows(BusinessException.class, () -> upload(docx("嵌入价款一百。")));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED.getCode(), error.getCode());
    }

    private static byte[] docx(String objectText) throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("正文条款。");
            if (objectText != null) {
                var object = document.createParagraph().getCTP().addNewR().addNewObject();
                if (!objectText.isEmpty()) {
                    try (XmlCursor cursor = object.newCursor()) {
                        cursor.toEndToken();
                        cursor.beginElement(new QName(
                                "http://schemas.openxmlformats.org/wordprocessingml/2006/main", "t", "w"));
                        cursor.insertChars(objectText);
                    }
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
        matter.setTitle("嵌入对象");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-object");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-object", DocumentRole.MAIN,
                new MockMultipartFile("file", "object.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
