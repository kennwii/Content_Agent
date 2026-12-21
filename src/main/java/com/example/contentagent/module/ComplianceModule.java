package com.example.contentagent.module;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 4.2.3 合规约束模块：
 * 启动时加载 >=100 个违禁词；输出前扫描命中词，按替换表改写并复扫，仍不通过则降级为安全话术。
 */
@Component
public class ComplianceModule {

    public static final String SAFE_FALLBACK = "这款产品建议结合自身肤质和需求理性选择，具体信息以商品页面为准。";
    private static final String MINIMAL_SAFE = "这款产品建议结合自身需求理性选择。";

    private final Set<String> wordSet = new LinkedHashSet<>();
    private List<String> sortedWords = new ArrayList<>();

    private static final Map<String, String> REPLACEMENTS = new LinkedHashMap<>();

    static {
        // 绝对化用语
        REPLACEMENTS.put("最好", "较好");
        REPLACEMENTS.put("最佳", "理想");
        REPLACEMENTS.put("最优", "更优");
        REPLACEMENTS.put("最强", "较强");
        REPLACEMENTS.put("最便宜", "较实惠");
        REPLACEMENTS.put("最低价", "优惠价");
        REPLACEMENTS.put("最先进", "先进");
        REPLACEMENTS.put("最专业", "专业");
        REPLACEMENTS.put("最权威", "权威");
        REPLACEMENTS.put("最正宗", "地道");
        REPLACEMENTS.put("最有效", "效果较好");
        REPLACEMENTS.put("最安全", "安心");
        REPLACEMENTS.put("最顶级", "高品质");
        REPLACEMENTS.put("最高级", "高规格");
        REPLACEMENTS.put("顶级", "高品质");
        REPLACEMENTS.put("顶尖", "优秀");
        REPLACEMENTS.put("极品", "优质");
        REPLACEMENTS.put("极致", "出色");
        REPLACEMENTS.put("绝对", "更");
        REPLACEMENTS.put("第一品牌", "知名品牌");
        REPLACEMENTS.put("第一名", "名列前茅");
        REPLACEMENTS.put("销量第一", "销量靠前");
        REPLACEMENTS.put("行业第一", "行业前列");
        REPLACEMENTS.put("排名第一", "排名靠前");
        REPLACEMENTS.put("全网第一", "广受关注");
        REPLACEMENTS.put("第一", "领先");
        REPLACEMENTS.put("唯一", "少有");
        REPLACEMENTS.put("独一无二", "别具特色");
        REPLACEMENTS.put("首个", "较早");
        REPLACEMENTS.put("首选品牌", "热门选择");
        REPLACEMENTS.put("首选", "优先选择");
        REPLACEMENTS.put("国家级", "高标准");
        REPLACEMENTS.put("世界级", "高水平");
        REPLACEMENTS.put("全球领先", "行业前沿");
        REPLACEMENTS.put("国际领先", "行业前沿");
        REPLACEMENTS.put("领先水平", "较好水平");
        REPLACEMENTS.put("无与伦比", "表现出色");
        REPLACEMENTS.put("史无前例", "少见");
        REPLACEMENTS.put("前所未有", "少见");
        REPLACEMENTS.put("万能", "多场景适用");
        REPLACEMENTS.put("全网最低价", "优惠价");
        REPLACEMENTS.put("全网最低", "优惠");
        REPLACEMENTS.put("100%有效", "效果较好");
        REPLACEMENTS.put("100%", "高比例");
        REPLACEMENTS.put("百分之百", "高比例");
        REPLACEMENTS.put("冠军品牌", "热门品牌");
        REPLACEMENTS.put("王牌", "主力");
        REPLACEMENTS.put("至尊", "尊享");
        REPLACEMENTS.put("巅峰", "出色");
        REPLACEMENTS.put("完美", "理想");
        REPLACEMENTS.put("零缺陷", "严格品控");
        REPLACEMENTS.put("永久", "持久");
        REPLACEMENTS.put("永不", "不易");
        REPLACEMENTS.put("终身", "长期");
        REPLACEMENTS.put("彻底", "充分");
        // 医疗功效
        REPLACEMENTS.put("治疗", "护理");
        REPLACEMENTS.put("治愈", "改善");
        REPLACEMENTS.put("疗效", "护理效果");
        REPLACEMENTS.put("药效", "作用");
        REPLACEMENTS.put("药用", "护理");
        REPLACEMENTS.put("医用", "护理级");
        REPLACEMENTS.put("消炎", "舒缓");
        REPLACEMENTS.put("杀菌", "清洁");
        REPLACEMENTS.put("抗菌", "洁净");
        REPLACEMENTS.put("抗炎", "舒缓");
        REPLACEMENTS.put("止痛", "缓解不适");
        REPLACEMENTS.put("镇痛", "缓解不适");
        REPLACEMENTS.put("止痒", "舒缓");
        REPLACEMENTS.put("抗癌", "健康管理");
        REPLACEMENTS.put("防癌", "健康管理");
        REPLACEMENTS.put("降血压", "健康管理");
        REPLACEMENTS.put("降血糖", "健康管理");
        REPLACEMENTS.put("降血脂", "健康管理");
        REPLACEMENTS.put("排毒", "清爽");
        REPLACEMENTS.put("解毒", "清爽");
        REPLACEMENTS.put("祛痘", "调理");
        REPLACEMENTS.put("去痘", "调理");
        REPLACEMENTS.put("祛斑", "提亮");
        REPLACEMENTS.put("美白", "提亮");
        REPLACEMENTS.put("生发", "养护");
        REPLACEMENTS.put("防脱发", "养护");
        REPLACEMENTS.put("防脱", "养护");
        REPLACEMENTS.put("修复受损细胞", "呵护肌肤");
        REPLACEMENTS.put("增强免疫力", "提升状态");
        REPLACEMENTS.put("提高免疫力", "提升状态");
        REPLACEMENTS.put("改善睡眠", "放松身心");
        REPLACEMENTS.put("治失眠", "放松");
        REPLACEMENTS.put("壮阳", "活力");
        REPLACEMENTS.put("补肾", "养护");
        REPLACEMENTS.put("丰胸", "曲线");
        REPLACEMENTS.put("减肥", "轻盈");
        REPLACEMENTS.put("瘦身", "轻盈");
        REPLACEMENTS.put("溶脂", "清爽");
        REPLACEMENTS.put("抽脂", "清爽");
        REPLACEMENTS.put("处方", "配方");
        REPLACEMENTS.put("祖传秘方", "经典配方");
        REPLACEMENTS.put("中医秘方", "草本配方");
        REPLACEMENTS.put("偏方", "小方法");
        REPLACEMENTS.put("神药", "好物");
        REPLACEMENTS.put("特效药", "护理品");
        REPLACEMENTS.put("无副作用", "温和");
        REPLACEMENTS.put("零副作用", "温和");
        REPLACEMENTS.put("安全无毒", "温和");
        REPLACEMENTS.put("纯天然", "自然来源");
        REPLACEMENTS.put("纯植物", "植物来源");
        REPLACEMENTS.put("无添加", "精简配方");
        REPLACEMENTS.put("零添加", "精简配方");
        // 虚假承诺
        REPLACEMENTS.put("无效退款", "售后保障");
        REPLACEMENTS.put("立刻见效", "逐步改善");
        REPLACEMENTS.put("立竿见影", "逐步改善");
        REPLACEMENTS.put("马上见效", "逐步改善");
        REPLACEMENTS.put("立即生效", "开始护理");
        REPLACEMENTS.put("一用就好", "持续使用");
        REPLACEMENTS.put("一次见效", "坚持使用");
        REPLACEMENTS.put("永不反弹", "不易反复");
        REPLACEMENTS.put("永不复发", "不易反复");
        REPLACEMENTS.put("保证有效", "用心保障");
        REPLACEMENTS.put("保证成功", "用心保障");
        REPLACEMENTS.put("保证", "力求");
        REPLACEMENTS.put("包治百病", "多场景适用");
        REPLACEMENTS.put("包好", "用心服务");
        REPLACEMENTS.put("稳赚不赔", "更稳妥");
        REPLACEMENTS.put("稳赚", "更从容");
        REPLACEMENTS.put("零风险", "更稳妥");
        REPLACEMENTS.put("无风险", "更稳妥");
        REPLACEMENTS.put("根治", "改善");
        REPLACEMENTS.put("根除", "改善");
        // 诱导与违规营销
        REPLACEMENTS.put("最后一天", "活动期间");
        REPLACEMENTS.put("仅此一次", "本次");
        REPLACEMENTS.put("错过不再", "欢迎关注");
        REPLACEMENTS.put("最后的机会", "本次活动");
        REPLACEMENTS.put("倒计时", "活动进行中");
        REPLACEMENTS.put("抢完即止", "数量有限");
        REPLACEMENTS.put("再不买就没了", "喜欢可以看看");
        REPLACEMENTS.put("亏本甩卖", "优惠活动");
        REPLACEMENTS.put("跳楼价", "优惠价");
        REPLACEMENTS.put("白菜价", "实惠价");
        REPLACEMENTS.put("免费领取", "参与活动");
        REPLACEMENTS.put("点击领取", "查看活动");
        REPLACEMENTS.put("加微信", "联系客服");
        REPLACEMENTS.put("私信我", "留言咨询");
        REPLACEMENTS.put("加V", "联系客服");
        REPLACEMENTS.put("刷单", "真实体验");
        REPLACEMENTS.put("好评返现", "用心服务");
        REPLACEMENTS.put("虚假宣传", "如实介绍");
        REPLACEMENTS.put("央视推荐", "品质之选");
        REPLACEMENTS.put("国家免检", "严格质检");
        REPLACEMENTS.put("内部特供", "优选");
        REPLACEMENTS.put("领导专用", "优选");
        REPLACEMENTS.put("军队专用", "优选");
        REPLACEMENTS.put("特供", "优选");
        REPLACEMENTS.put("专供", "优选");
    }

