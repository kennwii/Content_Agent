package com.example.contentagent.module;

import com.example.contentagent.dto.AgentInput;
import com.example.contentagent.llm.LlmClient;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 4.2.2 卖点拆解模块：
 * 产品参数 -> 成分/功效知识映射 -> 利益点；匹配用户问题后，优先用大模型生成针对性话术，失败走模板。
 */
@Component
public class SellingPointModule {

    private final LlmClient llmClient;
    private String systemPrompt = "";
    private String userPromptTemplate = "";

    private static final Map<String, Benefit> KNOWLEDGE = new LinkedHashMap<>();

    static {
        KNOWLEDGE.put("水杨酸", new Benefit("疏通毛孔、帮助减少油脂", "控油"));
        KNOWLEDGE.put("烟酰胺", new Benefit("提亮肤色、帮助修护屏障", "修护"));
        KNOWLEDGE.put("透明质酸", new Benefit("补充水分、保持水润", "保湿"));
        KNOWLEDGE.put("玻尿酸", new Benefit("补充水分、保持水润", "保湿"));
    }

    public SellingPointModule(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    @PostConstruct
    public void loadPrompts() {
        try {
            systemPrompt = new String(new ClassPathResource("prompts/selling-point-system.txt")
                    .getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            userPromptTemplate = new String(new ClassPathResource("prompts/selling-point-user.txt")
                    .getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            throw new IllegalStateException("无法加载 prompts 模板", e);
        }
    }

    public String generateCopy(AgentInput.ProductData product, DecisionFusionEngine.Decision decision) {
        AgentInput.ProductData p = product == null ? new AgentInput.ProductData() : product;
        String actionType = decision == null ? "GENERIC" : decision.actionType();
        String question = decision == null ? null : decision.selectedQuestion();

        String draft;
        switch (actionType) {
            case "ANSWER_QUESTION" -> draft = answerQuestionCopy(p, question);
            case "HANDLE_OBJECTION" -> draft = objectionCopy(p, question);
            case "PROMO" -> draft = "已经了解过的家人可以看看购物车，这款" + displayName(p)
                    + "主打" + joinEffects(p) + "，下单前记得核对直播间展示的规格和权益。";
            case "OPENING" -> draft = "欢迎新进来的家人，先点个关注，接下来给大家详细讲这款"
                    + displayName(p) + "。";
            case "QNA" -> draft = "接下来进入互动答疑，大家有肤质、成分或价格问题都可以打在公屏上。";
            case "CLOSING" -> draft = "还没下单的家人可以再看看购物车，已经拍下的家人留意发货通知，感谢大家的陪伴。";
            case "PRESENT" -> draft = "接下来给大家讲这款" + displayName(p) + "，它添加了"
                    + joinIngredients(p) + "，主打" + joinEffects(p) + "，我会结合成分表把适用人群讲清楚。";
            default -> draft = genericCopy(p);
        }
        return tryLlm(p, decision, draft).orElse(draft);
    }

    private String answerQuestionCopy(AgentInput.ProductData p, String question) {
        String q = question == null ? "" : question.trim();
        if (q.contains("大牌") || q.contains("对比") || q.contains("区别")) {
            return "不同品牌的配方思路不一样，这款" + displayName(p) + "添加了" + joinIngredients(p)
                    + "，主打" + joinEffects(p) + "，大家可以根据自己的肤质和预算来选。";
        }
        if (q.contains("小样") || q.contains("试用")) {
            return "关于小样，这款" + displayName(p) + "目前展示的规格是" + displaySpec(p)
                    + "，小样和活动信息以直播间购物车页面为准。";
        }
        if (q.contains("价格") || q.contains("贵") || q.contains("便宜") || q.contains("优惠")
                || q.contains("值")) {
            return valueCopy(p);
        }
        SellingPoint point = resolveSellingPoint(p, q);
        String qText = q.replaceAll("[？?！!。.,，\\s]+$", "").trim();
        if (qText.isEmpty()) {
            qText = "这款产品适不适合自己";
        }
        return "很多宝宝在问「" + qText + "」，这款" + displayName(p) + "添加了" + point.ingredient
                + "，主打" + point.benefit + "，很适合有" + point.need + "需求的家人。";
    }

    private String objectionCopy(AgentInput.ProductData p, String feedback) {
        String f = feedback == null ? "" : feedback;
        if (f.contains("贵") || f.contains("价格") || f.contains("便宜") || f.contains("不值")
                || f.contains("性价比") || f.contains("优惠")) {
            return "理解大家觉得价格有点高，这款" + displayName(p) + "是" + displaySpec(p)
                    + "规格，添加了" + joinIngredients(p) + "，按日常用量来算，性价比可以结合自己的使用频率来看。";
        }
        return "理解大家的顾虑，这款" + displayName(p) + "添加了" + joinIngredients(p)
                + "，主打" + joinEffects(p) + "，具体体验会因肤质不同而有差异，建议大家结合自身情况选择。";
    }

    private String valueCopy(AgentInput.ProductData p) {
        return "理解大家关心价格，这款" + displayName(p) + "是" + displaySpec(p) + "规格，添加了"
                + joinIngredients(p) + "，性价比可以结合自己的使用频率来算。";
    }

    private String genericCopy(AgentInput.ProductData p) {
        return "这款" + displayName(p) + "添加了" + joinIngredients(p) + "，主打" + joinEffects(p)
                + "，大家可以根据自己的需求理性选择。";
    }

    private SellingPoint resolveSellingPoint(AgentInput.ProductData p, String question) {
        String targetIngredient = null;
        String need = null;
        if (question.contains("油") || question.contains("痘") || question.contains("毛孔")
                || question.contains("控油")) {
            targetIngredient = "水杨酸";
            need = "控油";
        } else if (question.contains("干") || question.contains("补水") || question.contains("保湿")) {
            targetIngredient = "透明质酸";
            need = "保湿";
        } else if (question.contains("敏感") || question.contains("修护") || question.contains("屏障")
                || question.contains("泛红") || question.contains("提亮") || question.contains("暗沉")) {
            targetIngredient = "烟酰胺";
            need = "修护";
        }

        List<String> ingredients = p.getIngredients();
        if (ingredients != null && !ingredients.isEmpty()) {
            String selected = null;
            if (targetIngredient != null) {
                for (String ingredient : ingredients) {
                    if (ingredient != null && !ingredient.isBlank()
                            && (ingredient.contains(targetIngredient) || targetIngredient.contains(ingredient))) {
                        selected = ingredient;
                        break;
                    }
                }
            }
            if (selected == null) {
                for (String ingredient : ingredients) {
                    if (ingredient != null && KNOWLEDGE.containsKey(ingredient)) {
                        selected = ingredient;
                        break;
                    }
                }
            }
            if (selected == null) {
                selected = ingredients.get(0) == null ? "核心成分" : ingredients.get(0);
            }
            Benefit benefit = KNOWLEDGE.get(selected);
            String benefitText = benefit == null ? joinEffects(p) : benefit.benefit;
            String needText = need != null ? need : (benefit == null ? firstEffectOrDaily(p) : benefit.need);
            return new SellingPoint(selected, benefitText, needText);
        }

        if (targetIngredient != null && KNOWLEDGE.containsKey(targetIngredient)) {
            Benefit benefit = KNOWLEDGE.get(targetIngredient);
            return new SellingPoint(targetIngredient, benefit.benefit, need == null ? benefit.need : need);
        }
        return new SellingPoint("核心成分", joinEffects(p), need == null ? "日常护理" : need);
    }

    private Optional<String> tryLlm(AgentInput.ProductData p,
                                    DecisionFusionEngine.Decision decision,
                                    String draft) {
        if (!llmClient.isEnabled() || decision == null) {
            return Optional.empty();
        }
        SellingPoint point = resolveSellingPoint(p, decision.selectedQuestion() == null
                ? "" : decision.selectedQuestion());
        String userPrompt = userPromptTemplate
                .replace("{productName}", displayName(p))
                .replace("{spec}", displaySpec(p))
                .replace("{ingredients}", joinIngredients(p))
                .replace("{effects}", joinEffects(p))
                .replace("{question}", decision.selectedQuestion() == null
                        ? decision.triggerReason() : decision.selectedQuestion())
                .replace("{sellingPoint}", point.ingredient + " / " + point.benefit + " / " + point.need);
        Optional<String> result = llmClient.chat(systemPrompt, userPrompt);
        return result.filter(text -> !text.isBlank() && text.length() <= 180);
    }

    private String displayName(AgentInput.ProductData p) {
        return p.getProductName() == null || p.getProductName().isBlank()
                ? "这款产品" : p.getProductName().trim();
    }

    private String displaySpec(AgentInput.ProductData p) {
        return p.getSpec() == null || p.getSpec().isBlank() ? "当前" : p.getSpec().trim();
    }

    private String joinIngredients(AgentInput.ProductData p) {
        List<String> list = p.getIngredients();
        if (list == null || list.isEmpty()) {
            return "多种护理成分";
        }
        return String.join("、", list);
    }

    private String joinEffects(AgentInput.ProductData p) {
        List<String> list = p.getEffects();
        if (list == null || list.isEmpty()) {
            return "日常护理";
        }
        return String.join("、", list);
    }

    private String firstEffectOrDaily(AgentInput.ProductData p) {
        List<String> list = p.getEffects();
        if (list != null && !list.isEmpty() && list.get(0) != null && !list.get(0).isBlank()) {
            return list.get(0);
        }
        return "日常护理";
    }

    private record Benefit(String benefit, String need) {
    }

    private record SellingPoint(String ingredient, String benefit, String need) {
    }
}