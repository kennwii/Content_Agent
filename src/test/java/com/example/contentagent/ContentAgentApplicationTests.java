package com.example.contentagent;

import com.example.contentagent.dto.AgentInput;
import com.example.contentagent.dto.AgentOutput;
import com.example.contentagent.module.ComplianceModule;
import com.example.contentagent.orchestrator.AgentOrchestrator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ContentAgentApplicationTests {

    private static final String SAMPLE_JSON = """
            {
              "直播状态": {
                "当前阶段": "产品讲解期",
                "已直播时长": 900,
                "计划总时长": 3600,
                "当前产品": "精华液_sku_12345"
              },
              "弹幕数据": {
                "最近30秒消息": [
                  "油皮能用吗？",
                  "有没有小样？",
                  "价格太贵了",
                  "油皮能用吗？",
                  "和xx大牌比怎么样？",
                  "油皮能用吗？"
                ],
                "情绪分析": {
                  "高频词": {"油皮": 3, "价格": 2, "小样": 1},
                  "负面反馈": ["价格太贵了"]
                }
              },
              "商品数据": {
                "sku_id": "12345",
                "产品名称": "控油修护精华液",
                "规格": "30ml",
                "价格": 350,
                "成分": ["水杨酸", "烟酰胺", "透明质酸"],
                "功效": ["控油", "修护", "保湿"]
              },
              "后台数据": {
                "在线人数": 1250,
                "购物车点击率": "上升5%",
                "转化率": "2.3%"
              }
            }
            """;

    @Autowired
    private AgentOrchestrator orchestrator;

    @Autowired
    private ComplianceModule complianceModule;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoadsAndBannedWordsAtLeast100() {
        assertTrue(complianceModule.bannedWordCount() >= 100,
                "违禁词库至少需要 100 个词，当前为 " + complianceModule.bannedWordCount());
    }

    @Test
    void sampleInputShouldReturnHighPrioritySkinQuestion() throws Exception {
        AgentInput input = objectMapper.readValue(SAMPLE_JSON, AgentInput.class);
        AgentOutput output = orchestrator.decide(input);
        assertNotNull(output);
        AgentOutput.PromptCommand command = output.getPromptCommand();

        assertEquals("高", command.getPriority());
        assertEquals("弹幕高频问题:油皮适用性", command.getTriggerReason());
        assertEquals("拿起产品展示成分表", command.getActionSuggestion());
        assertEquals("通过", command.getComplianceCheck());
        assertTrue(command.getSuggestedCopy().contains("油皮"));
        assertTrue(command.getSuggestedCopy().contains("水杨酸"));
    }

    @Test
    void complianceShouldReplaceBannedWords() {
        ComplianceModule.Result result = complianceModule.check(
                "这款产品全网最低，绝对有效，能根治痘痘", ComplianceModule.SAFE_FALLBACK);

        assertTrue(result.changed());
        assertEquals("已替换", result.label());
        assertFalse(result.hits().isEmpty());
        assertFalse(result.finalText().contains("全网最低"));
        assertFalse(result.finalText().contains("根治"));
        assertFalse(result.finalText().contains("绝对"));
        assertTrue(complianceModule.scan(result.finalText()).isEmpty(),
                "替换后仍残留违禁词: " + complianceModule.scan(result.finalText()));
    }

    @Test
    void promoStageWithSpamQuestionShouldAnswerQuestionFirst() throws Exception {
        AgentInput input = objectMapper.readValue(SAMPLE_JSON, AgentInput.class);
        input.getLiveState().setCurrentStage("促单转化期");
        input.getLiveState().setElapsedSeconds(2900);
        input.getLiveState().setPlannedSeconds(3600);
        input.getDanmakuData().setRecentMessages(new ArrayList<>(List.of(
                "油皮能用吗？", "油皮能用吗？", "油皮能用吗？")));
        input.getDanmakuData().getEmotionAnalysis().setNegativeFeedback(new ArrayList<>());

        AgentOutput output = orchestrator.decide(input);
        assertTrue(output.getPromptCommand().getTriggerReason().startsWith("弹幕高频问题"));
        assertEquals("高", output.getPromptCommand().getPriority());
    }

    @Test
    void promoStageWithoutSpamShouldFollowStageTask() throws Exception {
        AgentInput input = objectMapper.readValue(SAMPLE_JSON, AgentInput.class);
        input.getLiveState().setCurrentStage("促单转化期");
        input.getLiveState().setElapsedSeconds(2900);
        input.getLiveState().setPlannedSeconds(3600);
        input.getDanmakuData().setRecentMessages(new ArrayList<>(List.of("油皮能用吗？")));
        input.getDanmakuData().getEmotionAnalysis().setNegativeFeedback(new ArrayList<>());

        AgentOutput output = orchestrator.decide(input);
        assertEquals("阶段任务:促单转化期", output.getPromptCommand().getTriggerReason());
        assertTrue(output.getPromptCommand().getSuggestedCopy().contains("购物车"));
        assertEquals("高", output.getPromptCommand().getPriority());
    }

    @Test
    void priceObjectionShouldBePrioritized() throws Exception {
        AgentInput input = objectMapper.readValue(SAMPLE_JSON, AgentInput.class);
        input.getDanmakuData().setRecentMessages(new ArrayList<>(List.of(
                "太贵了", "价格太高了", "能不能便宜点")));
        input.getDanmakuData().getEmotionAnalysis().setNegativeFeedback(new ArrayList<>());

        AgentOutput output = orchestrator.decide(input);
        AgentOutput.PromptCommand command = output.getPromptCommand();
        assertEquals("负面反馈:价格异议", command.getTriggerReason());
        assertTrue(command.getActionSuggestion().contains("价格"));
        assertTrue(command.getSuggestedCopy().contains("价格"));
        assertEquals("通过", command.getComplianceCheck());
        assertEquals("高", command.getPriority());
    }

    @Test
    void endpointShouldReturnExpectedJson() throws Exception {
        mockMvc.perform(post("/api/v1/agent/decide")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(SAMPLE_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.提词指令.优先级").value("高"))
                .andExpect(jsonPath("$.提词指令.触发原因").value("弹幕高频问题:油皮适用性"))
                .andExpect(jsonPath("$.提词指令.合规检查").value("通过"))
                .andExpect(jsonPath("$.提词指令.建议话术").isNotEmpty())
                .andExpect(jsonPath("$.提词指令.动作建议").isNotEmpty());
    }
}