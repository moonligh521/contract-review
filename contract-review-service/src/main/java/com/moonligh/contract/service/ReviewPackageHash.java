package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moonligh.consult.framework.Digests;
import com.moonligh.contract.api.enums.FindingKind;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.InsertionAnchorType;
import com.moonligh.contract.api.enums.RevisionFlag;
import com.moonligh.contract.api.enums.RevisionTargetType;
import com.moonligh.contract.api.review.CheckSummary;
import com.moonligh.contract.api.review.CoverageItem;
import com.moonligh.contract.api.review.EvidenceDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.FindingLegalBasisItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.api.revision.RevisionItem;
import com.moonligh.contract.api.revision.RevisionTargetDto;
import com.moonligh.contract.store.ContractRepository;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 完整审查包的规范 JSON 哈希。阶段、文件名和时间不进入载荷。
 */
final class ReviewPackageHash {
    private ReviewPackageHash() {
    }

    /**
     * 按设计固定字段计算审查包哈希。
     *
     * @param mapper JSON 工厂
     * @param review 审查身份和规则包
     * @param document 文档身份
     * @param checks 检查执行
     * @param coverage 逐条款覆盖
     * @param findings 发现
     * @param revisions 修订
     * @return 小写十六进制 SHA-256
     */
    static String of(ObjectMapper mapper, ReviewDetail review, ContractRepository.StoredDocument document,
                     List<CheckSummary> checks, List<CoverageItem> coverage,
                     List<FindingItem> findings, List<RevisionItem> revisions) {
        ObjectNode root = mapper.createObjectNode();
        root.put("reviewId", review.getReviewId());
        root.put("matterId", review.getMatterId());
        root.put("documentId", review.getDocumentId());
        root.put("contentSha256", document.upload().getContentSha256());
        ObjectNode playbook = root.putObject("playbook");
        playbook.put("code", review.getPlaybook().getPlaybookCode());
        playbook.put("version", review.getPlaybook().getVersion());
        playbook.put("contentSha256", review.getPlaybook().getContentSha256());
        root.set("execution", execution(mapper, review));
        root.set("checks", checks(mapper, checks));
        root.set("coverage", coverage(mapper, coverage));
        root.set("findings", findings(mapper, findings));
        root.set("revisions", revisions(mapper, revisions));
        root.set("openRedLines", redLines(mapper, findings));
        return Digests.sha256Hex(CanonicalJson.of(root).getBytes(StandardCharsets.UTF_8));
    }

    private static ObjectNode execution(ObjectMapper mapper, ReviewDetail review) {
        ObjectNode node = mapper.createObjectNode();
        var snapshot = review.getExecutionSnapshot();
        node.put("applicationBuild", snapshot == null ? "" : text(snapshot.getApplicationBuild()));
        node.put("ruleExecutorVersion", snapshot == null ? "" : text(snapshot.getRuleExecutorVersion()));
        node.put("docxParserVersion", snapshot == null ? "" : text(snapshot.getDocxParserVersion()));
        node.put("segmenterVersion", snapshot == null ? "" : text(snapshot.getSegmenterVersion()));
        node.put("outputSchemaVersion", snapshot == null ? "" : text(snapshot.getOutputSchemaVersion()));
        return node;
    }

    /** 检查按执行顺序，也就是配置顺序。 */
    private static ArrayNode checks(ObjectMapper mapper, List<CheckSummary> checks) {
        List<CheckSummary> ordered = new ArrayList<>(checks);
        ordered.sort(Comparator.comparingLong(item -> item.getCheckExecutionId() == null ? 0L : item.getCheckExecutionId()));
        ArrayNode array = mapper.createArrayNode();
        for (CheckSummary check : ordered) {
            ObjectNode node = mapper.createObjectNode();
            node.put("checkExecutionId", check.getCheckExecutionId());
            node.put("checkCode", text(check.getCheckCode()));
            node.put("status", check.getStatus() == null ? 0 : check.getStatus().getCode());
            array.add(node);
        }
        return array;
    }

    /** 覆盖先按检查，再按条款。 */
    private static ArrayNode coverage(ObjectMapper mapper, List<CoverageItem> coverage) {
        List<CoverageItem> ordered = new ArrayList<>(coverage);
        ordered.sort(Comparator
                .comparingLong((CoverageItem item) -> item.getCheckExecutionId() == null ? 0L : item.getCheckExecutionId())
                .thenComparingLong(item -> item.getClauseId() == null ? 0L : item.getClauseId()));
        ArrayNode array = mapper.createArrayNode();
        for (CoverageItem item : ordered) {
            ObjectNode node = mapper.createObjectNode();
            node.put("checkExecutionId", item.getCheckExecutionId());
            node.put("checkCode", text(item.getCheckCode()));
            node.put("clauseId", item.getClauseId());
            node.put("status", item.getExecutionStatus() == null ? 0 : item.getExecutionStatus().getCode());
            array.add(node);
        }
        return array;
    }

