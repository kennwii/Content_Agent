package com.example.contentagent.orchestrator;

import com.example.contentagent.dto.AgentInput;
import com.example.contentagent.dto.AgentOutput;
import com.example.contentagent.module.ComplianceModule;
import com.example.contentagent.module.DecisionFusionEngine;
import com.example.contentagent.module.InteractionModule;
import com.example.contentagent.module.PromptBuilder;
import com.example.contentagent.module.SellingPointModule;
import com.example.contentagent.module.StructureEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Agent 决策中枢编排：输入 -> 互动理解 -> 结构判断 -> 决策融合 -> 话术生成 -> 合规校验 -> 输出。
 */
@Service
public class AgentOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestrator.class);

    private final InteractionModule interactionModule;
    private final StructureEngine structureEngine;
    private final DecisionFusionEngine decisionFusionEngine;
    private final SellingPointModule sellingPointModule;
    private final PromptBuilder promptBuilder;
    private final ComplianceModule complianceModule;

    public AgentOrchestrator(InteractionModule interactionModule,
                             StructureEngine structureEngine,
                             DecisionFusionEngine decisionFusionEngine,
                             SellingPointModule sellingPointModule,
                             PromptBuilder promptBuilder,
                             ComplianceModule complianceModule) {
        this.interactionModule = interactionModule;
        this.structureEngine = structureEngine;
        this.decisionFusionEngine = decisionFusionEngine;
        this.sellingPointModule = sellingPointModule;
        this.promptBuilder = promptBuilder;
        this.complianceModule = complianceModule;
    }

    public AgentOutput decide(AgentInput input) {
        AgentInput safeInput = input == null ? new AgentInput() : input;

        InteractionModule.Result interaction = interactionModule.analyze(safeInput);
        StructureEngine.Result structure = structureEngine.analyze(safeInput.getLiveState());
        DecisionFusionEngine.Decision decision = decisionFusionEngine.decide(safeInput, interaction, structure);

        String draftCopy = sellingPointModule.generateCopy(safeInput.getProductData(), decision);
        AgentOutput output = promptBuilder.build(decision, draftCopy);

        ComplianceModule.Result compliance = complianceModule.check(
                output.getPromptCommand().getSuggestedCopy(), ComplianceModule.SAFE_FALLBACK);
        output.getPromptCommand().setSuggestedCopy(compliance.finalText());
        output.getPromptCommand().setComplianceCheck(compliance.label());

        log.info("decision action={} score={} priority={} reason={} compliance={} note={}",
                decision.actionType(), decision.score(), decision.priority(),
                decision.triggerReason(), compliance.label(), decision.resolutionNote());
        return output;
    }
}