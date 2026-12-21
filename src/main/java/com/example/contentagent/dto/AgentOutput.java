package com.example.contentagent.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Agent 输出：严格保持题目要求的 "提词指令" 结构。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class AgentOutput {

    @JsonProperty("提词指令")
    private PromptCommand promptCommand = new PromptCommand();

    public AgentOutput() {
    }

    public AgentOutput(PromptCommand promptCommand) {
        this.promptCommand = promptCommand;
    }

    public PromptCommand getPromptCommand() {
        return promptCommand;
    }

    public void setPromptCommand(PromptCommand promptCommand) {
        this.promptCommand = promptCommand;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PromptCommand {
        @JsonProperty("优先级")
        private String priority = "低";
        @JsonProperty("建议话术")
        private String suggestedCopy = "";
        @JsonProperty("动作建议")
        private String actionSuggestion = "";
        @JsonProperty("触发原因")
        private String triggerReason = "";
        @JsonProperty("合规检查")
        private String complianceCheck = "通过";

        public String getPriority() {
            return priority;
        }

        public void setPriority(String priority) {
            this.priority = priority;
        }

        public String getSuggestedCopy() {
            return suggestedCopy;
        }

        public void setSuggestedCopy(String suggestedCopy) {
            this.suggestedCopy = suggestedCopy;
        }

        public String getActionSuggestion() {
            return actionSuggestion;
        }

        public void setActionSuggestion(String actionSuggestion) {
            this.actionSuggestion = actionSuggestion;
        }

        public String getTriggerReason() {
            return triggerReason;
        }

        public void setTriggerReason(String triggerReason) {
            this.triggerReason = triggerReason;
        }

        public String getComplianceCheck() {
            return complianceCheck;
        }

        public void setComplianceCheck(String complianceCheck) {
            this.complianceCheck = complianceCheck;
        }
    }
}