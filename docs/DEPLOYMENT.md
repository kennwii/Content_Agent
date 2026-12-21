# 部署说明

## 1. 环境要求

| 项目 | 要求 |
| --- | --- |
| JDK | 17（本机已验证 Oracle JDK 17） |
| Maven | 3.9+（本机为 3.10.0） |
| 操作系统 | Windows / Linux / macOS 均可 |
| 端口 | 默认 8080，可用 `server.port` 修改 |

## 2. 依赖清单

由 Maven 管理，首次构建需联网下载：

- `org.springframework.boot:spring-boot-starter-web`：REST 接口、静态资源、内嵌 Tomcat
- `com.fasterxml.jackson.dataformat:jackson-dataformat-yaml`：加载 `rules.yaml`
- `org.springframework.boot:spring-boot-starter-test`（test）：JUnit 5、MockMvc
- 其余为 Spring Boot 传递依赖（Jackson、SLF4J/Logback、Tomcat 等）

## 3. 环境配置

核心配置位于 `src/main/resources/application.yml`：

```yaml
server:
  port: 8080

agent:
  llm:
    enabled: false
    base-url: https://api.openai.com/v1
    api-key: ${OPENAI_API_KEY:}
    model: gpt-4o-mini
    timeout-seconds: 4
```

### 不接大模型（默认）

保持 `enabled: false` 即可，完全离线运行，使用规则 + 模板话术，适合演示与测试。

### 接入大模型

1. 将 `agent.llm.enabled` 改为 `true`（或启动时传参）。
2. 设置 API Key 环境变量：

```powershell
# PowerShell
$env:OPENAI_API_KEY = "sk-xxxx"
```

```bash
# Bash
export OPENAI_API_KEY="sk-xxxx"
```

3. 如有需要，修改 `base-url` 与 `model` 为兼容 OpenAI Chat Completions 协议的服务。
4. 启动时临时开启（不改配置文件）：

```powershell
mvn spring-boot:run -Dspring-boot.run.arguments="--agent.llm.enabled=true"
```

或运行 jar 时：

```powershell
java -jar target\content-agent-1.0.0.jar --agent.llm.enabled=true
```

> 大模型调用失败、超时或返回异常时，系统会自动降级到本地模板，不会导致接口报错。

## 4. 启动方式

### 开发模式

```powershell
cd D:\Content_Agent
mvn spring-boot:run
```

访问：

- Demo 页面：<http://localhost:8080>
- 健康检查：<http://localhost:8080/api/v1/agent/health>

### 打包运行

```powershell
cd D:\Content_Agent
mvn clean package
java -jar target\content-agent-1.0.0.jar
```

指定端口：

```powershell
java -jar target\content-agent-1.0.0.jar --server.port=9090
```

## 5. 启动后验证

```powershell
# 健康检查
curl.exe http://localhost:8080/api/v1/agent/health

# 运行自动化测试
mvn test
```

浏览器打开 <http://localhost:8080>，页面会自动载入「原题示例」并展示决策输出；也可切换「价格异议」「促单期刷屏冲突」两个预设。

## 6. 常见问题

| 现象 | 处理 |
| --- | --- |
| 8080 端口被占用 | 启动时加 `--server.port=9090`，或修改 `application.yml` |
| 首次构建很慢 | 首次需要下载 Maven 依赖，之后会走本地仓库缓存 |
| 接口返回中文乱码 | 请求头使用 `Content-Type: application/json; charset=utf-8` |
| 大模型未生效 | 检查 `agent.llm.enabled=true` 且 `OPENAI_API_KEY` 已设置；查看日志中的 `LLM 调用失败` 提示 |
| 修改规则后未生效 | 重启应用（规则、词库、Prompt 在启动时加载） |