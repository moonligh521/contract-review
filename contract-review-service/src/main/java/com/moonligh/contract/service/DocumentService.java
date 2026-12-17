package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.ExclusionReason;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ParseStatus;
import com.moonligh.contract.api.enums.SegmentMode;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.consult.framework.Digests;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFComment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFEndnote;
import org.apache.poi.xwpf.usermodel.XWPFFootnote;
import org.apache.poi.xwpf.usermodel.XWPFFooter;
import org.apache.poi.xwpf.usermodel.XWPFHeader;
import org.apache.poi.xwpf.usermodel.XWPFNumbering;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFSDT;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFStyles;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTLvl;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 文档上传、解析与查询。 */
@Service
public class DocumentService {
    public static final long MAX_SIZE = 20L * 1024 * 1024;
    /** 标题正则来自 iFlytek clause_splitter.py 的 CLAUSE_TITLE_PATTERNS，只保留「第…条」。 */
    private static final Pattern ARTICLE_CN = Pattern.compile("^第[一二三四五六七八九十百千0-9]+条");
    private static final Pattern ARTICLE_DIGIT = Pattern.compile("^第\\s*\\d+\\s*条");
    private static final Pattern BLANK_LINE = Pattern.compile("\\n\\s*\\n");
    /** 嵌入对象。只认带结束标签的对象，自闭合对象没有正文。 */
    private static final Pattern EMBEDDED_OBJECT = Pattern.compile("<w:object\\b[^>]*>(.*?)</w:object>", Pattern.DOTALL);
    /** 修订插入或删除标记。只认带结束标签的标记。 */
    private static final Pattern REVISION_MARK = Pattern.compile("<w:(ins|del)\\b[^>]*>(.*?)</w:\\1>", Pattern.DOTALL);
    /** 标签。 */
    private static final Pattern XML_TAG = Pattern.compile("<[^>]+>");
    /** 中文序号的个位。下标就是数字。 */
    private static final String CN_DIGITS = "零一二三四五六七八九";
    /** 大写中文序号的个位。下标就是数字。 */
    private static final String CN_LEGAL = "零壹贰叁肆伍陆柒捌玖";
    private final ContractRepository store;

    public DocumentService(ContractRepository store) {
        this.store = store;
    }

    /** upload。 */

