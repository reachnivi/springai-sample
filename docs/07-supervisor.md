# Step 07: Supervisor

**Patterns: orchestrator-workers and agents as tools.** A lead agent decides at run time which specialists to
involve, what to ask each of them, and how to merge what they say.

## What gets built

A fifth route, `MIXED`, for messages that ask for several things.

```
triage ── MIXED ─▶ supervisor ◀──▶ orders      (an Agent, seen by the model as a tool)
                       ▲    ◀──▶ technical
                       │    ◀──▶ general
                       └─ loops until it can answer everything
```

## Why

Routing and supervision answer the same question, "who does the work?", in different ways:

| | Routing (step 04) | Supervisor (this step) |
|---|---|---|
| Who decides | A Java predicate | The model |
| Number of specialists | Exactly one | As many as needed, several times if useful |
| Cost and latency | Low, predictable | Higher, varies per message |
| Testing | Exact | By example |
| Good for | Known, separate cases | Requests you cannot list in advance |

Use both, as here: predictable paths for common cases, a supervisor for the rest. Note what it **cannot** do: no
refund agent is among its tools. Decisions about money stay on the path you control.

## Where to look

| File | What to notice |
|---|---|
| [`SpecialistsConfig`](../src/main/java/com/example/support/agent/SpecialistsConfig.java) | `AgentTools.asToolCallback(ordersAgent)`. The **same** agent is a graph node for the desk and a tool for the supervisor |
| `specialist(...)` in the same file | `name` and `description` now matter: the model picks a specialist by them |
| The supervisor's prompt | "Specialists see only what you send them". Agents used as tools are isolated, so this has to be said |

## Run it

```bash
./mvnw -q spring-boot:run
```

Try `Where is my desk lamp, order 1003, and how do I pair the keyboard I got last week?` and look for paths such
as `supervisor/orders/` in the trace: an agent, inside a tool call, inside an agent.

## What is missing

Ask "And when will it arrive?" next, and the desk has no idea what "it" is. That is **step 08**.

**Next:** `git switch step-08-memory`
