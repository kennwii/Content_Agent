# ContentAgent 智能直播辅助 Agent

基于 **Java 17 + Spring Boot 3.2.5** 的 ContentAgent 面试题完整实现：接收直播状态、弹幕数据、商品数据与后台数据，输出符合题目结构的「提词指令」。

## 功能特性

- **互动理解模块**：弹幕清洗、意图分类（提问 / 负面 / 购买意向）、相似问题聚合、刷屏高优标记、负面反馈提取。
- **卖点拆解模块**：成分 → 功效 → 利益点知识映射，问题-卖点匹配；支持大模型生成话术，失败自动降级为模板。
- **合规约束模块**：内置 152 个广告法违禁词（要求 ≥100），输出前扫描、替换、复扫，仍不通过则整体降级为安全话术。
- **内容结构引擎**：基于 `elapsed / planned` 推算当前阶段与下一阶段，输出阶段建议与准备事项。
- **决策融合与优先级排序**：多源加权打分（0–100），阈值映射高/中/低，规则处理刷屏提问 vs 促单任务、价格负面反馈等冲突。
- **Web 演示 Demo**：内置单页 `index.html`，提供 3 个预设场景，点击即可查看决策输出与原始 JSON。

## 快速开始

环境要求：JDK 17、Maven 3.9+。

```powershell
cd D:\Content_Agent
mvn spring-boot:run
```

启动后打开浏览器访问：<http://localhost:8080>

也可以打包后运行：

```powershell
mvn clean package
java -jar target\content-agent-1.0.0.jar
```

## 接口调用示例

```powershell
curl.exe -X POST "http://localhost:8080/api/v1/agent/decide" `
  -H "Content-Type: application/json; charset=utf-8" `
  --data-binary "@sample-input.json"
```

返回示例：

```json
{
  "提词指令": {
    "优先级": "高",
    "建议话术": "很多宝宝在问「油皮能用吗」，这款控油修护精华液添加了水杨酸，主打疏通毛孔、帮助减少油脂，很适合有控油需求的家人。",
    "动作建议": "拿起产品展示成分表",
    "触发原因": "弹幕高频问题:油皮适用性",
    "合规检查": "通过"
  }
}
```

## 运行测试

```powershell
mvn test
```

共 7 个测试，覆盖：违禁词库 ≥100、原题示例、违禁词替换、促单期刷屏冲突、促单期常规任务、价格异议优先、HTTP 接口 JSON 结构。

## 项目结构

```text
D:\Content_Agent
├─ pom.xml
├─ README.md
├─ docs/
│  ├─ ARCHITECTURE.md          # 架构设计说明
│  ├─ API.md                   # 接口文档
│  ├─ DEPLOYMENT.md            # 部署说明
│  └─ DEMO_SCRIPT.md           # 2 分钟演示视频脚本
└─ src/
   ├─ main/
   │  ├─ java/com/example/contentagent/
   │  │  ├─ ContentAgentApplication.java
   │  │  ├─ api/AgentController.java
   │  │  ├─ config/RulesConfig.java
   │  │  ├─ dto/AgentInput.java / AgentOutput.java
   │  │  ├─ llm/LlmClient.java
   │  │  ├─ module/
   │  │  │  ├─ InteractionModule.java
   │  │  │  ├─ SellingPointModule.java
   │  │  │  ├─ ComplianceModule.java
   │  │  │  ├─ StructureEngine.java
   │  │  │  ├─ DecisionFusionEngine.java
   │  │  │  └─ PromptBuilder.java
   │  │  └─ orchestrator/AgentOrchestrator.java
   │  └─ resources/
   │     ├─ application.yml
   │     ├─ rules/rules.yaml
   │     ├─ prompts/selling-point-system.txt / selling-point-user.txt
   │     ├─ compliance/banned-words.txt
   │     └─ static/index.html
   └─ test/java/com/example/contentagent/ContentAgentApplicationTests.java
```

## 大模型配置

默认 `agent.llm.enabled: false`，使用确定性规则与模板，离线即可演示和测试。

需要接入大模型时，在 `src/main/resources/application.yml` 中设置：

```yaml
agent:
  llm:
    enabled: true
    base-url: https://api.openai.com/v1   # 或任意兼容 OpenAI Chat Completions 的地址
    api-key: ${OPENAI_API_KEY:}
    model: gpt-4o-mini
    timeout-seconds: 4
```

并设置环境变量：

```powershell
$env:OPENAI_API_KEY = "sk-xxxx"
mvn spring-boot:run
```

大模型只用于卖点话术生成；调用超时、报错、返回为空或过长时，会自动降级为本地模板话术。生成结果仍会经过合规校验。

## 交付物对应关系

| 题目要求 | 项目对应内容 |
| --- | --- |
| 5.1 核心代码：Agent 核心决策模块 | `AgentOrchestrator`、`DecisionFusionEngine` |
| 5.1 核心代码：各功能模块接口定义与实现 | `module/` 下各模块 |
| 5.2 文档：架构设计文档 | `docs/ARCHITECTURE.md` |
| 5.2 文档：API 文档 | `docs/API.md` |
| 5.2 文档：部署说明 | `docs/DEPLOYMENT.md` |
| 5.3 演示 Demo：Web 界面 + 模拟场景输入 | `src/main/resources/static/index.html`（3 个预设场景） |
| 5.3 演示 Demo：2 分钟以内演示视频 | 按 `docs/DEMO_SCRIPT.md` 录制 |