    public DocumentUpload upload(long matterId, String accountId, DocumentRole role,
                                 MultipartFile file) {
        var matter = store.findMatter(matterId);
        if (matter == null || !accountId.equals(matter.getCreatedBy())) {
            throw new BusinessException(ErrorCode.CONTRACT_MATTER_NOT_FOUND);
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_MISSING);
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_TOO_LARGE);
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String lower = name.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".txt") && !lower.endsWith(".docx")) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_TYPE_UNSUPPORTED);
        }
        try {
            long started = System.currentTimeMillis();
            byte[] bytes = file.getBytes();
            Parsed parsed = lower.endsWith(".txt") ? parseTxt(bytes) : parseDocx(bytes);
            // 解析超时不进入判定。
            DocumentLimits.checkElapsed(System.currentTimeMillis() - started);
            return persist(matterId, role == null ? DocumentRole.MAIN : role, name,
                    lower.endsWith(".txt") ? "text/plain"
                            : "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    bytes, parsed);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
        }
    }

    /** get。 */

    public DocumentDetail get(long documentId, String accountId) {
        ContractRepository.StoredDocument document = store.findDocument(documentId);
        if (document == null || !MatterAccess.canRead(store, document.upload().getMatterId(), accountId)) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_NOT_FOUND);
        }
        return document.detail();
    }

    /**
     * 用纳入审查的来源锚点，把规范文本上的区间复原成来源文本。中间有空档或对不上时为空。
     *
     * @param anchors 文档上的来源锚点
     * @param start 规范文本起点，含
     * @param end 规范文本终点，不含
     * @return 复原后的来源文本。复原不了时为空
     */
    static String sourceText(List<SourceAnchorDto> anchors, int start, int end) {
        if (anchors == null || start < 0 || end < start) {
            return null;
        }
        StringBuilder restored = new StringBuilder();
        int cursor = start;
        while (cursor < end) {
            SourceAnchorDto cover = null;
            for (SourceAnchorDto anchor : anchors) {
                if (!anchor.isIncludedInReview() || anchor.getCanonicalStart() == null
                        || anchor.getCanonicalEnd() == null || anchor.getSourceText() == null) {
                    continue;
                }
                if (anchor.getCanonicalStart() <= cursor && cursor < anchor.getCanonicalEnd()) {
                    cover = anchor;
                    break;
                }
            }
            if (cover == null) {
                return null;
            }
            int from = cursor - cover.getCanonicalStart();
            int to = Math.min(end, cover.getCanonicalEnd()) - cover.getCanonicalStart();
            if (from < 0 || to > cover.getSourceText().length() || from > to) {
                return null;
            }
            restored.append(cover.getSourceText(), from, to);
            int next = cover.getCanonicalStart() + to;
            if (next <= cursor) {
                return null;
            }
            cursor = next;
        }
        return restored.toString();
    }

    /** 规范文本只去文末空白，并按「第…条」切出段落区间。 */
    private Parsed parseTxt(byte[] bytes) {
        String canonical = stripTrailing(new String(bytes, StandardCharsets.UTF_8)
                .replace("\r\n", "\n").replace("\r", "\n"));
        if (canonical.isEmpty()) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_PARSE_FAILED);
        }
        List<Span> paragraphs = new ArrayList<>();
        java.util.regex.Matcher matcher = BLANK_LINE.matcher(canonical);
        int cursor = 0;
        while (matcher.find()) {
            addParagraph(paragraphs, canonical, cursor, matcher.start());
            cursor = matcher.end();
        }
        addParagraph(paragraphs, canonical, cursor, canonical.length());
        if (paragraphs.isEmpty()) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_PARSE_FAILED);
        }
        return segment(canonical, paragraphs);
    }

    /** DOCX 按文档顺序拼接段落和表格，标题样式或「第…条」作为条款起点。 */
    private Parsed parseDocx(byte[] bytes) throws IOException {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            rejectUnsupported(document);
            StringBuilder body = new StringBuilder();
            List<Span> paragraphs = new ArrayList<>();
            List<TextAnchor> anchors = new ArrayList<>();
            List<NumberTrack> tracks = new ArrayList<>();
            int paragraphIndex = 1;
            int tableIndex = 1;
            for (IBodyElement element : document.getBodyElements()) {
                // 段落和表格交错时，按出现顺序进入规范文本。
                if (element instanceof XWPFParagraph paragraph) {
                    String raw = paragraph.getText() == null ? "" : paragraph.getText();
                    if (raw.isBlank()) {
                        continue;
                    }
                    // 十进制自动编号加在正文前面，单独留下锚点。
                    String label = numberLabel(document, paragraph, tracks);
                    String text = label.isEmpty() ? raw : label + " " + raw;
                    if (!body.isEmpty()) {
                        body.append('\n');
                    }
                    int start = body.length();
                    body.append(text);
                    paragraphs.add(new Span(start, start + text.length(),
                            headingStyle(paragraph) || clauseTitle(text.trim())));
                    if (!label.isEmpty()) {
                        // 编号单独一条，正文仍按 run。
                        String prefix = label + " ";
                        anchors.add(whole(DocumentPart.BODY, "p" + paragraphIndex, prefix, start, 0, 0));
                        anchors.addAll(runAnchors(paragraph, DocumentPart.BODY, "p" + paragraphIndex,
                                start + prefix.length(), raw));
                    } else {
                        anchors.addAll(runAnchors(paragraph, DocumentPart.BODY, "p" + paragraphIndex, start, raw));
                    }
                    paragraphIndex++;
                } else if (element instanceof XWPFTable table) {
                    tableIndex = appendSimpleTables(document, table, tableIndex, body, paragraphs, anchors, tracks);
                } else if (element instanceof XWPFSDT control) {
                    String raw = control.getContent() == null || control.getContent().getText() == null
                            ? "" : control.getContent().getText();
                    // 空的内容控件不占一行。
                    if (raw.isBlank()) {
                        continue;
                    }
                    if (!body.isEmpty()) {
                        body.append('\n');
                    }
                    int start = body.length();
                    body.append(raw);
                    paragraphs.add(new Span(start, start + raw.length(), clauseTitle(raw.trim())));
                    anchors.add(whole(DocumentPart.BODY, "p" + paragraphIndex, raw, start, 0, 0));
                    paragraphIndex++;
                }
            }
            String canonical = stripTrailing(body.toString());
            if (canonical.isEmpty() || paragraphs.isEmpty()) {
                throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
            }
            Span last = paragraphs.getLast();
            if (last.end > canonical.length()) {
                paragraphs.set(paragraphs.size() - 1, new Span(last.start, canonical.length(), last.heading));
            }
            Parsed segmented = segment(canonical, paragraphs);
            return new Parsed(segmented.canonical, segmented.paragraphs, segmented.mode,
                    segmented.clauses, fit(anchors, canonical.length()), excludedParts(document));
        }
    }

    /** 打开修订、文本框、带文字的嵌套表格、嵌入对象或插入删除标记，不能进入完整审查。 */
    private static void rejectUnsupported(XWPFDocument document) {
        // 打开修订标记的文件不能进入完整审查。
        if (document.isTrackRevisions()) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
        }
        String xml = document.getDocument() == null ? "" : document.getDocument().xmlText();
        // 正文里的文本框不能进入完整审查。
        if (xml.contains("w:txbxContent")) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
        }
        // 嵌入对象里有业务文字时不能静默丢弃。
        if (embeddedObjectHasText(xml)) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
        }
        // 插入或删除标记里有业务文字时不能静默丢弃。
        if (revisionMarkHasText(xml)) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
        }
        // 内层表格有文字时不能静默丢弃。
        for (XWPFTable table : document.getTables()) {
            if (nestedHasText(table) || mergedCellHasText(table)) {
                throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
            }
        }
    }

    /** 嵌入对象去掉标签后仍有文字，说明里面有未能映射的业务正文。 */
    private static boolean embeddedObjectHasText(String xml) {
        Matcher matcher = EMBEDDED_OBJECT.matcher(xml);
        // 逐个对象看去掉标签后是否还有文字。
        while (matcher.find()) {
            String text = XML_TAG.matcher(matcher.group(1)).replaceAll("").trim();
            // 有文字就不能进入完整审查。
            if (!text.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** 修订标记去掉标签后仍有文字，说明里面有未能映射的业务正文。 */
    private static boolean revisionMarkHasText(String xml) {
        Matcher matcher = REVISION_MARK.matcher(xml);
        // 逐个标记看去掉标签后是否还有文字。
        while (matcher.find()) {
            String text = XML_TAG.matcher(matcher.group(2)).replaceAll("").trim();
            // 有文字就不能进入完整审查。
            if (!text.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** 合并单元格里有文字时，不能可靠映射到规范文本。 */
    private static boolean mergedCellHasText(XWPFTable table) {
        for (XWPFTableRow row : table.getRows()) {
            for (XWPFTableCell cell : row.getTableCells()) {
                if (cell.getText() == null || cell.getText().isBlank()) {
                    continue;
                }
                if (cell.getCTTc() == null || cell.getCTTc().getTcPr() == null) {
                    continue;
                }
                var properties = cell.getCTTc().getTcPr();
                boolean spanned = properties.getGridSpan() != null
                        && properties.getGridSpan().getVal() != null
                        && properties.getGridSpan().getVal().intValue() > 1;
                if (spanned || properties.getVMerge() != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 这一张普通表格的单元格并入规范文本。返回下一张表的序号。 */
    private static int appendSimpleTables(XWPFDocument document, XWPFTable table, int tableIndex,
                                          StringBuilder body, List<Span> paragraphs,
                                          List<TextAnchor> anchors, List<NumberTrack> tracks) {
        int rowIndex = 1;
        for (XWPFTableRow row : table.getRows()) {
            int cellIndex = 1;
            for (XWPFTableCell cell : row.getTableCells()) {
                String plain = cell.getText() == null ? "" : cell.getText();
                // 有十进制编号时用带编号的文字，否则保持单元格原文。
                String numbered = labeledCellText(document, cell, tracks);
                String text = numbered.isEmpty() ? plain : numbered;
                if (text.isBlank()) {
                    cellIndex++;
                    continue;
                }
                if (!body.isEmpty()) {
                    body.append('\n');
                }
                int start = body.length();
                body.append(text);
                paragraphs.add(new Span(start, start + text.length(), clauseTitle(text.trim())));
                anchors.addAll(cellAnchors(cell, "t" + tableIndex + "r" + rowIndex + "c" + cellIndex,
                        start, text));
                cellIndex++;
            }
            rowIndex++;
        }
        return tableIndex + 1;
    }

    /** 单元格里有十进制编号时，按段落把编号加在正文前面。没有编号时为空。 */
    private static String labeledCellText(XWPFDocument document, XWPFTableCell cell, List<NumberTrack> tracks) {
        List<XWPFParagraph> paragraphs = cell.getParagraphs();
        if (paragraphs == null || paragraphs.isEmpty()) {
            return "";
        }
        boolean numbered = false;
        StringBuilder joined = new StringBuilder();
        for (XWPFParagraph paragraph : paragraphs) {
            String raw = paragraph.getText() == null ? "" : paragraph.getText();
            if (raw.isBlank()) {
                continue;
            }
            String label = numberLabel(document, paragraph, tracks);
            // 这一段有编号。
            if (!label.isEmpty()) {
                numbered = true;
            }
            if (!joined.isEmpty()) {
                joined.append('\n');
            }
            joined.append(label.isEmpty() ? raw : label + " " + raw);
        }
        return numbered ? joined.toString() : "";
    }

    /** 单元格各段能拼回单元格文本时，按 run 记锚点；对不上就整格一条。 */
    private static List<TextAnchor> cellAnchors(XWPFTableCell cell, String unitCode, int canonicalStart, String text) {
        List<XWPFParagraph> paragraphs = cell.getParagraphs();
        if (paragraphs == null || paragraphs.isEmpty()) {
            return List.of(whole(DocumentPart.TABLE, unitCode, text, canonicalStart, 0, 1));
        }
        StringBuilder joined = new StringBuilder();
        List<XWPFParagraph> filled = new ArrayList<>();
        for (XWPFParagraph paragraph : paragraphs) {
            String piece = paragraph.getText() == null ? "" : paragraph.getText();
            if (piece.isEmpty()) {
                continue;
            }
            if (!joined.isEmpty()) {
                joined.append('\n');
            }
            joined.append(piece);
            filled.add(paragraph);
        }
        if (!joined.toString().equals(text)) {
            return List.of(whole(DocumentPart.TABLE, unitCode, text, canonicalStart, 0, 1));
        }
        List<TextAnchor> anchors = new ArrayList<>();
        int cursor = canonicalStart;
        for (int index = 0; index < filled.size(); index++) {
            String piece = filled.get(index).getText();
            if (index > 0) {
                cursor++;
            }
            anchors.addAll(runAnchors(filled.get(index), DocumentPart.TABLE, unitCode + "p" + (index + 1),
                    cursor, piece));
            cursor += piece.length();
        }
        return anchors;
    }

    /**
     * 一段里每个有文字的 run 一条锚点。下标是段落里的 run 序号，不含右端。
     * 各 run 拼起来和对不上整段时，整段仍是一条，避免丢掉超链接显示文本。
     */
    private static List<TextAnchor> runAnchors(XWPFParagraph paragraph, DocumentPart part, String unitCode,
                                               int canonicalStart, String text) {
        List<XWPFRun> runs = paragraph.getRuns();
        if (runs == null || runs.isEmpty()) {
            return List.of(whole(part, unitCode, text, canonicalStart, 0, 1));
        }
        StringBuilder joined = new StringBuilder();
        for (XWPFRun run : runs) {
            joined.append(runText(run));
        }
        if (!joined.toString().equals(text)) {
            return List.of(whole(part, unitCode, text, canonicalStart, 0, runs.size()));
        }
        List<TextAnchor> anchors = new ArrayList<>();
        int cursor = canonicalStart;
        for (int index = 0; index < runs.size(); index++) {
            String piece = runText(runs.get(index));
            if (piece.isEmpty()) {
                continue;
            }
            anchors.add(new TextAnchor(part, unitCode, index, index + 1, piece, cursor, cursor + piece.length()));
            cursor += piece.length();
        }
        if (anchors.isEmpty()) {
            return List.of(whole(part, unitCode, text, canonicalStart, 0, runs.size()));
        }
        return anchors;
    }

    /** 按 run 在文档中的顺序取文本，制表和换行留在原处。 */
    private static String runText(XWPFRun run) {
        if (run.getCTR() == null) {
            return "";
        }
        // 和段落文本用同一套，锚点才能落在产生标记的 run 上。
        String text = run.toString();
        return text == null ? "" : text;
    }

    /** 整段或整格合成一条锚点。 */
    private static TextAnchor whole(DocumentPart part, String unitCode, String text, int canonicalStart,
                                    int runStart, int runEnd) {
        return new TextAnchor(part, unitCode, runStart, runEnd, text, canonicalStart, canonicalStart + text.length());
    }

    /** 去掉规范文本裁掉的尾部空白后，锚点仍落在文本内。 */
    private static List<TextAnchor> fit(List<TextAnchor> anchors, int length) {
        List<TextAnchor> fitted = new ArrayList<>();
        for (TextAnchor anchor : anchors) {
            if (anchor.canonicalStart >= length || anchor.canonicalStart >= anchor.canonicalEnd) {
                continue;
            }
            int end = Math.min(anchor.canonicalEnd, length);
            String source = anchor.sourceText;
            if (end - anchor.canonicalStart < source.length()) {
                source = source.substring(0, end - anchor.canonicalStart);
            }
            if (source.isEmpty()) {
                continue;
            }
            fitted.add(new TextAnchor(anchor.part, anchor.unitCode, anchor.runStart, anchor.runEnd,
                    source, anchor.canonicalStart, end));
        }
        return fitted;
    }

    /** 内层表格去掉空白后仍有文字，说明里面有未能映射的业务正文。 */
    private static boolean nestedHasText(XWPFTable table) {
        // 只看套在单元格里的表，不把外层单元格文字算进去。
        for (XWPFTableRow row : table.getRows()) {
            for (XWPFTableCell cell : row.getTableCells()) {
                for (XWPFTable inner : cell.getTables()) {
                    if (tableHasText(inner)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 表格任一单元格或更里层的表有文字。 */
    private static boolean tableHasText(XWPFTable table) {
        for (XWPFTableRow row : table.getRows()) {
            for (XWPFTableCell cell : row.getTableCells()) {
                // 单元格自身有文字。
                if (cell.getText() != null && !cell.getText().isBlank()) {
                    return true;
                }
                // 再往里套的表。
                for (XWPFTable inner : cell.getTables()) {
                    if (tableHasText(inner)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 页眉、页脚、批注、脚注和尾注有文字时记为排除，不进入条款。 */
    private static List<ExcludedPart> excludedParts(XWPFDocument document) {
        List<ExcludedPart> excluded = new ArrayList<>();
        for (XWPFHeader header : document.getHeaderList()) {
            addExcluded(excluded, DocumentPart.HEADER, header.getText());
        }
        for (XWPFFooter footer : document.getFooterList()) {
            addExcluded(excluded, DocumentPart.FOOTER, footer.getText());
        }
        XWPFComment[] comments = document.getComments();
        if (comments != null) {
            for (XWPFComment comment : comments) {
                addExcluded(excluded, DocumentPart.COMMENT, comment.getText());
            }
        }
        List<XWPFFootnote> footnotes = document.getFootnotes();
        if (footnotes != null) {
            for (XWPFFootnote footnote : footnotes) {
                addExcluded(excluded, DocumentPart.FOOTNOTE, paragraphText(footnote.getParagraphs()));
            }
        }
        List<XWPFEndnote> endnotes = document.getEndnotes();
        if (endnotes != null) {
            for (XWPFEndnote endnote : endnotes) {
                addExcluded(excluded, DocumentPart.ENDNOTE, paragraphText(endnote.getParagraphs()));
            }
        }
        return excluded;
    }

    /** 把若干段落收成一段排除文本。 */
    private static String paragraphText(List<XWPFParagraph> paragraphs) {
        if (paragraphs == null || paragraphs.isEmpty()) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        for (XWPFParagraph paragraph : paragraphs) {
            String line = paragraph.getText() == null ? "" : paragraph.getText().trim();
            if (line.isEmpty()) {
                continue;
            }
            if (!text.isEmpty()) {
                text.append('\n');
            }
            text.append(line);
        }
        return text.toString();
    }

    private static void addExcluded(List<ExcludedPart> excluded, DocumentPart part, String text) {
        if (text != null && !text.isBlank()) {
            excluded.add(new ExcludedPart(part, text.trim()));
        }
    }

    /** 落库文档，并按标题或段落生成条款。 */
    private DocumentUpload persist(long matterId, DocumentRole role, String fileName, String mediaType,
                                   byte[] bytes, Parsed parsed) {
        long documentId = store.nextId();
        Instant now = Instant.now();
        String canonical = parsed.canonical;
        // 规范文本或来源单元超限时不落库。
        DocumentLimits.check(canonical.length(), parsed.paragraphs.size() + parsed.excluded.size());
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        upload.setMatterId(matterId);
        upload.setRole(role);
        upload.setFileName(fileName);
        upload.setMediaType(mediaType);
        upload.setSize((long) bytes.length);
        /** 内容哈希取已生成规范文本的 UTF-8 字节。 */
        upload.setContentSha256(Digests.sha256Hex(canonical.getBytes(StandardCharsets.UTF_8)));
        upload.setParseStatus(ParseStatus.READY);
        upload.setCreatedAt(now);

        List<Long> clauseIds = new ArrayList<>();
        List<ContractRepository.Clause> clauses = new ArrayList<>();
        List<SourceAnchorDto> anchors = new ArrayList<>();
        if (parsed.anchors.isEmpty()) {
            for (Span paragraph : parsed.paragraphs) {
                String text = canonical.substring(paragraph.start, paragraph.end);
                anchors.add(anchorOf(new TextAnchor(DocumentPart.BODY, "p" + (anchors.size() + 1), 0, 1,
                        text, paragraph.start, paragraph.end)));
            }
        } else {
            for (TextAnchor draft : parsed.anchors) {
                anchors.add(anchorOf(draft));
            }
        }
        for (ExcludedPart excluded : parsed.excluded) {
            SourceAnchorDto anchor = new SourceAnchorDto();
            anchor.setAnchorId(store.nextId());
            anchor.setDocumentPart(excluded.part);
            anchor.setSourceUnitCode("x" + (anchors.size() + 1));
            anchor.setRunStart(0);
            anchor.setRunEnd(0);
            anchor.setSourceText(excluded.text);
            anchor.setCanonicalStart(0);
            anchor.setCanonicalEnd(0);
            anchor.setIncludedInReview(false);
            anchor.setExclusionReason(ExclusionReason.FIRST_PHASE_EXCLUDED);
            anchors.add(anchor);
        }
        for (ClauseSpan clause : parsed.clauses) {
            long clauseId = store.nextId();
            String text = canonical.substring(clause.start, clause.end);
            clauses.add(new ContractRepository.Clause(
                    clauseId, documentId, clause.code, text, clause.start, clause.end));
            clauseIds.add(clauseId);
        }

        DocumentDetail detail = new DocumentDetail();
        detail.setDocumentId(documentId);
        detail.setMatterId(matterId);
        detail.setRole(role);
        detail.setFileName(fileName);
        detail.setContentSha256(upload.getContentSha256());
        detail.setParseStatus(ParseStatus.READY);
        detail.setSegmentMode(parsed.mode);
        detail.setClauseCount(parsed.clauses.size());
        detail.setSourceUnitCount(parsed.paragraphs.size() + parsed.excluded.size());
        detail.setIncludedSourceUnitCount(parsed.paragraphs.size());
        detail.setSourceAnchors(anchors);
        detail.setUpdatedAt(now);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, detail, bytes, canonical, clauseIds));
        clauses.forEach(store::saveClause);
        // 条款落库后再抽要素，单元格要挂到条款主键上。
        for (ContractRepository.Cell draft : EntityCellParser.extract(clauses)) {
            store.saveCell(draft.withId(store.nextId()));
        }
        return upload;
    }

    private static Parsed segment(String canonical, List<Span> paragraphs) {
        boolean heading = paragraphs.stream().anyMatch(span -> span.heading);
        List<ClauseSpan> clauses = new ArrayList<>();
        if (!heading) {
            int index = 1;
            for (Span paragraph : paragraphs) {
                clauses.add(new ClauseSpan(paragraph.start, paragraph.end, clauseCode(index)));
                index++;
            }
            return new Parsed(canonical, paragraphs, SegmentMode.PARAGRAPH_FALLBACK, clauses, List.of(), List.of());
        }
        int start = -1;
        int end = -1;
        int index = 1;
        for (Span paragraph : paragraphs) {
            if (paragraph.heading || start < 0) {
                if (start >= 0) {
                    clauses.add(new ClauseSpan(start, end, clauseCode(index)));
                    index++;
                }
                start = paragraph.start;
            }
            end = paragraph.end;
        }
        clauses.add(new ClauseSpan(start, end, clauseCode(index)));
        return new Parsed(canonical, paragraphs, SegmentMode.HEADING, clauses, List.of(), List.of());
    }

    /** 把解析锚点写成对外来源锚点。 */
    private SourceAnchorDto anchorOf(TextAnchor draft) {
        SourceAnchorDto anchor = new SourceAnchorDto();
        anchor.setAnchorId(store.nextId());
        anchor.setDocumentPart(draft.part);
        anchor.setSourceUnitCode(draft.unitCode);
        anchor.setRunStart(draft.runStart);
        anchor.setRunEnd(draft.runEnd);
        anchor.setSourceText(draft.sourceText);
        anchor.setCanonicalStart(draft.canonicalStart);
        anchor.setCanonicalEnd(draft.canonicalEnd);
        anchor.setIncludedInReview(true);
        return anchor;
    }

    private static void addParagraph(List<Span> paragraphs, String canonical, int start, int end) {
        if (start >= end) {
            return;
        }
        String text = canonical.substring(start, end);
        if (text.isBlank()) {
            return;
        }
        paragraphs.add(new Span(start, end, clauseTitle(text.trim())));
    }

    /** 十进制和中文序号。项目符号和其他格式不加前缀。 */
    private static String numberLabel(XWPFDocument document, XWPFParagraph paragraph, List<NumberTrack> tracks) {
        BigInteger numId = paragraph.getNumID();
        // 没有编号实例。
        if (numId == null || numId.signum() <= 0) {
            return "";
        }
        BigInteger ilvl = paragraph.getNumIlvl();
        int level = ilvl == null ? 0 : ilvl.intValue();
        // 级别超出九级。
        if (level < 0 || level > 8) {
            return "";
        }
        XWPFNumbering numbering = document.getNumbering();
        if (numbering == null) {
            return "";
        }
        BigInteger abstractId = numbering.getAbstractNumID(numId);
        if (abstractId == null) {
            return "";
        }
        var abstractNum = numbering.getAbstractNum(abstractId);
        if (abstractNum == null || abstractNum.getCTAbstractNum() == null) {
            return "";
        }
        CTLvl current = levelOf(abstractNum.getCTAbstractNum().getLvlArray(), level);
        if (current == null || current.getLvlText() == null || current.getLvlText().getVal() == null) {
            return "";
        }
        String fmt = current.getNumFmt() == null || current.getNumFmt().getVal() == null
                ? "" : current.getNumFmt().getVal().toString();
        // 十进制和中文序号才加前缀。
        if (!chineseFormat(fmt) && !"chineseLegalSimplified".equalsIgnoreCase(fmt)
                && !"decimal".equalsIgnoreCase(fmt)) {
            return "";
        }
        int start = 1;
        if (current.getStart() != null && current.getStart().getVal() != null) {
            start = current.getStart().getVal().intValue();
        }
        NumberTrack track = trackFor(tracks, numId);
        advance(track, level, start);
        return render(current.getLvlText().getVal(), track, abstractNum.getCTAbstractNum().getLvlArray());
    }

    /** 按级别号取出定义。 */
    private static CTLvl levelOf(CTLvl[] levels, int level) {
        if (levels == null) {
            return null;
        }
        for (CTLvl candidate : levels) {
            if (candidate.getIlvl() != null && candidate.getIlvl().intValue() == level) {
                return candidate;
            }
        }
        return null;
    }

    /** 同一编号实例共用一组序号。 */
    private static NumberTrack trackFor(List<NumberTrack> tracks, BigInteger numId) {
        for (NumberTrack track : tracks) {
            if (numId.equals(track.numId)) {
                return track;
            }
        }
        NumberTrack created = new NumberTrack(numId);
        tracks.add(created);
        return created;
    }

    /** 本级加一，更深的级清零。第一次用起始值。 */
    private static void advance(NumberTrack track, int level, int start) {
        for (int deeper = level + 1; deeper < track.counts.length; deeper++) {
            track.counts[deeper] = 0;
        }
        if (track.counts[level] == 0) {
            track.counts[level] = start;
            return;
        }
        track.counts[level] = track.counts[level] + 1;
    }

    /** 把 %1、%2 换成对应级的数字。 */
    private static String render(String template, NumberTrack track, CTLvl[] levels) {
        String rendered = template;
        for (int n = 9; n >= 1; n--) {
            rendered = rendered.replace("%" + n, decimalAt(track, levels, n - 1));
        }
        return rendered.trim();
    }

    /** 这一级已经出现过的数字。中文序号写成读法，一万及以上仍用阿拉伯数字。 */
    private static String decimalAt(NumberTrack track, CTLvl[] levels, int level) {
        if (level < 0 || level >= track.counts.length) {
            return "";
        }
        int value = track.counts[level];
        CTLvl defined = levelOf(levels, level);
        if (value == 0) {
            if (defined != null && defined.getStart() != null && defined.getStart().getVal() != null) {
                value = defined.getStart().getVal().intValue();
            } else {
                value = 1;
            }
        }
        String fmt = defined == null || defined.getNumFmt() == null || defined.getNumFmt().getVal() == null
                ? "" : defined.getNumFmt().getVal().toString();
        // 中文序号。大写中文另走一套数字。
        if ("chineseLegalSimplified".equalsIgnoreCase(fmt)) {
            return chineseLegal(value);
        }
        if (chineseFormat(fmt)) {
            return chineseCounting(value);
        }
        return Integer.toString(value);
    }

    /** 普通中文序号，含千分读法。一万及以上仍用阿拉伯数字。 */
    private static boolean chineseFormat(String fmt) {
        return "chineseCounting".equalsIgnoreCase(fmt) || "chineseCountingThousand".equalsIgnoreCase(fmt);
    }

    /** 一万以内写成中文。十、十一、一百、一千、一千零一十按读法。 */
    private static String chineseCounting(int value) {
        if (value <= 0 || value >= 10000) {
            return Integer.toString(value);
        }
        if (value < 1000) {
            return belowThousand(value);
        }
        int thousands = value / 1000;
        int rest = value % 1000;
        String head = String.valueOf(CN_DIGITS.charAt(thousands)) + "千";
        // 整千不再带后位。
        if (rest == 0) {
            return head;
        }
        // 百位是零才写零。十到十九补一。
        if (rest < 10) {
            return head + "零" + CN_DIGITS.charAt(rest);
        }
        if (rest < 20) {
            return head + "零一" + belowHundred(rest);
        }
        if (rest < 100) {
            return head + "零" + belowHundred(rest);
        }
        return head + belowThousand(rest);
    }

    /** 一千以内的读法。一百以内仍按十的读法。 */
    private static String belowThousand(int value) {
        if (value < 100) {
            return belowHundred(value);
        }
        int hundreds = value / 100;
        int rest = value % 100;
        String hundredText = String.valueOf(CN_DIGITS.charAt(hundreds)) + "百";
        // 整百不再带个位。
        if (rest == 0) {
            return hundredText;
        }
        // 十位是零才写零。
        if (rest < 10) {
            return hundredText + "零" + CN_DIGITS.charAt(rest);
        }
        // 一百一十不能收成一百十。
        if (rest < 20) {
            return hundredText + "一" + belowHundred(rest);
        }
        return hundredText + belowHundred(rest);
    }

    /** 一百以内的读法。一十读成十。 */
    private static String belowHundred(int value) {
        if (value < 10) {
            return String.valueOf(CN_DIGITS.charAt(value));
        }
        int tens = value / 10;
        int ones = value % 10;
        // 一十读成十。
        String tenText = tens == 1 ? "十" : String.valueOf(CN_DIGITS.charAt(tens)) + "十";
        if (ones == 0) {
            return tenText;
        }
        return tenText + CN_DIGITS.charAt(ones);
    }

    /** 大写中文序号。壹仟、壹佰、壹拾。一万及以上仍用阿拉伯数字。 */
    private static String chineseLegal(int value) {
        if (value <= 0 || value >= 10000) {
            return Integer.toString(value);
        }
        if (value >= 1000) {
            int thousands = value / 1000;
            int rest = value % 1000;
            String head = String.valueOf(CN_LEGAL.charAt(thousands)) + "仟";
            if (rest == 0) {
                return head;
            }
            if (rest < 100) {
                return head + "零" + legalBelowHundred(rest);
            }
            return head + legalBelowThousand(rest);
        }
        return legalBelowThousand(value);
    }

    /** 大写中文的一千以内。 */
    private static String legalBelowThousand(int value) {
        if (value < 100) {
            return legalBelowHundred(value);
        }
        int hundreds = value / 100;
        int rest = value % 100;
        String hundredText = String.valueOf(CN_LEGAL.charAt(hundreds)) + "佰";
        if (rest == 0) {
            return hundredText;
        }
        if (rest < 10) {
            return hundredText + "零" + CN_LEGAL.charAt(rest);
        }
        // 壹佰壹拾，不能收成壹佰拾。
        if (rest < 20) {
            return hundredText + "壹" + legalBelowHundred(rest);
        }
        return hundredText + legalBelowHundred(rest);
    }

    /** 大写中文的一百以内。壹拾读成拾。 */
    private static String legalBelowHundred(int value) {
        if (value < 10) {
            return String.valueOf(CN_LEGAL.charAt(value));
        }
        int tens = value / 10;
        int ones = value % 10;
        String tenText = tens == 1 ? "拾" : String.valueOf(CN_LEGAL.charAt(tens)) + "拾";
        if (ones == 0) {
            return tenText;
        }
        return tenText + CN_LEGAL.charAt(ones);
    }

    private static boolean clauseTitle(String trimmed) {
        return ARTICLE_CN.matcher(trimmed).lookingAt() || ARTICLE_DIGIT.matcher(trimmed).lookingAt();
    }

    private static boolean headingStyle(XWPFParagraph paragraph) {
        String styleId = paragraph.getStyle();
        if (styleId == null || styleId.isBlank()) {
            return false;
        }
        if (styleId.toLowerCase(Locale.ROOT).startsWith("heading")) {
            return true;
        }
        XWPFStyles styles = paragraph.getDocument().getStyles();
        if (styles == null) {
            return false;
        }
        XWPFStyle style = styles.getStyle(styleId);
        if (style == null || style.getName() == null) {
            return false;
        }
        String name = style.getName().toLowerCase(Locale.ROOT);
        return name.startsWith("heading") || name.startsWith("标题");
    }

    private static String stripTrailing(String text) {
        int end = text.length();
        while (end > 0 && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end);
    }

    private static String clauseCode(int index) {
        return String.format(Locale.ROOT, "c%04d", index);
    }

    /** 同一编号实例已经用过的各级序号。 */
    private static final class NumberTrack {
        /** 编号实例。 */
        private final BigInteger numId;
        /** 各级当前序号，0 表示这一级还没出现。 */
        private final int[] counts = new int[9];

        private NumberTrack(BigInteger numId) {
            this.numId = numId;
        }
    }

    private record Span(int start, int end, boolean heading) {
    }

    private record ClauseSpan(int start, int end, String code) {
    }

    private record Parsed(String canonical, List<Span> paragraphs, SegmentMode mode, List<ClauseSpan> clauses,
                          List<TextAnchor> anchors, List<ExcludedPart> excluded) {
    }

    /** 一条能从规范文本偏移找回的来源。run 下标不含右端。 */
    private record TextAnchor(DocumentPart part, String unitCode, int runStart, int runEnd, String sourceText,
                              int canonicalStart, int canonicalEnd) {
    }

    private record ExcludedPart(DocumentPart part, String text) {
    }
}
