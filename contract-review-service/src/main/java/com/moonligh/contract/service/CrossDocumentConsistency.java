package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.FindingKind;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.Severity;
import com.moonligh.contract.api.review.EvidenceDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 比较同一事项里多份文档的价款、付款期限和定义。 */
final class CrossDocumentConsistency {
    private static final Pattern DEFINITION = Pattern.compile("(.{1,40})是指([^。]{1,80})");

    private CrossDocumentConsistency() {
    }

    /**
     * 一个名称和它的释义。
     *
     * @param name 名称
     * @param meaning 释义
     * @param evidence 该侧可定位的原文
     */
    private record Defined(String name, String meaning, EvidenceDto evidence) {
    }

    /**
     * 两侧数值不同时各写一条风险。只有一份文档或只有一侧有值时不写。
     *
     * @param store 仓储
     * @param review 本次审查
     * @return 一致性发现，没有时为空列表
     */
    static List<FindingItem> findings(ContractRepository store, ReviewDetail review) {
        if (review.getMatterId() == null) {
            return List.of();
        }
        List<Long> documentIds = store.findDocumentIds(review.getMatterId());
        // 不足两份文档，没有可比较的另一侧。
        if (documentIds.size() < 2) {
            return List.of();
        }
        List<FindingItem> found = new ArrayList<>();
        FindingItem payment = numberConflict(store, documentIds, EntityType.PAYMENT_PERIOD_DAYS,
                "cross-payment-days");
        if (payment != null) {
            payment.setFindingId(store.nextId());
            found.add(payment);
        }
        FindingItem price = numberConflict(store, documentIds, EntityType.PRICE_AMOUNT, "cross-price");
        if (price != null) {
            price.setFindingId(store.nextId());
            found.add(price);
        }
        FindingItem definition = definitionConflict(store, documentIds);
        if (definition != null) {
            definition.setFindingId(store.nextId());
            found.add(definition);
        }
        return found;
    }

    /**
     * 同一名称的「是指」释义不同时返回一条发现。
     *
     * @param store 仓储
     * @param documentIds 事项下的文档
     * @return 发现。释义相同或没有成对定义时为空
     */
    private static FindingItem definitionConflict(ContractRepository store, List<Long> documentIds) {
        List<Defined> defined = new ArrayList<>();
        for (Long documentId : documentIds) {
            ContractRepository.StoredDocument document = store.findDocument(documentId);
            if (document == null) {
                continue;
            }
            for (Long clauseId : document.clauseIds()) {
                ContractRepository.Clause clause = store.findClause(clauseId);
                if (clause == null || clause.text() == null) {
                    continue;
                }
                Matcher matcher = DEFINITION.matcher(clause.text());
                // 一条条款里可以有多处定义。
                while (matcher.find()) {
                    String quote = clause.text().substring(matcher.start(), matcher.end());
                    defined.add(new Defined(matcher.group(1).trim(), matcher.group(2).trim(),
                            evidence(quote, clause.start() + matcher.start(), clause.start() + matcher.end())));
                }
            }
        }
        for (int left = 0; left < defined.size(); left++) {
            for (int right = left + 1; right < defined.size(); right++) {
                Defined first = defined.get(left);
                Defined second = defined.get(right);
                // 名称相同且释义不同，才是跨文档冲突。
                if (first.name().equals(second.name()) && !first.meaning().equals(second.meaning())) {
                    return finding("cross-definition", List.of(first.evidence(), second.evidence()));
                }
            }
        }
        return null;
    }

    /**
     * 同一类型在不同文档上的数值不一致时返回一条发现。
     *
     * @param store 仓储
     * @param documentIds 事项下的文档
     * @param type 价款或付款期限
     * @param checkCode 检查编码
     * @return 发现。一致或不足两侧时为空
     */
    private static FindingItem numberConflict(ContractRepository store, List<Long> documentIds, EntityType type,
                                              String checkCode) {
        List<EvidenceDto> sides = new ArrayList<>();
        BigDecimal first = null;
        boolean differs = false;
        for (Long documentId : documentIds) {
            ContractRepository.Cell cell = numberCell(store, documentId, type);
            if (cell == null || cell.numberValue() == null) {
                continue;
            }
            // 第一侧记下数值，后面的文档用 compareTo 比较。
            if (first == null) {
                first = cell.numberValue();
            } else if (first.compareTo(cell.numberValue()) != 0) {
                differs = true;
            }
            sides.add(evidenceOf(store, cell));
        }
        if (!differs || sides.size() < 2) {
            return null;
        }
        return finding(checkCode, sides);
    }

    /**
     * 取该文档上第一条未冲突的数值单元格。
     *
     * @param store 仓储
     * @param documentId 文档
     * @param type 要素类型
     * @return 单元格。没有时为空
     */
    private static ContractRepository.Cell numberCell(ContractRepository store, long documentId, EntityType type) {
        for (ContractRepository.Cell cell : store.findCells(documentId)) {
            if (cell.entityType() == type && cell.status() != EntityCellStatus.CONFLICT
                    && cell.numberValue() != null) {
                return cell;
            }
        }
        return null;
    }

    /**
     * 证据优先用条款原文和它在规范文本里的区间。没有条款时用单元格原文。
     *
     * @param store 仓储
     * @param cell 单元格
     * @return 一侧证据
     */
    private static EvidenceDto evidenceOf(ContractRepository store, ContractRepository.Cell cell) {
        ContractRepository.Clause clause = store.findClause(cell.clauseId());
        if (clause != null && clause.text() != null && !clause.text().isEmpty()) {
            return evidence(clause.text(), clause.start(), clause.end());
        }
        String raw = cell.rawText() == null ? "" : cell.rawText();
        return evidence(raw, cell.charStart(), cell.charEnd());
    }

    /**
     * 一条可定位的原文。
     *
     * @param quote 原文
     * @param start 起点
     * @param end 终点
     * @return 证据
     */
    private static EvidenceDto evidence(String quote, int start, int end) {
        EvidenceDto evidence = new EvidenceDto();
        evidence.setQuote(quote);
        evidence.setCharStart(start);
        evidence.setCharEnd(end);
        return evidence;
    }

    /**
     * 组装一条非红线的商业风险。两侧各留一条证据。
     *
     * @param checkCode 检查编码
     * @param sides 两侧原文
     * @return 发现
     */
    private static FindingItem finding(String checkCode, List<EvidenceDto> sides) {
        FindingItem finding = new FindingItem();
        finding.setFindingKind(FindingKind.ABSENCE);
        finding.setCheckCode(checkCode);
        finding.setRiskType(RiskType.COMMERCIAL);
        finding.setStatus(CheckStatus.RISK);
        finding.setSeverity(Severity.HIGH);
        finding.setRedLine(false);
        finding.setAction(FindingAction.COMMENT);
        finding.setEvidences(new ArrayList<>(sides));
        if (!sides.isEmpty()) {
            finding.setEvidence(sides.get(0));
        }
        return finding;
    }
}
