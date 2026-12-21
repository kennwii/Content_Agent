package com.example.contentagent.module;

import com.example.contentagent.config.RulesConfig;
import com.example.contentagent.dto.AgentInput;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 4.2.1 互动理解模块：
 * 弹幕预处理 -> 意图分类 -> 相似问题聚合 -> 高频/刷屏标记 -> 负面反馈提取。
 */
@Component
public class InteractionModule {

    private static final List<String> NEGATIVE_KEYWORDS = List.of(
            "太贵", "贵了", "不值", "差评", "失望", "退货", "不好", "坑", "骗",
            "便宜点", "价格高", "太高", "不买", "不要了", "没效果", "过敏"
    );

    private static final List<String> PURCHASE_KEYWORDS = List.of(
            "怎么买", "链接", "下单", "优惠券", "领券", "包邮", "想要", "回购",
            "囤货", "拍下", "已拍", "什么时候发货"
    );

    private static final List<String> QUESTION_KEYWORDS = List.of(
            "吗", "？", "?", "怎么", "有没有", "能不能", "可不可以", "如何",
            "哪", "多少", "比", "怎么样", "适合", "行不行", "好不好"
    );

    private final RulesConfig rulesConfig;

    public InteractionModule(RulesConfig rulesConfig) {
        this.rulesConfig = rulesConfig;
    }

    public Result analyze(AgentInput input) {
        List<String> messages = input == null || input.getDanmakuData() == null
                ? List.of()
                : input.getDanmakuData().getRecentMessages();

        Map<String, ClusterAccumulator> clusters = new LinkedHashMap<>();
        int negativeMessageCount = 0;

        for (String raw : messages) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String display = raw.trim();
            String normalized = normalize(display);
            if (normalized.isEmpty()) {
                continue;
            }
            String matchedKey = findSimilarKey(clusters, normalized);
            if (matchedKey == null) {
                clusters.put(normalized, new ClusterAccumulator(display, 1, classify(display)));
            } else {
                clusters.get(matchedKey).count++;
            }
            if ("NEGATIVE".equals(classify(display))) {
                negativeMessageCount++;
            }
        }

        List<QuestionStat> stats = new ArrayList<>();
        for (ClusterAccumulator acc : clusters.values()) {
            stats.add(new QuestionStat(acc.display, acc.count, acc.intent));
        }

        QuestionStat topQuestion = null;
        for (QuestionStat stat : stats) {
            if ("NEGATIVE".equals(stat.intent())) {
                continue;
            }
            if (topQuestion == null
                    || stat.count() > topQuestion.count()
                    || (stat.count() == topQuestion.count() && "QUESTION".equals(stat.intent())
                    && !"QUESTION".equals(topQuestion.intent()))) {
                topQuestion = stat;
            }
        }

        int spamThreshold = rulesConfig.getScoring().getSpamThreshold();
        boolean spamDetected = topQuestion != null && topQuestion.count() >= spamThreshold;

        // 合并输入中已经给出的负面反馈，并补充规则识别结果
        Set<String> negativeSet = new LinkedHashSet<>();
        AgentInput.DanmakuData danmaku = input == null ? null : input.getDanmakuData();
        if (danmaku != null && danmaku.getEmotionAnalysis() != null
                && danmaku.getEmotionAnalysis().getNegativeFeedback() != null) {
            for (String feedback : danmaku.getEmotionAnalysis().getNegativeFeedback()) {
                if (feedback != null && !feedback.isBlank()) {
                    negativeSet.add(feedback.trim());
                }
            }
        }
        for (ClusterAccumulator acc : clusters.values()) {
            if ("NEGATIVE".equals(acc.intent)) {
                negativeSet.add(acc.display);
            }
        }

        int negativeCount = Math.max(negativeMessageCount, negativeSet.size());
        boolean priceObjection = negativeSet.stream().anyMatch(this::isPriceRelated);
        boolean purchaseIntent = stats.stream().anyMatch(s -> "PURCHASE".equals(s.intent()));

        Map<String, Integer> highFrequencyWords = new LinkedHashMap<>();
        if (danmaku != null && danmaku.getEmotionAnalysis() != null
                && danmaku.getEmotionAnalysis().getHighFrequencyWords() != null) {
            highFrequencyWords.putAll(danmaku.getEmotionAnalysis().getHighFrequencyWords());
        }

        return new Result(
                stats,
                new ArrayList<>(negativeSet),
                topQuestion == null ? null : topQuestion.text(),
                topQuestion == null ? 0 : topQuestion.count(),
                spamDetected,
                purchaseIntent,
                priceObjection,
                negativeCount,
                highFrequencyWords
        );
    }

    private String findSimilarKey(Map<String, ClusterAccumulator> clusters, String normalized) {
        for (String key : clusters.keySet()) {
            if (key.equals(normalized)) {
                return key;
            }
            if (key.length() >= 2 && normalized.length() >= 2
                    && (key.contains(normalized) || normalized.contains(key))) {
                return key;
            }
        }
        return null;
    }

    String classify(String message) {
        for (String keyword : NEGATIVE_KEYWORDS) {
            if (message.contains(keyword)) {
                return "NEGATIVE";
            }
        }
        for (String keyword : PURCHASE_KEYWORDS) {
            if (message.contains(keyword)) {
                return "PURCHASE";
            }
        }
        for (String keyword : QUESTION_KEYWORDS) {
            if (message.contains(keyword)) {
                return "QUESTION";
            }
        }
        return "OTHER";
    }

    private boolean isPriceRelated(String feedback) {
        return feedback.contains("贵") || feedback.contains("价格") || feedback.contains("不值")
                || feedback.contains("性价比") || feedback.contains("便宜") || feedback.contains("优惠");
    }

    static String normalize(String text) {
        return text.replaceAll("[\\s，。！？、,.!?~～…：:；;\"'“”‘’（）()\\[\\]【】]", "");
    }

    private static class ClusterAccumulator {
        final String display;
        int count;
        final String intent;

        ClusterAccumulator(String display, int count, String intent) {
            this.display = display;
            this.count = count;
            this.intent = intent;
        }
    }

    public record QuestionStat(String text, int count, String intent) {
    }

    public record Result(
            List<QuestionStat> clusters,
            List<String> negativeFeedback,
            String topQuestion,
            int topQuestionCount,
            boolean spamDetected,
            boolean purchaseIntent,
            boolean priceObjection,
            int negativeCount,
            Map<String, Integer> highFrequencyWords
    ) {
    }
}