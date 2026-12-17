package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.EntitySource;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.EntityValueType;
import com.moonligh.contract.api.enums.LiabilityCapBasis;
import com.moonligh.contract.api.enums.PartySide;
import com.moonligh.contract.store.ContractRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从条款正文抽出十类要素。只使用解析器，不调用模型。
 */
final class EntityCellParser {
    private static final Pattern DIGIT_DAYS = Pattern.compile("(\\d+)\\s*日");
    private static final Pattern CN_DAYS = Pattern.compile("([一二三四五六七八九十百]+)\\s*日");
    private static final Pattern PER_10000 = Pattern.compile("万分之\\s*(\\d+|[一二三四五六七八九十])");
    private static final Pattern FIGURES = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*万元|(\\d+(?:\\.\\d+)?)\\s*元");
    private static final Pattern WORDS = Pattern.compile("人民币([零一二三四五六七八九十百千万亿]+)\\s*元");
    private static final Pattern FORUM = Pattern.compile("([^。\\n]{2,40}(?:人民法院|仲裁委员会))");
    private static final Pattern PARTY_A = Pattern.compile("甲方[:：]\\s*([^，。；\\n]{2,40})");
    private static final Pattern PARTY_B = Pattern.compile("乙方[:：]\\s*([^，。；\\n]{2,40})");
    private static final BigDecimal FEN_PER_YUAN = new BigDecimal("100");
    private static final BigDecimal FEN_PER_WAN_YUAN = new BigDecimal("1000000");
    private static final String CURRENCY_CNY = "CNY";
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private EntityCellParser() {
    }

    /**
     * 按条款抽出单元格。主键先为 0，由调用方换成文档内主键。
     *
     * @param clauses 已落库的条款
     * @return 解析器来源、单来源状态的单元格
     */
    static List<ContractRepository.Cell> extract(List<ContractRepository.Clause> clauses) {
        List<ContractRepository.Cell> cells = new ArrayList<>();
        for (ContractRepository.Clause clause : clauses) {
            // 付款天数只从含付款或支付的条款抽。
            if (clause.text().contains("付款") || clause.text().contains("支付")) {
                addDays(cells, clause, EntityType.PAYMENT_PERIOD_DAYS);
            }
            // 验收天数只从含验收的条款抽。
            if (clause.text().contains("验收")) {
                addDays(cells, clause, EntityType.ACCEPTANCE_PERIOD_DAYS);
            }
            // 补救期只从含解除或催告的条款抽。
            if (clause.text().contains("解除") || clause.text().contains("催告")) {
                addDays(cells, clause, EntityType.CURE_PERIOD_DAYS);
            }
            addDamages(cells, clause);
            addPrice(cells, clause);
            addFigures(cells, clause);
            addWords(cells, clause);
            addLiability(cells, clause);
            addForum(cells, clause);
            addParty(cells, clause, PARTY_A, PartySide.PARTY_A);
            addParty(cells, clause, PARTY_B, PartySide.PARTY_B);
        }
        return cells;
    }

    /**
     * 同一条款里每一处「数字或中文数字 + 日」各记一条。
     */
    private static void addDays(List<ContractRepository.Cell> cells, ContractRepository.Clause clause,
                                EntityType type) {
        Matcher digits = DIGIT_DAYS.matcher(clause.text());
        while (digits.find()) {
            // 阿拉伯数字天数。
            cells.add(numberCell(clause, type, new BigDecimal(digits.group(1)), digits.group(),
                    digits.start(), digits.end()));
        }
        Matcher chinese = CN_DAYS.matcher(clause.text());
        while (chinese.find()) {
            // 中文数字天数。和阿拉伯数字区间重叠的不再记一次。
            if (overlaps(cells, clause, chinese.start(), chinese.end())) {
                continue;
            }
            cells.add(numberCell(clause, type, new BigDecimal(chineseNumber(chinese.group(1))),
                    chinese.group(), chinese.start(), chinese.end()));
        }
    }

