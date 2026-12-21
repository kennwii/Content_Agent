package com.example.contentagent.module;

import com.example.contentagent.config.RulesConfig;
import com.example.contentagent.dto.AgentInput;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.2.4 决策融合与优先级排序：
 * 把互动理解结果、结构引擎建议、后台指标统一打分，按规则处理冲突。
 */
@Component
public class DecisionFusionEngine {

    private final RulesConfig rulesConfig;

    public DecisionFusionEngine(RulesConfig rulesConfig) {
        this.rulesConfig = rulesConfig;
    }

    public Decision decide(com.example.contentagent.dto.AgentInput input,
                           InteractionModule.Result interaction,
                           StructureEngine.Result structure) {
        double wUrgency = rulesConfig.weight("intent-urgency", 0.40);
        double wRepetition = rulesConfig.weight("repetition", 0.25);
        double wBusiness = rulesConfig.weight("business-value", 0.20);
        double wStageFit = rulesConfig.weight("stage-fit", 0.15);

        double conversion = parsePercent(input.getBackendData() == null
                ? "" : input.getBackendData().getConversionRate());
        String clickRate = input.getBackendData() == null
                ? "" : input.getBackendData().getCartClickRate();

        List<Candidate> candidates = new ArrayList<>();

        // 候选 1：弹幕高频 / 普通提问 / 购买意向
        if (interaction.topQuestion() != null) {
            String question = interaction.topQuestion();
            String topic = detectTopic(question);
            boolean skinQuestion = topic.contains("适用性") || topic.contains("成分");
            double urgency = interaction.spamDetected() ? 90 : (interaction.purchaseIntent() ? 80 : 60);
            double repetition = Math.min(100, interaction.topQuestionCount() * 30.0);
            double business = topicBusinessValue(topic, interaction.purchaseIntent());
            double stageFit = stageFit(structure.actionType());

            double score = wUrgency * urgency + wRepetition * repetition
                    + wBusiness * business + wStageFit * stageFit;
            if (interaction.spamDetected()) {
                score += rulesConfig.getConflict().getSpamQuestionBoost();
            }
            score = Math.min(100, score);

            String trigger = "弹幕高频问题:" + topic;
            if (!interaction.spamDetected() && interaction.topQuestionCount() <= 1) {
                trigger = "弹幕提问:" + topic;
            }
            String action = actionForTopic(topic, interaction.purchaseIntent());
            candidates.add(new Candidate("ANSWER_QUESTION", question, trigger, action, score));
        }

        // 候选 2：负面反馈 / 价格异议
        if (!interaction.negativeFeedback().isEmpty()) {
            String feedback = interaction.negativeFeedback().get(0);
            String topic = interaction.priceObjection() ? "价格异议" : "负面反馈";
            double urgency = interaction.priceObjection() ? 88 : 85;
            double repetition = Math.min(100, interaction.negativeCount() * 30.0 + 10);
            double business = 85;
            double stageFit = stageFit(structure.actionType());
            double score = wUrgency * urgency + wRepetition * repetition
                    + wBusiness * business + wStageFit * stageFit;

            String action = interaction.priceObjection()
                    ? "举起价格权益牌，先回应顾虑再讲性价比"
                    : "正视反馈并致歉，说明售后与解决方式";
            String trigger = interaction.priceObjection() ? "负面反馈:价格异议" : "负面反馈:" + feedback;
            candidates.add(new Candidate("HANDLE_OBJECTION", feedback, trigger, action, score));
        }

        // 候选 3：直播阶段任务
        if (structure != null && structure.actionType() != null) {
            String actionType = structure.actionType();
            double urgency = stageUrgency(actionType);
            double repetition = 20;
            double business = stageBusinessValue(actionType);
            // 促单期转化率偏低时，适度提高促单紧迫度
            if ("PROMO".equals(actionType) && conversion > 0 && conversion < 3.0) {
                urgency = Math.min(100, urgency + 5);
            }
            // 购物车点击率上升时，说明促单承接更顺畅
            if ("PROMO".equals(actionType) && clickRate.contains("上升")) {
                business = Math.min(100, business + 3);
            }
            double stageFit = 100;
            double score = wUrgency * urgency + wRepetition * repetition
                    + wBusiness * business + wStageFit * stageFit;

            // 临近阶段结束的收尾窗口，给阶段任务适当加分
            if (structure.progress() >= 1.0 - rulesConfig.getConflict().getClosingWindowRatio()
                    && "PROMO".equals(actionType)) {
                score += rulesConfig.getConflict().getClosingWindowBoost();
            }
            score = Math.min(100, score);

            String trigger = "阶段任务:" + structure.currentStage();
            String action = actionForStage(actionType);
            candidates.add(new Candidate(actionType, null, trigger, action, score));
        }

        if (candidates.isEmpty()) {
            candidates.add(new Candidate("GENERIC", null, "无高优先级信号:保持常规讲解",
                    "按当前节奏继续讲解产品核心卖点", 30));
        }

        candidates.sort((a, b) -> Double.compare(b.score, a.score));
        Candidate best = candidates.get(0);
        String resolutionNote = "";

        // 显式冲突规则：促单任务与刷屏提问冲突时，优先回答刷屏问题
        if ("PROMO".equals(best.actionType) && interaction.spamDetected()) {
            Candidate questionCandidate = candidates.stream()
                    .filter(c -> "ANSWER_QUESTION".equals(c.actionType))
                    .findFirst()
                    .orElse(null);
            if (questionCandidate != null) {
                best = questionCandidate;
            }
        }
        if ("ANSWER_QUESTION".equals(best.actionType) && interaction.spamDetected()
                && "PROMO".equals(structure.actionType())) {
            resolutionNote = "刷屏提问优先于促单任务";
        } else if ("HANDLE_OBJECTION".equals(best.actionType()) && interaction.priceObjection()) {
            resolutionNote = "价格负面反馈优先响应";
        }

        double high = rulesConfig.getScoring().getThresholds().getHigh();
        double medium = rulesConfig.getScoring().getThresholds().getMedium();
        int rounded = (int) Math.round(Math.min(100, best.score()));
        String priority = rounded >= high ? "高" : (rounded >= medium ? "中" : "低");

        return new Decision(
                best.actionType(),
                best.selectedQuestion(),
                priority,
                rounded,
                best.triggerReason(),
                best.actionSuggestion(),
                resolutionNote
        );
    }

