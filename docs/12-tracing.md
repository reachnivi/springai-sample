# Step 12: Tracing with Langfuse

**Pattern: agent tracing (observability, part two).** Record every run as a tree of agents, model calls and tool
calls, and keep it, so that you can find out later why an answer was wrong.

## What gets built

Every run becomes a trace in [Langfuse](https://langfuse.com), an open source tool for watching and evaluating
applications built on language models. It runs on your machine.

```mermaid
flowchart TB
    cli["SupportCli"] --> desk
    subgraph desk["supportDesk + Guardrails + AgentMetrics + AgentTracing"]
        agents(["any agent, however<br/>deeply nested"])
        agents --> calls["model calls and<br/>tool calls"]
    end
    agents -- "start, end" --> tracing["AgentTracing<br/>one span per agent<br/>and tool call"]
    calls --> tracing
    model["Spring AI<br/>one span per model call"] --> content["ModelCallContent<br/>+ messages"]
    calls -.-> model
    tracing --> otel["OpenTelemetry<br/>exporter"]
    content --> otel
    otel -- "langfuse profile" --> langfuse[("Langfuse<br/>localhost:3000")]
    class tracing,content,otel,langfuse new
    style desk fill:none,stroke:#bf8700,stroke-width:2px,stroke-dasharray:5 3
    class cli,agents,calls,model same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code.

This is what you get for `Where is my order 1003? And my keyboard from order 1001 does not pair.`:

![A trace in Langfuse: the support desk called triage and the supervisor, which called the orders and technical agents as tools](images/langfuse-trace.png)

## What is added

| | File | What it does |
|---|---|---|
| New | [`AgentTracing`](../src/main/java/com/example/support/tracing/AgentTracing.java) | A `Feature` that starts and ends a span for every agent and tool call |
| New | [`ModelCallContent`](../src/main/java/com/example/support/tracing/ModelCallContent.java) | Adds the messages and the conversation to the spans Spring AI makes for model calls |
| New | [`application-langfuse.yml`](../src/main/resources/application-langfuse.yml) | The `langfuse` profile: where to send the traces |
| New | [`langfuse/compose.yaml`](../langfuse/compose.yaml) | Langfuse and its databases, with a project and keys ready to use |
| New | [`TracingTests`](../src/test/java/com/example/support/TracingTests.java) | Spans are nested like the calls, and waiting for a manager is not an error |
| Changed | [`SupportDeskConfig`](../src/main/java/com/example/support/agent/SupportDeskConfig.java) | `.enable(tracing)` |
| Changed | `application.yml`, `logistics.yml`, `pom.xml` | `spring-boot-starter-opentelemetry`, with nothing exported unless you ask for it |
| Removed | `MetricsConfig` | The starter brings a `MeterRegistry`, so `/stats` needs none of ours |

## How it works

1. **Hooks and interceptors become spans.** `onAgentStart` starts a span and stores it in the context of the agent.
   `onAgentCompletion` ends it. Tool calls are wrapped by an interceptor, like the guardrails of step 10.
2. **The context knows the parent.** The refund analysts of step 05 run on threads of their own, where "the current
   span" does not exist. Attributes of an `ExecutionContext` are inherited by every agent nested in it, on whatever
   thread, so each agent finds the span of its caller there.
3. **Spring AI already traces model calls**, with the model, the settings and the tokens. What was said is missing,
   because Spring AI leaves that decision to you. `ModelCallContent` adds it.
4. **Standard names.** The attributes follow the OpenTelemetry conventions for generative AI:

   | Attribute | Langfuse shows it as |
   |---|---|
   | `gen_ai.operation.name` = `invoke_agent`, `execute_tool`, `chat` | The type: agent, tool, generation |
   | `gen_ai.input.messages`, `gen_ai.output.messages` | Input and output |
   | `gen_ai.usage.input_tokens`, `gen_ai.usage.output_tokens` | Tokens |
   | `gen_ai.conversation.id` | The session: all messages of one conversation |
   | `user.id` | The user: all conversations of one customer |

   No Java code mentions Langfuse. To use another OpenTelemetry backend, change the profile.

## Why

The console trace of step 02 is gone when you close the terminal, and `/stats` of step 10 only has totals. Neither
helps when a customer complains about yesterday's answer. With a trace you open that conversation and read what each
agent was told, which tool it called, and what it made of the result. Most "the model is stupid" problems turn out to be
"we never gave it that information".

**Traces contain customer data.** That is why `support.tracing.include-content` is off by default, and only the
`langfuse` profile turns it on. Card numbers never get there: step 10 removes them before the run starts. Before you
use this for real, decide who may see the traces and how long you keep them.

## Good to know

- **A refund that waits for a manager is two traces:** one until the question, one from the answer on, maybe days
  later. They share the session.
- **Traces are sent in the background**, every few seconds and when the application ends. If Langfuse is not
  running, the desk works as usual, and logs a warning.
- **The logistics agent** of step 11 is another application and is not traced here. The call to it is.

## Run it

You need [Docker](https://docs.docker.com/get-docker/) or [Podman](https://podman.io). Langfuse took 1.5 to 2.5 GB of
memory in our test, and 4 GB of disk. Together with `qwen3:8b`, you need a machine with 16 GB, and not much else running
on it. Start it:

```bash
docker compose -f langfuse/compose.yaml up -d
```

With Podman, type `podman compose` instead of `docker compose`, here and below. Two things to know:

- `podman compose` needs a helper, either `podman-compose` or `docker-compose`. If it finds none, install the first one:
  `pip install podman-compose`.
- On a Mac or on Windows, Podman runs in a virtual machine, which may have too little memory for Langfuse. Give it 4 GB:
  `podman machine stop`, then `podman machine set --memory 4096`, then `podman machine start`.

After about half a minute, sign in at <http://localhost:3000> as `dev@example.com` with the password
`langfuse-local`. Then start the desk with the extra profile. With Ollama:

```bash
SPRING_PROFILES_ACTIVE=ollama,langfuse ./mvnw -q spring-boot:run
```

With Claude:

```bash
SPRING_PROFILES_ACTIVE=langfuse ./mvnw -q spring-boot:run
```

Try these, and look at **Tracing** and **Sessions** in Langfuse:

- `Where is my order 1003? And my keyboard from order 1001 does not pair.` Follow how the supervisor split the
  question. What exactly did it tell each specialist?
- `I want to return order 1001`. The **Timeline** shows the three analysts side by side.
- `Show me order 2001`. The result of the tool call is the refusal of the guardrail.

Stop it with the first command below. The second one also deletes the traces:

```bash
docker compose -f langfuse/compose.yaml down
```

```bash
docker compose -f langfuse/compose.yaml down --volumes
```

**Langfuse Cloud, or a server of your own:** set `LANGFUSE_URL`, and `LANGFUSE_AUTH` to your two keys in this form:

```bash
export LANGFUSE_AUTH=$(echo -n "pk-lf-...:sk-lf-..." | base64 | tr -d '\n')
```

Your customers' messages then leave your machine.

## What is missing

You can see why one answer was wrong. But is the desk right 95% of the time, or 60%? And did your last change to a
prompt make it better? That is **step 13**.

**Next:** `git switch step-13-evaluation`