    /**
     * 出现「万分之」才记日违约金。万分之五记为 5。
     */
    private static void addDamages(List<ContractRepository.Cell> cells, ContractRepository.Clause clause) {
        Matcher matcher = PER_10000.matcher(clause.text());
        while (matcher.find()) {
            int rate = matcher.group(1).chars().allMatch(Character::isDigit)
                    ? Integer.parseInt(matcher.group(1))
                    : chineseNumber(matcher.group(1));
            cells.add(numberCell(clause, EntityType.DELAY_DAMAGES_DAILY_PER_10000, new BigDecimal(rate),
                    matcher.group(), matcher.start(), matcher.end()));
        }
    }

    /**
     * 条款在谈价款、价格、单价或货款，并且写出金额时，记价款。见到人民币或元，币种为 CNY。
     */
    private static void addPrice(List<ContractRepository.Cell> cells, ContractRepository.Clause clause) {
        String text = clause.text();
        if (!text.contains("价款") && !text.contains("价格") && !text.contains("单价") && !text.contains("货款")) {
            return;
        }
        Matcher figures = FIGURES.matcher(text);
        if (!figures.find()) {
            return;
        }
        BigDecimal fen = toFen(figures);
        String currency = text.contains("人民币") || text.contains("元") ? CURRENCY_CNY : null;
        cells.add(new ContractRepository.Cell(0L, clause.documentId(), clause.id(), EntityType.PRICE_AMOUNT,
                EntitySource.PARSER, EntityCellStatus.SINGLE_SOURCE, EntityValueType.NUMBER, currency, fen,
                null, null, figures.group(), clause.start() + figures.start(), clause.start() + figures.end()));
    }

    /**
     * 小写金额按元或万元换算成分。
     */
    private static void addFigures(List<ContractRepository.Cell> cells, ContractRepository.Clause clause) {
        Matcher figures = FIGURES.matcher(clause.text());
        while (figures.find()) {
            cells.add(numberCell(clause, EntityType.AMOUNT_IN_FIGURES, toFen(figures), figures.group(),
                    figures.start(), figures.end()));
        }
    }

    /**
     * 大写金额是「人民币」加中文数字加「元」，换算成分。
     */
    private static void addWords(List<ContractRepository.Cell> cells, ContractRepository.Clause clause) {
        Matcher words = WORDS.matcher(clause.text());
        while (words.find()) {
            BigDecimal fen = new BigDecimal(chineseNumber(words.group(1))).multiply(FEN_PER_YUAN);
            cells.add(numberCell(clause, EntityType.AMOUNT_IN_WORDS, fen, words.group(),
                    words.start(), words.end()));
        }
    }

    /**
     * 含赔偿或责任，且写了不超过。已付或合同价款记合同价款，否则有具体金额时记固定金额。
     */
    private static void addLiability(List<ContractRepository.Cell> cells, ContractRepository.Clause clause) {
        String text = clause.text();
        if ((!text.contains("赔偿") && !text.contains("责任")) || !text.contains("不超过")) {
            return;
        }
        LiabilityCapBasis basis;
        int start;
        int end;
        String raw;
        if (text.contains("已付") || text.contains("合同价款")) {
            basis = LiabilityCapBasis.CONTRACT_PRICE;
            start = text.contains("已付") ? text.indexOf("已付") : text.indexOf("合同价款");
            raw = text.contains("已付") ? "已付" : "合同价款";
            end = start + raw.length();
        } else {
            Matcher figures = FIGURES.matcher(text);
            if (!figures.find()) {
                return;
            }
            basis = LiabilityCapBasis.FIXED_AMOUNT;
            start = figures.start();
            end = figures.end();
            raw = figures.group();
        }
        cells.add(new ContractRepository.Cell(0L, clause.documentId(), clause.id(), EntityType.LIABILITY_CAP_BASIS,
                EntitySource.PARSER, EntityCellStatus.SINGLE_SOURCE, EntityValueType.TEXT, null, null, basis,
                null, raw, clause.start() + start, clause.start() + end));
    }