    private static ArrayNode findings(ObjectMapper mapper, List<FindingItem> findings) {
        List<FindingItem> ordered = new ArrayList<>(findings);
        ordered.sort(ReviewPackageHash::compareFindings);
        ArrayNode array = mapper.createArrayNode();
        for (FindingItem finding : ordered) {
            ObjectNode node = mapper.createObjectNode();
            node.put("findingId", finding.getFindingId());
            node.put("kind", finding.getFindingKind() == null ? 0 : finding.getFindingKind().getCode());
            node.put("checkCode", text(finding.getCheckCode()));
            node.put("status", finding.getStatus() == null ? 0 : finding.getStatus().getCode());
            node.put("clauseId", finding.getClauseId());
            node.put("charStart", start(finding.getEvidence()));
            node.put("charEnd", end(finding.getEvidence()));
            node.put("quote", finding.getEvidence() == null ? "" : text(finding.getEvidence().getQuote()));
            node.put("absenceCoverageCheckExecutionId", finding.getAbsenceCoverageCheckExecutionId());
            node.set("legalBases", bases(mapper, finding));
            array.add(node);
        }
        return array;
    }

    /** 有条款发现在前。缺失发现按检查、状态和覆盖执行标识。 */
    private static int compareFindings(FindingItem left, FindingItem right) {
        int kind = kind(left) - kind(right);
        if (kind != 0) {
            return kind;
        }
        int check = text(left.getCheckCode()).compareTo(text(right.getCheckCode()));
        if (kind(left) == FindingKind.ABSENCE.getCode()) {
            if (check != 0) {
                return check;
            }
            int status = status(left) - status(right);
            if (status != 0) {
                return status;
            }
            int absence = Long.compare(number(left.getAbsenceCoverageCheckExecutionId()),
                    number(right.getAbsenceCoverageCheckExecutionId()));
            if (absence != 0) {
                return absence;
            }
            return Long.compare(number(left.getFindingId()), number(right.getFindingId()));
        }
        if (check != 0) {
            return check;
        }
        int clause = Long.compare(number(left.getClauseId()), number(right.getClauseId()));
        if (clause != 0) {
            return clause;
        }
        int start = Integer.compare(start(left.getEvidence()), start(right.getEvidence()));
        if (start != 0) {
            return start;
        }
        int end = Integer.compare(end(left.getEvidence()), end(right.getEvidence()));
        if (end != 0) {
            return end;
        }
        int status = status(left) - status(right);
        if (status != 0) {
            return status;
        }
        return Long.compare(number(left.getFindingId()), number(right.getFindingId()));
    }

    /** 依据按类型和快照主键。 */
    private static ArrayNode bases(ObjectMapper mapper, FindingItem finding) {
        List<FindingLegalBasisItem> ordered = new ArrayList<>();
        if (finding.getLegalBases() != null) {
            ordered.addAll(finding.getLegalBases());
        }
        ordered.sort(Comparator
                .comparingInt((FindingLegalBasisItem item) -> item.getBasisType() == null ? 0 : item.getBasisType().getCode())
                .thenComparingLong(item -> item.getSnapshotId() == null ? 0L : item.getSnapshotId()));
        ArrayNode array = mapper.createArrayNode();
        for (FindingLegalBasisItem basis : ordered) {
            ObjectNode node = mapper.createObjectNode();
            node.put("snapshotId", basis.getSnapshotId());
            node.put("basisType", basis.getBasisType() == null ? 0 : basis.getBasisType().getCode());
            node.put("articleNumber", text(basis.getArticleNumber()));
            node.put("contentSha256", text(basis.getContentSha256()));
            array.add(node);
        }
        return array;
    }

    private static ArrayNode revisions(ObjectMapper mapper, List<RevisionItem> revisions) {
        List<RevisionItem> ordered = new ArrayList<>(revisions);
        ordered.sort(ReviewPackageHash::compareRevisions);
        ArrayNode array = mapper.createArrayNode();
        for (RevisionItem revision : ordered) {
            ObjectNode node = mapper.createObjectNode();
            node.put("revisionId", revision.getRevisionId());
            node.put("action", revision.getAction() == null ? 0 : revision.getAction().getCode());
            RevisionTargetDto target = revision.getTarget();
            node.put("targetType", target == null || target.getType() == null ? 0 : target.getType().getCode());
            node.put("anchorType", target == null || target.getAnchorType() == null ? 0 : target.getAnchorType().getCode());
            node.put("clauseId", target == null ? null : target.getClauseId());
            node.put("charStart", target == null || target.getCharStart() == null ? 0 : target.getCharStart());
            node.put("charEnd", target == null || target.getCharEnd() == null ? 0 : target.getCharEnd());
            node.put("charOffset", target == null || target.getCharOffset() == null ? 0 : target.getCharOffset());
            node.put("originalText", target == null ? "" : text(target.getOriginalText()));
            node.set("flags", flags(mapper, revision));
            array.add(node);
        }
        return array;
    }

