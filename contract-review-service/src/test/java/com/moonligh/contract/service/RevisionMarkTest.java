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
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRunTrackChange;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 正文里的修订插入或删除标记带有文字时不能进入审查。 */
class RevisionMarkTest {

    @Test
    void plainBodyUploads() throws IOException {
        ContractRepository.StoredDocument stored = upload(docx(Mark.NONE, null));
        assertTrue(stored.canonicalText().contains("正文条款。"));
    }

    @Test
    void emptyInsertKeepsTheBody() throws IOException {
        ContractRepository.StoredDocument stored = upload(docx(Mark.EMPTY_INSERT, ""));
        assertTrue(stored.canonicalText().contains("正文条款。"));
    }

    @Test
    void insertedTextIsRejected() throws IOException {
        BusinessException error = assertThrows(BusinessException.class,
                () -> upload(docx(Mark.INSERT, "插入价款一百。")));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED.getCode(), error.getCode());
    }

    @Test
    void deletedTextIsRejected() throws IOException {
        BusinessException error = assertThrows(BusinessException.class,
                () -> upload(docx(Mark.DELETE, "删除价款。")));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED.getCode(), error.getCode());
    }

    private enum Mark {
        NONE, EMPTY_INSERT, INSERT, DELETE
    }

    private static byte[] docx(Mark mark, String markedText) throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.createRun().setText("正文条款。");
            if (mark == Mark.EMPTY_INSERT) {
                paragraph.getCTP().addNewIns().setAuthor("示例");
            } else if (mark == Mark.INSERT) {
                CTRunTrackChange inserted = paragraph.getCTP().addNewIns();
                inserted.setAuthor("示例");
                inserted.addNewR().addNewT().setStringValue(markedText);
            } else if (mark == Mark.DELETE) {
                CTRunTrackChange deleted = paragraph.getCTP().addNewDel();
                deleted.setAuthor("示例");
                deleted.addNewR().addNewDelText().setStringValue(markedText);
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
        matter.setTitle("修订标记");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-revision");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-revision", DocumentRole.MAIN,
                new MockMultipartFile("file", "revision.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
