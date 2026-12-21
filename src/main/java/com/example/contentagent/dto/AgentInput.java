package com.example.contentagent.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent 输入：严格对应题目给出的 JSON 结构，同时容忍字段缺失。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class AgentInput {

    @JsonProperty("直播状态")
    private LiveState liveState = new LiveState();

    @JsonProperty("弹幕数据")
    private DanmakuData danmakuData = new DanmakuData();

    @JsonProperty("商品数据")
    private ProductData productData = new ProductData();

    @JsonProperty("后台数据")
    private BackendData backendData = new BackendData();

    public LiveState getLiveState() {
        return liveState;
    }

    public void setLiveState(LiveState liveState) {
        this.liveState = liveState == null ? new LiveState() : liveState;
    }

    public DanmakuData getDanmakuData() {
        return danmakuData;
    }

    public void setDanmakuData(DanmakuData danmakuData) {
        this.danmakuData = danmakuData == null ? new DanmakuData() : danmakuData;
    }

    public ProductData getProductData() {
        return productData;
    }

    public void setProductData(ProductData productData) {
        this.productData = productData == null ? new ProductData() : productData;
    }

    public BackendData getBackendData() {
        return backendData;
    }

    public void setBackendData(BackendData backendData) {
        this.backendData = backendData == null ? new BackendData() : backendData;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class LiveState {
        @JsonProperty("当前阶段")
        private String currentStage = "";
        @JsonProperty("已直播时长")
        private int elapsedSeconds = 0;
        @JsonProperty("计划总时长")
        private int plannedSeconds = 0;
        @JsonProperty("当前产品")
        private String currentProduct = "";

        public String getCurrentStage() {
            return currentStage;
        }

        public void setCurrentStage(String currentStage) {
            this.currentStage = currentStage == null ? "" : currentStage;
        }

        public int getElapsedSeconds() {
            return elapsedSeconds;
        }

        public void setElapsedSeconds(int elapsedSeconds) {
            this.elapsedSeconds = elapsedSeconds;
        }

        public int getPlannedSeconds() {
            return plannedSeconds;
        }

        public void setPlannedSeconds(int plannedSeconds) {
            this.plannedSeconds = plannedSeconds;
        }

        public String getCurrentProduct() {
            return currentProduct;
        }

        public void setCurrentProduct(String currentProduct) {
            this.currentProduct = currentProduct == null ? "" : currentProduct;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class DanmakuData {
        @JsonProperty("最近30秒消息")
        private List<String> recentMessages = new ArrayList<>();
        @JsonProperty("情绪分析")
        private EmotionAnalysis emotionAnalysis = new EmotionAnalysis();

        public List<String> getRecentMessages() {
            return recentMessages;
        }

        public void setRecentMessages(List<String> recentMessages) {
            this.recentMessages = recentMessages == null ? new ArrayList<>() : recentMessages;
        }

        public EmotionAnalysis getEmotionAnalysis() {
            return emotionAnalysis;
        }

        public void setEmotionAnalysis(EmotionAnalysis emotionAnalysis) {
            this.emotionAnalysis = emotionAnalysis == null ? new EmotionAnalysis() : emotionAnalysis;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class EmotionAnalysis {
        @JsonProperty("高频词")
        private Map<String, Integer> highFrequencyWords = new HashMap<>();
        @JsonProperty("负面反馈")
        private List<String> negativeFeedback = new ArrayList<>();

        public Map<String, Integer> getHighFrequencyWords() {
            return highFrequencyWords;
        }

        public void setHighFrequencyWords(Map<String, Integer> highFrequencyWords) {
            this.highFrequencyWords = highFrequencyWords == null ? new HashMap<>() : highFrequencyWords;
        }

        public List<String> getNegativeFeedback() {
            return negativeFeedback;
        }

        public void setNegativeFeedback(List<String> negativeFeedback) {
            this.negativeFeedback = negativeFeedback == null ? new ArrayList<>() : negativeFeedback;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ProductData {
        @JsonProperty("sku_id")
        private String skuId = "";
        @JsonProperty("产品名称")
        private String productName = "";
        @JsonProperty("规格")
        private String spec = "";
        @JsonProperty("价格")
        private Double price = 0.0;
        @JsonProperty("成分")
        private List<String> ingredients = new ArrayList<>();
        @JsonProperty("功效")
        private List<String> effects = new ArrayList<>();

        public String getSkuId() {
            return skuId;
        }

        public void setSkuId(String skuId) {
            this.skuId = skuId == null ? "" : skuId;
        }

        public String getProductName() {
            return productName;
        }

        public void setProductName(String productName) {
            this.productName = productName == null ? "" : productName;
        }

        public String getSpec() {
            return spec;
        }

        public void setSpec(String spec) {
            this.spec = spec == null ? "" : spec;
        }

        public Double getPrice() {
            return price;
        }

        public void setPrice(Double price) {
            this.price = price;
        }

        public List<String> getIngredients() {
            return ingredients;
        }

        public void setIngredients(List<String> ingredients) {
            this.ingredients = ingredients == null ? new ArrayList<>() : ingredients;
        }

        public List<String> getEffects() {
            return effects;
        }

        public void setEffects(List<String> effects) {
            this.effects = effects == null ? new ArrayList<>() : effects;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BackendData {
        @JsonProperty("在线人数")
        private Integer onlineUsers = 0;
        @JsonProperty("购物车点击率")
        private String cartClickRate = "";
        @JsonProperty("转化率")
        private String conversionRate = "";

        public Integer getOnlineUsers() {
            return onlineUsers;
        }

        public void setOnlineUsers(Integer onlineUsers) {
            this.onlineUsers = onlineUsers;
        }

        public String getCartClickRate() {
            return cartClickRate;
        }

        public void setCartClickRate(String cartClickRate) {
            this.cartClickRate = cartClickRate == null ? "" : cartClickRate;
        }

        public String getConversionRate() {
            return conversionRate;
        }

        public void setConversionRate(String conversionRate) {
            this.conversionRate = conversionRate == null ? "" : conversionRate;
        }
    }
}