    /** 区间、插入点、整文档分开排。 */
    private static int compareRevisions(RevisionItem left, RevisionItem right) {
        int type = target(left) - target(right);
        if (type != 0) {
            return type;
        }
        if (target(left) == RevisionTargetType.RANGE.getCode()) {
            int start = Integer.compare(bound(left, true), bound(right, true));
            if (start != 0) {
                return start;
            }
            int end = Integer.compare(bound(left, false), bound(right, false));
            if (end != 0) {
                return end;
            }
        } else if (target(left) == RevisionTargetType.INSERTION_POINT.getCode()) {
            int anchor = anchor(left) - anchor(right);
            if (anchor != 0) {
                return anchor;
            }
            int clause = Long.compare(clause(left), clause(right));
            if (clause != 0) {
                return clause;
            }
            int offset = Integer.compare(offset(left), offset(right));
            if (offset != 0) {
                return offset;
            }
        } else {
            int action = action(left) - action(right);
            if (action != 0) {
                return action;
            }
        }
        return Long.compare(number(left.getRevisionId()), number(right.getRevisionId()));
    }

    /** 标记按数字编码升序。 */
    private static ArrayNode flags(ObjectMapper mapper, RevisionItem revision) {
        List<RevisionFlag> ordered = new ArrayList<>();
        if (revision.getFlags() != null) {
            ordered.addAll(revision.getFlags());
        }
        ordered.sort(Comparator.comparingInt(RevisionFlag::getCode));
        ArrayNode array = mapper.createArrayNode();
        for (RevisionFlag flag : ordered) {
            array.add(flag.getCode());
        }
        return array;
    }

    /** 仍开放的红线发现。 */
    private static ArrayNode redLines(ObjectMapper mapper, List<FindingItem> findings) {
        List<Long> ids = new ArrayList<>();
        for (FindingItem finding : findings) {
            if (finding.isRedLine() && finding.getStatus() == CheckStatus.RISK && finding.getFindingId() != null) {
                ids.add(finding.getFindingId());
            }
        }
        ids.sort(Long::compareTo);
        ArrayNode array = mapper.createArrayNode();
        for (Long id : ids) {
            array.add(id);
        }
        return array;
    }

    private static int kind(FindingItem finding) {
        return finding.getFindingKind() == null ? FindingKind.CLAUSE.getCode() : finding.getFindingKind().getCode();
    }

    private static int status(FindingItem finding) {
        return finding.getStatus() == null ? 0 : finding.getStatus().getCode();
    }

    private static int start(EvidenceDto evidence) {
        return evidence == null || evidence.getCharStart() == null ? 0 : evidence.getCharStart();
    }

    private static int end(EvidenceDto evidence) {
        return evidence == null || evidence.getCharEnd() == null ? 0 : evidence.getCharEnd();
    }

    private static int target(RevisionItem revision) {
        if (revision.getTarget() == null || revision.getTarget().getType() == null) {
            return RevisionTargetType.DOCUMENT.getCode();
        }
        return revision.getTarget().getType().getCode();
    }

    private static int anchor(RevisionItem revision) {
        if (revision.getTarget() == null || revision.getTarget().getAnchorType() == null) {
            return InsertionAnchorType.DOCUMENT_END.getCode();
        }
        return revision.getTarget().getAnchorType().getCode();
    }

    private static int action(RevisionItem revision) {
        return revision.getAction() == null ? 0 : revision.getAction().getCode();
    }

    private static int bound(RevisionItem revision, boolean start) {
        if (revision.getTarget() == null) {
            return 0;
        }
        Integer value = start ? revision.getTarget().getCharStart() : revision.getTarget().getCharEnd();
        return value == null ? 0 : value;
    }

    private static int offset(RevisionItem revision) {
        if (revision.getTarget() == null || revision.getTarget().getCharOffset() == null) {
            return 0;
        }
        return revision.getTarget().getCharOffset();
    }

    private static long clause(RevisionItem revision) {
        if (revision.getTarget() == null) {
            return 0L;
        }
        return number(revision.getTarget().getClauseId());
    }

    private static long number(Long value) {
        return value == null ? 0L : value;
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
