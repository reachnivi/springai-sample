# Learn Spring AI Agent, one agentic pattern at a time

A customer-support desk for a fictional shop, built with
[Spring AI Agent](https://spring.io/blog/2026/12/03/spring-ai-agent-announcement). It starts as
about 20 lines of agent code and grows, one branch at a time, into a multi-agent system with memory,
human approval, crash recovery and a remote agent.

> **You are on step 11.** Read [docs/11-a2a.md](docs/11-a2a.md) for this step.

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

See exactly what one step adds with a diff between branches:

```bash
git diff origin/step-01-hello-agent origin/step-02-tools
```

## Run it

You need JDK 21 or later and an [Anthropic API key](https://platform.claude.com/). Maven comes with the
wrapper.

```bash
export ANTHROPIC_API_KEY=your-key
```

```bash
./mvnw -q spring-boot:run
```

Or ask one question and exit:

```bash
./mvnw -q spring-boot:run -Dspring-boot.run.arguments="'Do you ship abroad?'"
```

**No API key?** The tests run every agent against a scripted model, for free and offline:

```bash
./mvnw test
```

**Model.** The default is `claude-opus-5-6` (Anthropic requires 30-day data retention for it). Later steps
make several model calls per message, so you may prefer a cheaper model while practising:

```bash
export ANTHROPIC_MODEL=claude-haiku-5-5
```

**Another provider.** Agents only depend on Spring AI's `ChatModel`. Replace
`spring-ai-starter-model-anthropic` in `pom.xml` with another Spring AI starter, and the
`spring.ai.anthropic` block in `application.yml` with that provider's settings.

## Versions

Spring Boot 4.2.1, Spring AI 2.1.1, Spring AI Agent 0.8.1. Spring AI Agent is **incubating**: it is due to merge
into Spring AI 3.0, and its APIs may change before then. The README on its `main` branch already describes
modules that 0.8.1 does not have, so go by the versions in this project's `pom.xml`.