    @PostConstruct
    public void load() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("compliance/banned-words.txt").getInputStream(),
                StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String word = line.trim();
                if (word.isEmpty() || word.startsWith("#")) {
                    continue;
                }
                wordSet.add(word);
            }
        } catch (Exception e) {
            throw new IllegalStateException("无法加载 compliance/banned-words.txt", e);
        }
        sortedWords = new ArrayList<>(wordSet);
        sortedWords.sort(Comparator.comparingInt(String::length).reversed());
    }

    public int bannedWordCount() {
        return wordSet.size();
    }

    public List<String> getBannedWords() {
        return new ArrayList<>(wordSet);
    }

    public Result check(String text, String safeFallback) {
        String original = text == null ? "" : text;
        List<String> hits = scan(original);
        if (hits.isEmpty()) {
            return new Result(false, "通过", List.of(), original);
        }
        String replaced = applyReplacements(original);
        List<String> remaining = scan(replaced);
        if (remaining.isEmpty()) {
            return new Result(true, "已替换", hits, replaced);
        }
        // 替换后仍有残留，整体降级为安全话术
        String fallback = safeFallback;
        if (fallback == null || fallback.isBlank() || !scan(fallback).isEmpty()) {
            fallback = MINIMAL_SAFE;
        }
        return new Result(true, "已替换", hits, fallback);
    }

    public List<String> scan(String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        List<String> hits = new ArrayList<>();
        for (String word : sortedWords) {
            if (text.contains(word)) {
                hits.add(word);
            }
        }
        return hits;
    }

    private String applyReplacements(String original) {
        String result = original;
        for (String word : sortedWords) {
            if (!result.contains(word)) {
                continue;
            }
            String replacement = REPLACEMENTS.get(word);
            if (replacement != null) {
                result = result.replace(word, replacement);
            }
        }
        return result;
    }

    public record Result(boolean changed, String label, List<String> hits, String finalText) {
    }
}