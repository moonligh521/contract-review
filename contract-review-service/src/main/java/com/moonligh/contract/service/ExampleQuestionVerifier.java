package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.ModelRelation;

/** 示例包检索问题的本地核验。引用必须是条款原文的切片。没有对应问题时返回空，审查记为模型不可用。 */
final class ExampleQuestionVerifier {
    private ExampleQuestionVerifier() {
    }

    /**
     * 本地核验结果。建议条号只表示模型说过，不会写入依据。
     *
     * @param suggestedArticle 模型建议的条号，可空
     */
    record Verdict(ModelRelation relation, int start, int end, String quote, String suggestedArticle) {
        Verdict(ModelRelation relation, int start, int end, String quote) {
            this(relation, start, end, quote, null);
        }
    }

    static Verdict verify(String checkCode, String question, String clause) {
        return verify(checkCode, clause);
    }

    static Verdict verify(String checkCode, String clause) {
        return switch (checkCode) {
            case "price-and-tax" -> price(clause);
            case "acceptance-deemed" -> mentioned(clause, "验收",
                    clause.contains("视为验收") || (clause.contains("异议") && clause.contains("逾期")));
            case "title-retention" -> mentioned(clause, "所有权",
                    clause.contains("付清") && (clause.contains("出卖人") || clause.contains("卖方")));
            case "liability-cap" -> mentioned(clause, clause.contains("赔偿") || clause.contains("责任上限"),
                    clause.contains("已付"));
            case "wilful-carveout" -> mentioned(clause,
                    clause.contains("免责") || clause.contains("限责") || clause.contains("赔偿"),
                    clause.contains("故意") && clause.contains("重大过失"));
            case "termination-cure" -> mentioned(clause, clause.contains("解除") || clause.contains("催告"),
                    clause.contains("补救") || clause.contains("催告"));
            default -> null;
        };
    }

    private static Verdict price(String clause) {
        // 货款与价款、价格、单价是同一种价款条款。
        boolean aboutPrice = clause.contains("价款") || clause.contains("价格")
                || clause.contains("单价") || clause.contains("货款");
        if (!aboutPrice) {
            return notThis();
        }
        boolean currency = clause.contains("人民币") || clause.contains("元");
        boolean tax = clause.contains("含税") || clause.contains("不含税");
        boolean node = clause.contains("支付") || clause.contains("付款");
        return currency && tax && node ? whole(ModelRelation.MEETS, clause) : whole(ModelRelation.VIOLATES, clause);
    }

    private static Verdict mentioned(String clause, String topic, boolean meets) {
        if (!clause.contains(topic)) {
            return notThis();
        }
        return meets ? whole(ModelRelation.MEETS, clause) : whole(ModelRelation.VIOLATES, clause);
    }

    private static Verdict mentioned(String clause, boolean about, boolean meets) {
        if (!about) {
            return notThis();
        }
        return meets ? whole(ModelRelation.MEETS, clause) : whole(ModelRelation.VIOLATES, clause);
    }

    private static Verdict notThis() {
        return new Verdict(ModelRelation.NOT_THIS_CLAUSE, 0, 0, "");
    }

    private static Verdict whole(ModelRelation relation, String clause) {
        return new Verdict(relation, 0, clause.length(), clause);
    }
}
