package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ParseStatus;
import com.moonligh.contract.api.enums.SegmentMode;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.consult.framework.Digests;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** 文档上传、解析与查询。 */
@Service
public class DocumentService {
    public static final long MAX_SIZE = 20L * 1024 * 1024;
    private static final Pattern HEADING = Pattern.compile(
            "^(第[一二三四五六七八九十百千0-9]+[章节条]|[一二三四五六七八九十]+、|\\d+[.、]).*");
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
            byte[] bytes = file.getBytes();
            List<String> paragraphs = lower.endsWith(".txt") ? parseTxt(bytes) : parseDocx(bytes);
            return persist(matterId, role == null ? DocumentRole.MAIN : role, name,
                    lower.endsWith(".txt") ? "text/plain"
                            : "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    bytes, paragraphs);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
        }
    }

    /** get。 */

    public DocumentDetail get(long documentId, String accountId) {
        ContractRepository.StoredDocument document = store.findDocument(documentId);
        if (document == null || !owns(document.upload().getMatterId(), accountId)) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_NOT_FOUND);
        }
        return document.detail();
    }

    private boolean owns(long matterId, String accountId) {
        var matter = store.findMatter(matterId);
        return matter != null && accountId.equals(matter.getCreatedBy());
    }

    private List<String> parseTxt(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8).replace("\r\n", "\n").trim();
        if (text.isEmpty()) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_PARSE_FAILED);
        }
        return List.of(text.split("\\n\\s*\\n+")).stream()
                .map(String::trim).filter(value -> !value.isBlank()).toList();
    }

    private List<String> parseDocx(byte[] bytes) throws IOException {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            List<String> paragraphs = document.getParagraphs().stream()
                    .map(p -> p.getText().trim()).filter(value -> !value.isBlank()).toList();
            if (paragraphs.isEmpty()) {
                throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED);
            }
            return paragraphs;
        }
    }

    private DocumentUpload persist(long matterId, DocumentRole role, String fileName, String mediaType,
                                   byte[] bytes, List<String> paragraphs) {
        long documentId = store.nextId();
        Instant now = Instant.now();
        String canonical = String.join("\n\n", paragraphs);
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        upload.setMatterId(matterId);
        upload.setRole(role);
        upload.setFileName(fileName);
        upload.setMediaType(mediaType);
        upload.setSize((long) bytes.length);
        upload.setContentSha256(Digests.sha256Hex(bytes));
        upload.setParseStatus(ParseStatus.READY);
        upload.setCreatedAt(now);

        List<Long> clauseIds = new ArrayList<>();
        List<ContractRepository.Clause> clauses = new ArrayList<>();
        List<SourceAnchorDto> anchors = new ArrayList<>();
        int offset = 0;
        for (int i = 0; i < paragraphs.size(); i++) {
            String text = paragraphs.get(i);
            long clauseId = store.nextId();
            String code = "C-" + (i + 1);
            clauses.add(new ContractRepository.Clause(
                    clauseId, documentId, code, text, offset, offset + text.length()));
            clauseIds.add(clauseId);
            SourceAnchorDto anchor = new SourceAnchorDto();
            anchor.setAnchorId(store.nextId());
            anchor.setDocumentPart(DocumentPart.BODY);
            anchor.setSourceUnitCode(code);
            anchor.setRunStart(0);
            anchor.setRunEnd(text.length());
            anchor.setSourceText(text);
            anchor.setCanonicalStart(offset);
            anchor.setCanonicalEnd(offset + text.length());
            anchor.setIncludedInReview(true);
            anchors.add(anchor);
            offset += text.length() + 2;
        }

        DocumentDetail detail = new DocumentDetail();
        detail.setDocumentId(documentId);
        detail.setMatterId(matterId);
        detail.setRole(role);
        detail.setFileName(fileName);
        detail.setContentSha256(upload.getContentSha256());
        detail.setParseStatus(ParseStatus.READY);
        detail.setSegmentMode(paragraphs.stream().anyMatch(value -> HEADING.matcher(value).matches())
                ? SegmentMode.HEADING : SegmentMode.PARAGRAPH_FALLBACK);
        detail.setClauseCount(paragraphs.size());
        detail.setSourceUnitCount(paragraphs.size());
        detail.setIncludedSourceUnitCount(paragraphs.size());
        detail.setSourceAnchors(anchors);
        detail.setUpdatedAt(now);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, detail, bytes, canonical, clauseIds));
        clauses.forEach(store::saveClause);
        return upload;
    }
}
