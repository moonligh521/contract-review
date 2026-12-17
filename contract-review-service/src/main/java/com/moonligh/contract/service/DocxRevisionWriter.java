package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.RevisionAction;
import com.moonligh.contract.api.revision.RevisionItem;
import com.moonligh.contract.api.revision.RevisionTargetDto;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFComment;
import org.apache.poi.xwpf.usermodel.XWPFComments;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 按修订清单在 DOCX 上写批注和修订。不重新判断风险。
 */
final class DocxRevisionWriter {
    private static final String AUTHOR = "审查";
    private static final Pattern TABLE_UNIT = Pattern.compile("t(\\d+)r(\\d+)c(\\d+)(?:p(\\d+))?");
    private static final Pattern BODY_UNIT = Pattern.compile("p(\\d+)");

    private DocxRevisionWriter() {
    }

    /**
     * 生成带批注和修订的 docx。
     *
     * @param original 原始文件。不是 docx 时按规范文本新建
     * @param fileName 文件名
     * @param canonical 规范文本
     * @param anchors 来源锚点。用来把修订写回来源单元
     * @param revisions 已签核的修订
     * @return docx 字节
     */
    static byte[] write(byte[] original, String fileName, String canonical, List<SourceAnchorDto> anchors,
                        List<RevisionItem> revisions) {
        try (XWPFDocument document = open(original, fileName, canonical);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFComments comments = document.getDocComments() == null
                    ? document.createComments() : document.getDocComments();
            int sequence = comments.getComments().size();
            List<RevisionItem> items = revisions == null ? List.of() : revisions;
            for (RevisionItem item : items) {
                SourceAnchorDto anchor = covering(anchors, item);
                XWPFParagraph paragraph = locate(document, item, anchor);
                note(comments, paragraph, sequence, item);
                track(paragraph, item, anchor);
                sequence++;
            }
            document.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
        }
    }

    /** 能打开的 docx 沿用原件，其余按规范文本逐段新建。 */
    private static XWPFDocument open(byte[] original, String fileName, String canonical) throws IOException {
        boolean docx = fileName != null && fileName.endsWith(".docx")
                && original != null && original.length > 1
                && original[0] == 'P' && original[1] == 'K';
        if (docx) {
            return new XWPFDocument(new ByteArrayInputStream(original));
        }
        XWPFDocument document = new XWPFDocument();
        String text = canonical == null ? "" : canonical;
        if (text.isBlank()) {
            document.createParagraph();
            return document;
        }
        for (String line : text.split("\n", -1)) {
            document.createParagraph().createRun().setText(line);
        }
        return document;
    }

    /** 按来源锚点找到段落或单元格。对不上再用相同原文的段落。 */
    private static XWPFParagraph locate(XWPFDocument document, RevisionItem item, SourceAnchorDto anchor) {
        if (anchor != null) {
            XWPFParagraph located = unit(document, anchor.getSourceUnitCode());
            if (located != null) {
                return located;
            }
        }
        String original = originalOf(item);
        for (XWPFParagraph paragraph : document.getParagraphs()) {
            if (!original.isBlank() && original.equals(paragraph.getText())) {
                return paragraph;
            }
        }
        if (document.getParagraphs().isEmpty()) {
            return document.createParagraph();
        }
        return document.getParagraphs().getLast();
    }

    /** 选和修订区间重叠、原文对得上的最短锚点。 */
    private static SourceAnchorDto covering(List<SourceAnchorDto> anchors, RevisionItem item) {
        if (anchors == null || anchors.isEmpty()) {
            return null;
        }
        String original = originalOf(item);
        RevisionTargetDto target = item.getTarget();
        Integer start = target == null ? null : target.getCharStart();
        Integer end = target == null ? null : target.getCharEnd();
        SourceAnchorDto best = null;
        int bestSpan = Integer.MAX_VALUE;
        for (SourceAnchorDto anchor : anchors) {
            if (anchor == null || !anchor.isIncludedInReview() || anchor.getSourceText() == null
                    || anchor.getSourceText().isBlank()) {
                continue;
            }
            boolean textHit = original.equals(anchor.getSourceText())
                    || (!original.isBlank() && anchor.getSourceText().contains(original));
            boolean rangeHit = start != null && end != null
                    && anchor.getCanonicalStart() != null && anchor.getCanonicalEnd() != null
                    && anchor.getCanonicalStart() < end && start < anchor.getCanonicalEnd();
            if (!textHit && !rangeHit) {
                continue;
            }
            int span = anchor.getCanonicalStart() == null || anchor.getCanonicalEnd() == null
                    ? anchor.getSourceText().length()
                    : anchor.getCanonicalEnd() - anchor.getCanonicalStart();
            if (span < bestSpan) {
                best = anchor;
                bestSpan = span;
            }
        }
        return best;
    }