    private String detectTopic(String question) {
        if (question == null) {
            return "其他咨询";
        }
        if (question.contains("油皮") || question.contains("油性") || question.contains("干皮")
                || question.contains("敏感") || question.contains("肤质") || question.contains("适用")
                || question.contains("能用") || question.contains("痘痘") || question.contains("毛孔")) {
            return "油皮适用性";
        }
        if (question.contains("小样") || question.contains("试用")) {
            return "小样咨询";
        }
        if (question.contains("大牌") || question.contains("对比") || question.contains("区别")
                || question.contains("比")) {
            return "品牌对比";
        }
        if (question.contains("价格") || question.contains("贵") || question.contains("便宜")
                || question.contains("优惠") || question.contains("值")) {
            return "价格咨询";
        }
        if (question.contains("成分") || question.contains("添加")) {
            return "成分咨询";
        }
        if (question.contains("发货") || question.contains("物流") || question.contains("什么时候")) {
            return "发货时效";
        }
        return "产品咨询";
    }

    private double topicBusinessValue(String topic, boolean purchaseIntent) {
        if (purchaseIntent) {
            return 95;
        }
        return switch (topic) {
            case "油皮适用性", "成分咨询" -> 80;
            case "小样咨询" -> 82;
            case "价格咨询" -> 85;
            case "品牌对比" -> 70;
            case "发货时效" -> 75;
            default -> 65;
        };
    }

    private String actionForTopic(String topic, boolean purchaseIntent) {
        if (purchaseIntent) {
            return "指向购物车并提示下单路径";
        }
        return switch (topic) {
            case "油皮适用性", "成分咨询" -> "拿起产品展示成分表";
            case "小样咨询" -> "举起小样并说明规格";
            case "品牌对比" -> "手持产品对比核心成分表";
            case "价格咨询" -> "展示价格权益并说明使用周期";
            case "发货时效" -> "指向订单说明页并说明发货时效";
            default -> "看向镜头复述问题，随后给出解答";
        };
    }

    private double stageFit(String actionType) {
        if (actionType == null) {
            return 70;
        }
        return switch (actionType) {
            case "QNA" -> 100;
            case "PRESENT" -> 85;
            case "PROMO" -> 70;
            case "OPENING" -> 60;
            case "CLOSING" -> 55;
            default -> 70;
        };
    }

    private double stageUrgency(String actionType) {
        return switch (actionType) {
            case "OPENING" -> 55;
            case "PRESENT" -> 50;
            case "QNA" -> 55;
            case "PROMO" -> 80;
            case "CLOSING" -> 45;
            default -> 50;
        };
    }

    private double stageBusinessValue(String actionType) {
        return switch (actionType) {
            case "OPENING" -> 55;
            case "PRESENT" -> 60;
            case "QNA" -> 55;
            case "PROMO" -> 90;
            case "CLOSING" -> 50;
            default -> 55;
        };
    }

    private String actionForStage(String actionType) {
        return switch (actionType) {
            case "OPENING" -> "挥手引导关注，预告本场主推产品";
            case "PRESENT" -> "按卖点顺序讲解，配合成分表展示";
            case "QNA" -> "邀请弹幕提问，收集高频问题";
            case "PROMO" -> "举起产品并指向购物车，强调当前阶段权益";
            case "CLOSING" -> "提示查看购物车，预告返场或下一场";
            default -> "按当前节奏继续讲解";
        };
    }

    private double parsePercent(String text) {
        if (text == null) {
            return 0;
        }
        String digits = text.replaceAll("[^0-9.]", "");
        if (digits.isEmpty()) {
            return 0;
        }
        try {
            return Double.parseDouble(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private record Candidate(String actionType, String selectedQuestion, String triggerReason,
                             String actionSuggestion, double score) {
    }

    public record Decision(
            String actionType,
            String selectedQuestion,
            String priority,
            int score,
            String triggerReason,
            String suggestedAction,
            String resolutionNote
    ) {
    }
}