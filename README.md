# Learn Spring AI Agent, one agentic pattern at a time

A customer-support desk for a fictional shop, built with
[Spring AI Agent](https://spring.io/blog/2026/12/03/spring-ai-agent-announcement). It starts as
about 20 lines of agent code and grows, one branch at a time, into a multi-agent system with memory,
human approval, crash recovery, tools and agents in other processes, traces in Langfuse, and an evaluation that
tells you how good it is.

> **You are on step 10.** Read [docs/10-guardrails-observability.md](docs/10-guardrails-observability.md) for this step.

## The path

Each branch contains everything from the previous one plus **one** new idea, introduced because the
previous step ran into a concrete limit.

| Branch | What gets built | Agentic pattern | Spring AI Agent API |
|---|---|---|---|
| [`step-01-hello-agent`](https://github.com/reachnivi/springai-sample/tree/step-01-hello-agent) | An assistant that answers questions | Single LLM call | `Agent<I, O>`, `ChatClientAgent` |
| [`step-02-tools`](https://github.com/reachnivi/springai-sample/tree/step-02-tools) | It looks up real orders | Tool use (ReAct loop) | `@Tool`, `AgentListener` |
| [`step-03-structured-output`](https://github.com/reachnivi/springai-sample/tree/step-03-structured-output) | A triage agent returning a Java record | Structured output | `inputType`, `outputType` |
| [`step-04-routing`](https://github.com/reachnivi/springai-sample/tree/step-04-routing) | Specialists, picked by triage | Prompt chaining, routing | `GraphAgent`, `AgentNodes.subAgent` |
| [`step-05-parallelization`](https://github.com/reachnivi/springai-sample/tree/step-05-parallelization) | Refund analysts working side by side | Parallelization, fan-in | `AgentNodes.parallel`, `SelectionPolicy` |
| [`step-06-evaluator-optimizer`](https://github.com/reachnivi/springai-sample/tree/step-06-evaluator-optimizer) | A critic that sends drafts back | Evaluator-optimizer (reflection) | `ModelGraphAgent`, graph cycles |
| [`step-07-supervisor`](https://github.com/reachnivi/springai-sample/tree/step-07-supervisor) | A lead agent delegating mixed requests | Orchestrator-workers, agents as tools | `AgentTools.asToolCallback` |
| [`step-08-memory`](https://github.com/reachnivi/springai-sample/tree/step-08-memory) | Conversations that carry on | Memory, context compaction | `SessionFeature`, context propagation |
| [`step-09-human-in-the-loop`](https://github.com/reachnivi/springai-sample/tree/step-09-human-in-the-loop) | A manager approves large refunds | Human-in-the-loop, durable execution | `AgentNodes.interrupt`, `CheckpointFeature` |
| [`step-10-guardrails-observability`](https://github.com/reachnivi/springai-sample/tree/step-10-guardrails-observability) | Redaction, access control, metrics | Guardrails, observability | `Feature`, `ToolCallInterceptor`, `ModelCallInterceptor` |
| [`step-11-a2a`](https://github.com/reachnivi/springai-sample/tree/step-11-a2a) | A logistics agent in another process | Agent-to-agent (A2A) | `AdvertisedAgent`, `A2ARemoteAgent` |
| [`step-12-tracing`](https://github.com/reachnivi/springai-sample/tree/step-12-tracing) | Every run as a trace in Langfuse | Agent tracing | `Feature`, `AgentLifecycleHook`, OpenTelemetry |
| [`step-13-evaluation`](https://github.com/reachnivi/springai-sample/tree/step-13-evaluation) | Nine cases that measure the desk | Evaluation, model as judge | A second application with the same beans |
| [`step-14-mcp`](https://github.com/reachnivi/springai-sample/tree/step-14-mcp) | A product catalog in another process | Shared tools (MCP) | `@McpTool`, `SyncMcpToolCallbackProvider` |
| [`step-15-skills`](https://github.com/reachnivi/springai-sample/tree/step-15-skills) | Procedures in Markdown, loaded on demand | Agent skills, progressive disclosure | `SkillsTool` (community) |
| [`step-16-planning`](https://github.com/reachnivi/springai-sample/tree/step-16-planning) | A supervisor that plans, and hires helpers | Planning, dynamic subagents | `AttributeAwareToolCallback`, agents built at run time |
| [`step-17-long-term-memory`](https://github.com/reachnivi/springai-sample/tree/step-17-long-term-memory) | Notes about each customer, across conversations | Long-term memory | An agent that runs after the conversation |

See exactly what one step adds with a diff between branches:

```bash
git diff origin/step-01-hello-agent origin/step-02-tools
```

## How it grows

```mermaid
flowchart TB
    subgraph one["First agents"]
        direction LR
        s1["01 Hello agent<br/>a model behind Agent&lt;I, O&gt;"] --> s2["02 Tools<br/>+ order lookup"] --> s3["03 Structured output<br/>+ triage agent"]
    end
    subgraph team["A team of agents"]
        direction LR
        s4["04 Routing<br/>+ graph, 4 specialists"] --> s5["05 Parallelization<br/>+ 3 refund analysts"] --> s6["06 Evaluator<br/>+ critic loop"] --> s7["07 Supervisor<br/>+ lead agent"]
    end
    subgraph prod["Ready for real use"]
        direction LR
        s8["08 Memory<br/>+ sessions"] --> s9["09 Human approval<br/>+ checkpoints"] --> s10["10 Guardrails<br/>+ metrics"]
    end
    subgraph net["Beyond one process"]
        s11["11 A2A<br/>+ remote logistics agent"]
    end
    subgraph see["See and measure"]
        direction LR
        s12["12 Tracing<br/>+ Langfuse"] --> s13["13 Evaluation<br/>+ cases and a judge"]
    end
    subgraph more["Know more, do more"]
        direction LR
        s14["14 MCP<br/>+ product catalog"] --> s15["15 Skills<br/>+ procedures"] --> s16["16 Planning<br/>+ hired helpers"] --> s17["17 Long-term memory<br/>+ customer notes"]
    end
    one --> team --> prod --> net --> see --> more
```

And this is where it ends up. The numbers say which step adds each part:

```mermaid
flowchart TB
    you([Customer and manager]) --> cli["SupportCli 01"]
    cli --> redact["Card numbers removed 10"]
    redact --> triage
    cli -- "conversation over" --> keeper(["note keeper 17"])
    keeper --> notes["Customer notes 17"]
    subgraph desk["supportDesk 04, with memory 08, checkpoints 09, guardrails and metrics 10, tracing 12"]
        triage(["triage 03"])
        triage --> orders(["orders 04"])
        triage --> technical(["technical 04"])
        triage --> general(["general 04"])
        triage --> supervisor(["supervisor 07"])
        supervisor -.-> orders
        supervisor -.-> technical
        supervisor -.-> general
        supervisor -.-> helper(["hired helper 16"])
        triage --> open
        subgraph refunds["refunds 05"]
            open["open-case 05"] --> analysts(["policy, risk, loyalty<br/>in parallel 05"])
            analysts --> decide(["decide 05"])
            decide -- "above 100" --> approve{{"manager approves 09"}}
            decide --> settle["settle 09"]
            approve --> settle
            settle --> writer(["writer and critic 06"])
        end
    end
    orders --> tools[["OrderTools 02"]]
    orders --> logistics(["logistics agent 11<br/>another process"])
    technical --> skills["Skills 15"]
    general --> skills
    technical --> catalog[["Catalog 14<br/>MCP, another process"]]
    general --> catalog
    notes -.-> desk
    desk -- "traces" --> langfuse[("Langfuse 12")]
    evaluation["Evaluation 13"] -- "plays cases" --> desk
    evaluation -- "scores" --> langfuse
```

Rounded boxes are agents, which call the model. Square boxes are plain code. The dotted arrows of the supervisor are
chosen by the model, the solid ones by code. **Every guide in `docs/` has a diagram like this, with what is new and what changed in that step
highlighted**, a list of the files involved, and an explanation of how the new part works.

## Run it

You need JDK 21 or later. Maven comes with the wrapper. Then choose where the model runs; you can switch at any
time, and the Java code is the same.

### Option 1: on your machine, with Ollama

Free and private, and no API key. Install [Ollama](https://ollama.com/download), start it, and download a model once
(about 5 GB):

```bash
ollama pull qwen3:8b
```

```bash
./mvnw -q spring-boot:run -Dspring-boot.run.profiles=ollama
```

[docs/ollama.md](docs/ollama.md) covers other models, speed, and what to expect from a small one.

### Option 2: Claude

Better answers, for a few cents per session. You need an [Anthropic API key](https://platform.claude.com/).

```bash
export ANTHROPIC_API_KEY=your-key
```

```bash
./mvnw -q spring-boot:run
```

The default is `claude-opus-5-6` (Anthropic requires 30-day data retention for it). Later steps make several model
calls per message, so you may prefer a cheaper model while practising:

```bash
export ANTHROPIC_MODEL=claude-haiku-5-5
```

### Watch it in Langfuse

From step 12 on, you can see every run in [Langfuse](https://langfuse.com), on your machine: each agent, each prompt, each
tool call. It needs Docker. [docs/12-tracing.md](https://github.com/reachnivi/springai-sample/blob/step-12-tracing/docs/12-tracing.md)
shows how.

### Either way

The commands in the guides are written for Claude. To use Ollama for all of them, set this once per terminal:

```bash
export SPRING_PROFILES_ACTIVE=ollama
```

Ask one question and exit:

```bash
./mvnw -q spring-boot:run -Dspring-boot.run.arguments="'Do you ship abroad?'"
```

Run the tests. They use a scripted model, so they need neither Ollama nor a key:

```bash
./mvnw test
```

**Another provider.** Agents only depend on Spring AI's `ChatModel`. Add that provider's Spring AI starter to
`pom.xml`, its settings to `application.yml`, and its name as `spring.ai.model.chat`.

## Versions

Spring Boot 4.2.1, Spring AI 2.1.1, Spring AI Agent 0.8.1. Spring AI Agent is **incubating**: it is due to merge
into Spring AI 3.0, and its APIs may change before then. The README on its `main` branch already describes
modules that 0.8.1 does not have, so go by the versions in this project's `pom.xml`.