    /** 按解析时的单元编号找到正文段落或表格单元格。 */
    private static XWPFParagraph unit(XWPFDocument document, String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        Matcher table = TABLE_UNIT.matcher(code);
        if (code.startsWith("t") && table.find()) {
            return tableCell(document, Integer.parseInt(table.group(1)), Integer.parseInt(table.group(2)),
                    Integer.parseInt(table.group(3)), table.group(4) == null ? null : Integer.parseInt(table.group(4)));
        }
        Matcher body = BODY_UNIT.matcher(code);
        if (body.matches()) {
            return bodyParagraph(document, Integer.parseInt(body.group(1)));
        }
        return null;
    }

    /** 第 n 个非空正文段落。编号和解析器一样，空段不计。 */
    private static XWPFParagraph bodyParagraph(XWPFDocument document, int index) {
        int seen = 0;
        for (IBodyElement element : document.getBodyElements()) {
            if (!(element instanceof XWPFParagraph paragraph)) {
                continue;
            }
            if (paragraph.getText() == null || paragraph.getText().isBlank()) {
                continue;
            }
            seen++;
            if (seen == index) {
                return paragraph;
            }
        }
        return null;
    }

    /** 按表格、行、单元格找到落点。单元格里的 p 序号只计有字的段落。 */
    private static XWPFParagraph tableCell(XWPFDocument document, int tableNo, int rowNo, int cellNo, Integer paragraphNo) {
        int seen = 0;
        for (IBodyElement element : document.getBodyElements()) {
            if (!(element instanceof XWPFTable table)) {
                continue;
            }
            seen++;
            if (seen != tableNo) {
                continue;
            }
            if (rowNo < 1 || rowNo > table.getRows().size()) {
                return null;
            }
            var row = table.getRow(rowNo - 1);
            if (cellNo < 1 || cellNo > row.getTableCells().size()) {
                return null;
            }
            XWPFTableCell cell = row.getCell(cellNo - 1);
            List<XWPFParagraph> paragraphs = cell.getParagraphs();
            if (paragraphs == null || paragraphs.isEmpty()) {
                return null;
            }
            if (paragraphNo == null) {
                return paragraphs.getFirst();
            }
            int filled = 0;
            for (XWPFParagraph paragraph : paragraphs) {
                if (paragraph.getText() == null || paragraph.getText().isEmpty()) {
                    continue;
                }
                filled++;
                if (filled == paragraphNo) {
                    return paragraph;
                }
            }
            return paragraphs.getFirst();
        }
        return null;
    }

    /** 在段落上挂一条批注，写明动作和建议文本。 */
    private static void note(XWPFComments comments, XWPFParagraph paragraph, int sequence, RevisionItem item) {
        BigInteger id = BigInteger.valueOf(sequence);
        XWPFComment comment = comments.createComment(id);
        comment.getCtComment().setAuthor(AUTHOR);
        comment.getCtComment().setInitials("审");
        comment.createParagraph().createRun().setText(noteText(item));
        paragraph.getCTP().addNewCommentRangeStart().setId(id);
        paragraph.getCTP().addNewCommentRangeEnd().setId(id);
        paragraph.getCTP().addNewR().addNewCommentReference().setId(id);
    }

    /** 替换、删除、插入写在锚点所在文字上。对不上锚点时再追加到段末。批注只留批注。 */
    private static void track(XWPFParagraph paragraph, RevisionItem item, SourceAnchorDto anchor) {
        if (item.getAction() == null || item.getAction() == RevisionAction.COMMENT) {
            return;
        }
        String original = originalOf(item);
        String replacement = item.getNewText() == null ? "" : item.getNewText();
        int index = runIndex(paragraph, anchor, original);
        if (index < 0) {
            appendMarks(paragraph, item, original, replacement);
            return;
        }
        XWPFRun run = paragraph.getRuns().get(index);
        String text = runText(run);
        String needle = needleIn(text, original, anchor);
        if (needle.isEmpty()) {
            appendMarks(paragraph, item, original, replacement);
            return;
        }
        int at = text.indexOf(needle);
        String prefix = text.substring(0, at);
        run.setText(prefix, 0);
        String rest = text.substring(at + needle.length());
        if (!rest.isEmpty()) {
            paragraph.insertNewRun(index + 1).setText(rest);
        }
        try {
            placeAfter(paragraph, run, item, needle, replacement);
        } catch (RuntimeException ex) {
            appendMarks(paragraph, item, original, replacement);
        }
    }

