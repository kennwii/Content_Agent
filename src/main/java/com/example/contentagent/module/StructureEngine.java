package com.example.contentagent.module;

import com.example.contentagent.config.RulesConfig;
import com.example.contentagent.dto.AgentInput;
import org.springframework.stereotype.Component;

/**
 * 直播内容结构引擎：管理直播阶段划分与时间规划，实时提示当前阶段及下一阶段准备。
 */
@Component
public class StructureEngine {

    private final RulesConfig rulesConfig;

    public StructureEngine(RulesConfig rulesConfig) {
        this.rulesConfig = rulesConfig;
    }

    public Result analyze(AgentInput.LiveState liveState) {
        AgentInput.LiveState state = liveState == null ? new AgentInput.LiveState() : liveState;
        int planned = state.getPlannedSeconds();
        int elapsed = Math.max(0, state.getElapsedSeconds());
        double progress = planned > 0 ? Math.min(1.5, (double) elapsed / planned) : 0.0;
        double ratioForLookup = Math.min(1.0, progress);

        RulesConfig.StageRule current = rulesConfig.findStageByName(state.getCurrentStage());
        if (current == null) {
            current = rulesConfig.stageByRatio(ratioForLookup);
        }
        if (current == null) {
            return new Result("", "", 0, "PRESENT", "暂无直播阶段配置", "");
        }

        RulesConfig.StageRule next = rulesConfig.nextStage(current);
        String nextName = next == null ? "本场收尾" : next.getName();
        String nextPrep = next == null ? "复盘本场数据并整理未回答的问题" : next.getNextPrep();
        return new Result(
                current.getName(),
                nextName,
                (int) Math.round(progress * 100),
                current.getActionType(),
                current.getAdvice(),
                nextPrep
        );
    }

    public record Result(
            String currentStage,
            String nextStage,
            int progressPercent,
            String actionType,
            String stageAdvice,
            String nextStagePrep
    ) {
        public double progress() {
            return progressPercent / 100.0;
        }
    }
}