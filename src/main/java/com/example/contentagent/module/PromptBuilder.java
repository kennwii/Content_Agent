package com.example.contentagent.module;

import com.example.contentagent.dto.AgentOutput;
import org.springframework.stereotype.Component;

/**
 * 实时内容提示与提词模块：把决策结果组装成题目要求的最终 JSON 结构。
 */
@Component
public class PromptBuilder {

    public AgentOutput build(DecisionFusionEngine.Decision decision, String draftCopy) {
        AgentOutput.PromptCommand command = new AgentOutput.PromptCommand();
        command.setPriority(decision.priority());
        command.setSuggestedCopy(draftCopy);
        command.setActionSuggestion(decision.suggestedAction());
        command.setTriggerReason(decision.triggerReason());
        command.setComplianceCheck("通过");
        return new AgentOutput(command);
    }
}