    /** 找到含修订原文的那一截文字。优先用锚点记下的 run 序号。 */
    private static int runIndex(XWPFParagraph paragraph, SourceAnchorDto anchor, String original) {
        List<XWPFRun> runs = paragraph.getRuns();
        if (runs.isEmpty()) {
            return -1;
        }
        if (anchor != null && anchor.getRunStart() != null && anchor.getRunStart() >= 0
                && anchor.getRunStart() < runs.size()) {
            if (!needleIn(runText(runs.get(anchor.getRunStart())), original, anchor).isEmpty()) {
                return anchor.getRunStart();
            }
        }
        for (int i = 0; i < runs.size(); i++) {
            String text = runText(runs.get(i));
            if (!original.isBlank() && text.contains(original)) {
                return i;
            }
        }
        return -1;
    }

    /** 读取 run 文字。段落已被改过时，失效的 run 当成空串。 */
    private static String runText(XWPFRun run) {
        try {
            String text = run.text();
            return text == null ? "" : text;
        } catch (RuntimeException ex) {
            return "";
        }
    }

    /** 这段 run 里要被修订替换的原文。 */
    private static String needleIn(String text, String original, SourceAnchorDto anchor) {
        if (!original.isBlank() && text.contains(original)) {
            return original;
        }
        if (anchor != null && anchor.getSourceText() != null && !anchor.getSourceText().isBlank()
                && text.contains(anchor.getSourceText())) {
            return anchor.getSourceText();
        }
        return "";
    }

    /** 把删除和插入放到该 run 后面，不挂到整段末尾。 */
    private static void placeAfter(XWPFParagraph paragraph, XWPFRun run, RevisionItem item, String deleted,
                                   String inserted) {
        org.apache.xmlbeans.XmlCursor cursor = run.getCTR().newCursor();
        try {
            if (!cursor.toNextSibling()) {
                cursor.toEndToken();
                cursor.toNextToken();
            }
            boolean delete = item.getAction() == RevisionAction.DELETE || item.getAction() == RevisionAction.REPLACE;
            boolean insert = item.getAction() == RevisionAction.INSERT || item.getAction() == RevisionAction.REPLACE;
            if (delete && !deleted.isBlank()) {
                var del = paragraph.getCTP().addNewDel();
                del.setAuthor(AUTHOR);
                del.addNewR().addNewDelText().setStringValue(deleted);
                moveTo(del, cursor);
            }
            if (insert && !inserted.isBlank()) {
                var ins = paragraph.getCTP().addNewIns();
                ins.setAuthor(AUTHOR);
                ins.addNewR().addNewT().setStringValue(inserted);
                moveTo(ins, cursor);
            }
        } finally {
            cursor.dispose();
        }
    }

    /** 把刚追加到段末的修订标记挪到光标处。 */
    private static void moveTo(org.apache.xmlbeans.XmlObject node, org.apache.xmlbeans.XmlCursor cursor) {
        org.apache.xmlbeans.XmlCursor from = node.newCursor();
        try {
            from.moveXml(cursor);
        } finally {
            from.dispose();
        }
    }

    /** 找不到对应文字时，仍把修订标记写在段末。 */
    private static void appendMarks(XWPFParagraph paragraph, RevisionItem item, String original, String replacement) {
        if (item.getAction() == RevisionAction.DELETE || item.getAction() == RevisionAction.REPLACE) {
            if (!original.isBlank()) {
                var deleted = paragraph.getCTP().addNewDel();
                deleted.setAuthor(AUTHOR);
                deleted.addNewR().addNewDelText().setStringValue(original);
            }
        }
        if (item.getAction() == RevisionAction.INSERT || item.getAction() == RevisionAction.REPLACE) {
            if (!replacement.isBlank()) {
                var inserted = paragraph.getCTP().addNewIns();
                inserted.setAuthor(AUTHOR);
                inserted.addNewR().addNewT().setStringValue(replacement);
            }
        }
    }

    /** 批注正文。 */
    private static String noteText(RevisionItem item) {
        String action = item.getAction() == null ? "批注" : item.getAction().getDescription();
        String replacement = item.getNewText() == null ? "" : item.getNewText();
        if (replacement.isBlank()) {
            return action;
        }
        return action + "：" + replacement;
    }

    /** 修订目标上的原文。没有目标时为空串。 */
    private static String originalOf(RevisionItem item) {
        RevisionTargetDto target = item.getTarget();
        if (target == null || target.getOriginalText() == null) {
            return "";
        }
        return target.getOriginalText();
    }
}
