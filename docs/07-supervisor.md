# Step 07: Supervisor

**Patterns: orchestrator-workers and agents as tools.** A lead agent decides at run time which specialists to
involve, what to ask each of them, and how to merge what they say.

## What gets built

A fifth route, `MIXED`, for messages that ask for several things.

```mermaid
flowchart LR
    cli["SupportCli"] --> triage
    subgraph desk["supportDesk"]
        triage(["triage"]) -- "ORDER" --> orders(["orders"])
        triage -- "REFUND" --> refunds(["refunds<br/>graph"])
        triage -- "TECHNICAL" --> technical(["technical"])
        triage -- "otherwise" --> general(["general"])
        triage -- "MIXED" --> supervisor(["supervisor"])
        supervisor <-. "as a tool" .-> orders
        supervisor <-. "as a tool" .-> technical
        supervisor <-. "as a tool" .-> general
    end
    class supervisor new
    class triage,orders,technical,general changed
    class cli,refunds same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code. Solid arrows are chosen by code, dotted ones by the model.

## What is added

| | File | What it does |
|---|---|---|
| Changed | [`SpecialistsConfig`](../src/main/java/com/example/support/agent/SpecialistsConfig.java) | New `supervisorAgent` (since step 16 in `SupervisorConfig`). The specialists get a `name` and a `description`, by which the supervisor's model picks them |
| Changed | [`Triage`](../src/main/java/com/example/support/ticket/Triage.java) | New category `MIXED`, and its meaning for the model |
| Changed | [`SupportDeskConfig`](../src/main/java/com/example/support/agent/SupportDeskConfig.java) | One more node, and an edge for `MIXED` |
| New | [`SupervisorTests`](../src/test/java/com/example/support/SupervisorTests.java) | Scripts a supervisor that calls two specialists |

## How it works

1. `AgentTools.asToolCallback(ordersAgent)` makes an agent look like any other tool. The **same** bean is a graph
   node for the desk and a tool for the supervisor.
2. From there it is the loop of step 02, with agents in place of `OrderTools`:

```mermaid
sequenceDiagram
    participant Desk as supportDesk
    participant S as supervisor
    participant O as orders
    participant T as technical
    Desk->>S: Where is order 1003, and how do I pair my keyboard?
    S->>O: Where is order 1003?
    Note over O: runs its own loop with OrderTools
    O-->>S: With the carrier, expected within 2 days
    S->>T: How do I pair the keyboard?
    T-->>S: Hold the Bluetooth key
    S-->>Desk: one merged answer
```

3. Agents used as tools are isolated: they see only what the supervisor sends. Its prompt has to say so.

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

## Run it

```bash
./mvnw -q spring-boot:run
```

Try `Where is my desk lamp, order 1003, and how do I pair the keyboard I got last week?` and look for paths such
as `supervisor/orders/` in the trace: an agent, inside a tool call, inside an agent.

## What is missing

Ask "And when will it arrive?" next, and the desk has no idea what "it" is. That is **step 08**.

**Next:** `git switch step-08-memory`
