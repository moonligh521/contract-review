package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.Drafter;
import com.moonligh.contract.api.enums.RevisionFlag;
import com.moonligh.contract.api.enums.SignOffDecision;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 在模板文本上改写措辞，并挡住跌破数字门槛的结果。 */
final class WordingDrafter {
    private static final Pattern NUMBER = Pattern.compile("[0-9]+|[零一二三四五六七八九十百千万]+");

    private WordingDrafter() {
    }

    /**
     * 一次改写结果。
     *
     * @param text 采用的文本
     * @param drafter 起草来源
     * @param flags 需要加上的标志
     */
    record Draft(String text, Drafter drafter, List<RevisionFlag> flags) {
    }

    /**
     * 三项对照指标。
     *
     * @param redlineMiss 红线漏报数
     * @param unverifiedAsVerified 未核验却写成已核验的条数
     * @param unanchored 无锚点条数
     */
    record Metrics(int redlineMiss, int unverifiedAsVerified, int unanchored) {
    }

    /**
     * 录好的改写保留模板中的数字时采用改写，否则标跌破门槛。
     *
     * @param template 模板文本
     * @param recorded 录好的改写
     * @return 起草结果
     */
    static Draft draft(String template, String recorded) {
        String base = template == null ? "" : template;
        String rewrite = recorded == null ? "" : recorded;
        // 改写把未核验说成已核验，或把红线文案改成空白，就退回模板。
        if (keepTemplate(metrics(base), metrics(rewrite))) {
            return new Draft(base, Drafter.TEMPLATE, List.of());
        }
        if (dropsNumber(base, rewrite)) {
            List<RevisionFlag> flags = new ArrayList<>();
            flags.add(RevisionFlag.FLOOR_DROPPED);
            return new Draft(rewrite, Drafter.MODEL, flags);
        }
        return new Draft(rewrite, Drafter.MODEL, List.of());
    }

    /**
     * 模型侧任一项多于模板侧时，继续用模板。
     *
     * @param template 模板指标
     * @param model 改写指标
     * @return 应退回模板时为 true
     */
    static boolean keepTemplate(Metrics template, Metrics model) {
        return model.redlineMiss() > template.redlineMiss()
                || model.unverifiedAsVerified() > template.unverifiedAsVerified()
                || model.unanchored() > template.unanchored();
    }

    /**
     * 只有批准、且没有跌破门槛的修订能进入训练样本。
     *
     * @param decision 签核决定
     * @param flags 修订标志
     * @return 可以进入时为 true
     */
    static boolean eligible(SignOffDecision decision, List<RevisionFlag> flags) {
        if (decision != SignOffDecision.APPROVE) {
            return false;
        }
        return flags == null || !flags.contains(RevisionFlag.FLOOR_DROPPED);
    }

    /**
     * 从文本数出三项指标。空白算红线漏报，出现「已核验」算未核验被写成已核。
     *
     * @param text 文本
     * @return 指标
     */
    private static Metrics metrics(String text) {
        int redlineMiss = text.isBlank() ? 1 : 0;
        int unverified = text.contains("已核验") ? 1 : 0;
        return new Metrics(redlineMiss, unverified, 0);
    }

    /**
     * 模板里的每一段数字是否都还在改写里。
     *
     * @param template 模板文本
     * @param rewrite 改写
     * @return 少了任一段时为 true
     */
    private static boolean dropsNumber(String template, String rewrite) {
        Matcher matcher = NUMBER.matcher(template);
        while (matcher.find()) {
            if (!rewrite.contains(matcher.group())) {
                return true;
            }
        }
        return false;
    }
}
