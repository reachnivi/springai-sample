# Step 16: Planning and dynamic subagents

**Patterns: planning** (write down the steps, and keep track of them) **and dynamic subagents** (create an agent for a task
while the run is going on).

## What gets built

The supervisor of step 07 gets two new tools: a plan, and the power to hire.

```mermaid
flowchart TB
    message["Message with<br/>several questions"] --> supervisor(["supervisor"])
    supervisor <-- "what is left?" --> plan["updatePlan"]
    supervisor --> specialists(["orders, technical, general<br/>written by us"])
    supervisor -- "role, task, tools" --> hire["hireHelper"]
    hire -- "creates" --> helper(["helper<br/>written by the model"])
    helper --> allowed[["tools that only read:<br/>orders, customers,<br/>catalog, skills"]]
    specialists --> tools[["their own tools"]]
    class plan,hire,helper new
    class supervisor changed
    class message,specialists,allowed,tools same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code.

## What is added

| | File | What it does |
|---|---|---|
| New | [`PlanTool`](../src/main/java/com/example/support/supervisor/PlanTool.java) | Takes the list of steps, and answers with what is still to do |
| New | [`HelperTool`](../src/main/java/com/example/support/supervisor/HelperTool.java) | Builds an agent from a role, a task and a choice of tools, and runs it |
| Changed | [`SupervisorConfig`](../src/main/java/com/example/support/supervisor/SupervisorConfig.java) | The supervisor, moved out of `SpecialistsConfig`, with the two tools |
| Changed | [`SpecialistsConfig`](../src/main/java/com/example/support/agent/SpecialistsConfig.java) | `orders` now says what it cannot do, so that the supervisor knows when to hire a helper |
| Changed | [`SupervisorTests`](../src/test/java/com/example/support/SupervisorTests.java) | Guardrails cover helpers, and helpers cannot get tools that are not on the list |

## How it works

```mermaid
sequenceDiagram
    participant S as supervisor
    participant P as updatePlan
    participant H as hireHelper
    participant A as helper
    S->>P: 1. list all orders, 2. descale the machine, 3. headphones in stock
    P-->>S: still to do: all three
    S->>H: role "You summarize orders", task "All orders of C-1", tools [orderHistory]
    H->>H: is every tool on the list?
    H->>A: a new ChatClientAgent, nested in this run
    A-->>S: four orders, with dates
    S->>P: step 1 is done
    P-->>S: still to do: 2 and 3
    Note over S: specialists do the rest as before
    S->>P: everything is done
    P-->>S: write the answer now
```

1. **The plan is a tool that does nothing.** It returns the open steps, and that is the point: after each step, what
   is left is the latest thing the model reads. The plan itself lives in the conversation.
2. **A helper is three strings:** a role, a task, and names of tools. `HelperTool` makes a `ChatClientAgent` of it, and runs
   it nested in the run. So it is an agent like any other: the guardrails check its tool calls, and the trace shows what it
   was told.
3. **The model chooses, code limits the choice.** Helpers get tools that read, and never one that pays or hires more
   helpers. They share the limit of 20 tool calls with everyone else.

## Why

Specialists are for what you know will come. Each has a prompt you tuned and evaluated. Helpers are for the rest: "compare my
orders", "what would replace my headphones?". They also keep the supervisor's own context short. A helper may read four
orders and two manuals, and the supervisor gets three sentences.

Be careful with both:

- **They cost model calls**, and time. That is why the prompt asks for a plan from three questions on, and for a helper only
  if no specialist fits.
- **Nobody has reviewed the prompt of a helper.** When the same helper turns up again and again in your traces, make it
  a specialist.
- **Descriptions are the interface.** In our first run, the supervisor asked `orders` for a list of past orders, which that
  agent cannot look up. Now its description says so, and the small model still tries now and then. Next, it wanted to hire a
  helper with a tool called `orders`. The error message lists the real names, and the second try worked. Write such
  messages for the model: it reads them.
- **Small models are slow and wasteful here.** `qwen3:8b` wrote a plan and hired the right helper, but it also asked two
  specialists the same question. On four CPU cores and no GPU, one such message took several minutes. This step gains most
  from a stronger model. The evaluation of step 13 tells you whether it is worth it.

## Run it

Start the catalog and the desk as in [step 14](14-mcp.md):

```bash
./mvnw -q spring-boot:run -Dstart-class=com.example.catalog.CatalogApplication
```

```bash
./mvnw -q spring-boot:run -Dspring-boot.run.arguments="--spring.ai.mcp.client.enabled=true"
```

Try:

- `What have I ordered so far, which headphones do you have in stock, and how do I descale my espresso machine?`
- Look for `updatePlan` and `hireHelper` in the trace, or open the trace in Langfuse ([step 12](12-tracing.md)) and read the
  role that the model gave its helper.

## What is missing

Type `/new`, and the desk has forgotten everything about you. Every conversation starts from zero, even if the customer
explained their setup at length last week. That is **step 17**.

**Next:** `git switch step-17-long-term-memory`
