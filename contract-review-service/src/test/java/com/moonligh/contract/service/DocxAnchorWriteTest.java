package com.moonligh.contract.service;

import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.RevisionAction;
import com.moonligh.contract.api.enums.RevisionTargetType;
import com.moonligh.contract.api.revision.RevisionItem;
import com.moonligh.contract.api.revision.RevisionTargetDto;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 修订写回表格时跟来源锚点，不挂到正文最后一段。 */
class DocxAnchorWriteTest {

    @Test
    void tableRevisionLandsOnTheAnchoredCell() throws Exception {
        byte[] source;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("封面。");
            document.createTable(1, 1).getRow(0).getCell(0).setText("付款期限为九十日。");
            document.write(out);
            source = out.toByteArray();
        }
        SourceAnchorDto anchor = new SourceAnchorDto();
        anchor.setDocumentPart(DocumentPart.TABLE);
        anchor.setSourceUnitCode("t1r1c1");
        anchor.setSourceText("付款期限为九十日。");
        anchor.setCanonicalStart(4);
        anchor.setCanonicalEnd(13);
        anchor.setIncludedInReview(true);
        RevisionItem item = new RevisionItem();
        item.setAction(RevisionAction.REPLACE);
        item.setNewText("付款期限调整为三十日。");
        RevisionTargetDto target = new RevisionTargetDto();
        target.setType(RevisionTargetType.RANGE);
        target.setCharStart(4);
        target.setCharEnd(13);
        target.setOriginalText("付款期限为九十日。");
        item.setTarget(target);

        byte[] written = DocxRevisionWriter.write(source, "pay.docx", "封面。\n付款期限为九十日。",
                List.of(anchor), List.of(item));
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(written))) {
            XWPFTableCell cell = document.getTables().getFirst().getRow(0).getCell(0);
            String cellXml = cell.getCTTc().xmlText();
            assertTrue(cellXml.contains("commentReference") || cellXml.contains("w:commentReference"));
            String coverXml = document.getParagraphs().getFirst().getCTP().xmlText();
            assertFalse(coverXml.contains("commentReference"));
        }
    }

    @Test
    void revisionReplacesTheAnchoredRun() throws Exception {
        byte[] source;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var paragraph = document.createParagraph();
            paragraph.createRun().setText("封面。");
            paragraph.createRun().setText("付款期限为九十日。");
            document.write(out);
            source = out.toByteArray();
        }
        SourceAnchorDto anchor = new SourceAnchorDto();
        anchor.setDocumentPart(DocumentPart.BODY);
        anchor.setSourceUnitCode("p1");
        anchor.setRunStart(1);
        anchor.setRunEnd(2);
        anchor.setSourceText("付款期限为九十日。");
        anchor.setCanonicalStart(3);
        anchor.setCanonicalEnd(13);
        anchor.setIncludedInReview(true);
        RevisionItem item = new RevisionItem();
        item.setAction(RevisionAction.REPLACE);
        item.setNewText("付款期限调整为三十日。");
        RevisionTargetDto target = new RevisionTargetDto();
        target.setType(RevisionTargetType.RANGE);
        target.setCharStart(3);
        target.setCharEnd(13);
        target.setOriginalText("付款期限为九十日。");
        item.setTarget(target);

        byte[] written = DocxRevisionWriter.write(source, "pay.docx", "封面。付款期限为九十日。",
                List.of(anchor), List.of(item));
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(written))) {
            String xml = document.getParagraphs().getFirst().getCTP().xmlText();
            int cover = xml.indexOf("封面");
            int deleted = xml.indexOf("w:del");
            assertTrue(cover >= 0 && deleted > cover);
            String outsideDeletion = xml.replaceAll("<w:del\\b[^>]*>.*?</w:del>", "");
            assertFalse(outsideDeletion.contains("九十日"));
            assertTrue(xml.contains("付款期限调整为三十日。"));
        }
    }
}