    /**
     * 法院或仲裁机构名称去掉空白。
     */
    private static void addForum(List<ContractRepository.Cell> cells, ContractRepository.Clause clause) {
        Matcher forum = FORUM.matcher(clause.text());
        while (forum.find()) {
            String raw = forum.group(1);
            cells.add(textCell(clause, EntityType.DISPUTE_FORUM, WHITESPACE.matcher(raw).replaceAll(""), null, raw,
                    forum.start(1), forum.end(1)));
        }
    }

    /**
     * 甲方或乙方名称去掉全部空白。
     */
    private static void addParty(List<ContractRepository.Cell> cells, ContractRepository.Clause clause,
                                 Pattern pattern, PartySide side) {
        Matcher matcher = pattern.matcher(clause.text());
        while (matcher.find()) {
            String raw = matcher.group(1);
            cells.add(textCell(clause, EntityType.PARTY_NAME, WHITESPACE.matcher(raw).replaceAll(""), side, raw,
                    matcher.start(1), matcher.end(1)));
        }
    }

    /** 元乘 100，万元再乘 10000，得到分。 */
    private static BigDecimal toFen(Matcher figures) {
        if (figures.group(1) != null) {
            return new BigDecimal(figures.group(1)).multiply(FEN_PER_WAN_YUAN);
        }
        return new BigDecimal(figures.group(2)).multiply(FEN_PER_YUAN);
    }

    /** 这段区间是否已经抽过天数。 */
    private static boolean overlaps(List<ContractRepository.Cell> cells, ContractRepository.Clause clause,
                                    int start, int end) {
        int absoluteStart = clause.start() + start;
        int absoluteEnd = clause.start() + end;
        for (ContractRepository.Cell cell : cells) {
            if (cell.clauseId() == clause.id() && cell.charStart() < absoluteEnd && absoluteStart < cell.charEnd()) {
                return true;
            }
        }
        return false;
    }

    /** 数值单元格，主键留给调用方填写。 */
    private static ContractRepository.Cell numberCell(ContractRepository.Clause clause, EntityType type,
                                                      BigDecimal number, String raw, int start, int end) {
        return new ContractRepository.Cell(0L, clause.documentId(), clause.id(), type, EntitySource.PARSER,
                EntityCellStatus.SINGLE_SOURCE, EntityValueType.NUMBER, null, number, null, null, raw,
                clause.start() + start, clause.start() + end);
    }

    /** 文本单元格，主键留给调用方填写。 */
    private static ContractRepository.Cell textCell(ContractRepository.Clause clause, EntityType type, String text,
                                                    PartySide side, String raw, int start, int end) {
        return new ContractRepository.Cell(0L, clause.documentId(), clause.id(), type, EntitySource.PARSER,
                EntityCellStatus.SINGLE_SOURCE, EntityValueType.TEXT, text, null, null, side, raw,
                clause.start() + start, clause.start() + end);
    }

    /**
     * 中文整数。十、百、千、万按位累加。
     */
    private static int chineseNumber(String text) {
        int total = 0;
        int current = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '十') {
                total += (current == 0 ? 1 : current) * 10;
                current = 0;
            } else if (ch == '百') {
                total += (current == 0 ? 1 : current) * 100;
                current = 0;
            } else if (ch == '千') {
                total += (current == 0 ? 1 : current) * 1000;
                current = 0;
            } else if (ch == '万') {
                total = (total + current) * 10000;
                current = 0;
            } else if (ch == '亿') {
                total = (total + current) * 100000000;
                current = 0;
            } else {
                current = "零一二三四五六七八九".indexOf(ch);
                if (current < 0) {
                    current = 0;
                }
            }
        }
        return total + current;
    }
}
