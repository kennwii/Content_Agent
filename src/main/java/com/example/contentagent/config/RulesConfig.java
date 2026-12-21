package com.example.contentagent.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 加载 rules/rules.yaml：打分权重、阈值、冲突规则与直播阶段配置。
 */
@Component
public class RulesConfig {

    private Scoring scoring = new Scoring();
    private Conflict conflict = new Conflict();
    private List<StageRule> stages = new ArrayList<>();

    @PostConstruct
    public void load() {
        ObjectMapper mapper = new ObjectMapper(new YAMLFactory());
        try (InputStream in = new ClassPathResource("rules/rules.yaml").getInputStream()) {
            RulesConfig loaded = mapper.readValue(in, RulesConfig.class);
            if (loaded.getScoring() != null) {
                this.scoring = loaded.getScoring();
            }
            if (loaded.getConflict() != null) {
                this.conflict = loaded.getConflict();
            }
            if (loaded.getStages() != null && !loaded.getStages().isEmpty()) {
                this.stages = loaded.getStages();
            }
        } catch (Exception e) {
            throw new IllegalStateException("无法加载 rules/rules.yaml", e);
        }
    }

    public StageRule findStageByName(String name) {
        if (name == null) {
            return null;
        }
        String trimmed = name.trim();
        for (StageRule stage : stages) {
            if (stage.getName().equals(trimmed)) {
                return stage;
            }
        }
        return null;
    }

    public StageRule stageByRatio(double ratio) {
        double safe = Math.max(0.0, Math.min(1.0, ratio));
        for (StageRule stage : stages) {
            if (safe >= stage.getStartRatio() && safe < stage.getEndRatio()) {
                return stage;
            }
        }
        return stages.isEmpty() ? null : stages.get(stages.size() - 1);
    }

    public StageRule nextStage(StageRule current) {
        if (current == null || stages.isEmpty()) {
            return null;
        }
        int idx = stages.indexOf(current);
        if (idx < 0 || idx + 1 >= stages.size()) {
            return null;
        }
        return stages.get(idx + 1);
    }

    public double weight(String key, double defaultValue) {
        Map<String, Double> weights = scoring.getWeights();
        if (weights == null) {
            return defaultValue;
        }
        return weights.getOrDefault(key, defaultValue);
    }

    public Scoring getScoring() {
        return scoring;
    }

    public void setScoring(Scoring scoring) {
        this.scoring = scoring;
    }

    public Conflict getConflict() {
        return conflict;
    }

    public void setConflict(Conflict conflict) {
        this.conflict = conflict;
    }

    public List<StageRule> getStages() {
        return stages;
    }

    public void setStages(List<StageRule> stages) {
        this.stages = stages;
    }

    public static class Scoring {
        private Map<String, Double> weights = new HashMap<>();
        private Thresholds thresholds = new Thresholds();
        @JsonProperty("spam-threshold")
        private int spamThreshold = 3;

        public Map<String, Double> getWeights() {
            return weights;
        }

        public void setWeights(Map<String, Double> weights) {
            this.weights = weights;
        }

        public Thresholds getThresholds() {
            return thresholds;
        }

        public void setThresholds(Thresholds thresholds) {
            this.thresholds = thresholds;
        }

        public int getSpamThreshold() {
            return spamThreshold;
        }

        public void setSpamThreshold(int spamThreshold) {
            this.spamThreshold = spamThreshold;
        }
    }

    public static class Thresholds {
        private double high = 70;
        private double medium = 40;

        public double getHigh() {
            return high;
        }

        public void setHigh(double high) {
            this.high = high;
        }

        public double getMedium() {
            return medium;
        }

        public void setMedium(double medium) {
            this.medium = medium;
        }
    }

    public static class Conflict {
        @JsonProperty("spam-question-boost")
        private double spamQuestionBoost = 10;
        @JsonProperty("closing-window-ratio")
        private double closingWindowRatio = 0.10;
        @JsonProperty("closing-window-boost")
        private double closingWindowBoost = 5;

        public double getSpamQuestionBoost() {
            return spamQuestionBoost;
        }

        public void setSpamQuestionBoost(double spamQuestionBoost) {
            this.spamQuestionBoost = spamQuestionBoost;
        }

        public double getClosingWindowRatio() {
            return closingWindowRatio;
        }

        public void setClosingWindowRatio(double closingWindowRatio) {
            this.closingWindowRatio = closingWindowRatio;
        }

        public double getClosingWindowBoost() {
            return closingWindowBoost;
        }

        public void setClosingWindowBoost(double closingWindowBoost) {
            this.closingWindowBoost = closingWindowBoost;
        }
    }

    public static class StageRule {
        private String name;
        @JsonProperty("start-ratio")
        private double startRatio;
        @JsonProperty("end-ratio")
        private double endRatio;
        @JsonProperty("action-type")
        private String actionType;
        private String advice;
        @JsonProperty("next-prep")
        private String nextPrep;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public double getStartRatio() {
            return startRatio;
        }

        public void setStartRatio(double startRatio) {
            this.startRatio = startRatio;
        }

        public double getEndRatio() {
            return endRatio;
        }

        public void setEndRatio(double endRatio) {
            this.endRatio = endRatio;
        }

        public String getActionType() {
            return actionType;
        }

        public void setActionType(String actionType) {
            this.actionType = actionType;
        }

        public String getAdvice() {
            return advice;
        }

        public void setAdvice(String advice) {
            this.advice = advice;
        }

        public String getNextPrep() {
            return nextPrep;
        }

        public void setNextPrep(String nextPrep) {
            this.nextPrep = nextPrep;
        }
    }
}