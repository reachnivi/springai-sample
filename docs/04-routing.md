# Step 04: Prompt chaining and routing

**Patterns: prompt chaining** (one agent's output is the next one's input) **and routing** (classify first, then
hand over to a specialist).

## What gets built

The support desk becomes a graph. Triage runs first, then exactly one of four specialists.

```mermaid
flowchart LR
    you([You]) --> cli["SupportCli"]
    cli -- "Ticket" --> triage
    subgraph desk["supportDesk: GraphAgent"]
        triage(["triage"]) -- "ORDER" --> orders(["orders"])
        triage -- "REFUND" --> refunds(["refunds"])
        triage -- "TECHNICAL" --> technical(["technical"])
        triage -- "otherwise" --> general(["general"])
    end
    orders --> reply["SupportReply<br/>handledBy, message"]
    refunds --> reply
    technical --> reply
    general --> reply
    orders --> tools[["OrderTools"]]
    refunds --> tools
    class orders,refunds,technical,general,reply new
    class triage,cli changed
    class you,tools same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code.

## What is added

| | File | What it does |
|---|---|---|
| New | [`SupportDeskConfig`](../src/main/java/com/example/support/agent/SupportDeskConfig.java) | The graph: nodes, and edges with conditions. The compiler checks that connected nodes have matching types |
| New | [`SpecialistsConfig`](../src/main/java/com/example/support/agent/SpecialistsConfig.java) | Triage and the four specialists. One job, one short prompt and a minimal tool set each |
| New | [`TriagedTicket`](../src/main/java/com/example/support/ticket/TriagedTicket.java), [`SupportReply`](../src/main/java/com/example/support/ticket/SupportReply.java) | What travels along the edges |
| New | [`refund-policy.md`](../src/main/resources/refund-policy.md) | The rules that `refunds` applies, as part of its prompt |
| New | [`RoutingTests`](../src/test/java/com/example/support/RoutingTests.java) | Covers every route without a real model |
| Changed | [`ConsoleTrace`](../src/main/java/com/example/support/trace/ConsoleTrace.java) | Also prints the nodes of the graph |
| Removed | `SupportDesk`, `SupportAgentConfig` | The graph replaces the hand-written glue, and the specialists replace the generalist |

## How it works

1. Each agent becomes a **node**. The name is what you see in the trace:

   ```java
   Node<String, String> orders = AgentNodes.subAgent("orders", ordersAgent, ISOLATED);
   ```

2. **Edges** connect the nodes. This one is followed if triage said `ORDER`, and turns the `TriagedTicket` into the
   text that the specialist reads:

   ```java
   .edge(triage, orders, ticket -> ticket.is(Category.ORDER), TriagedTicket::toPrompt)
   ```

3. Edges are tried in order, and the first match wins. The last one has no condition, so nothing gets stuck.
4. `GraphAgent.builder(graph)` turns the graph into an `Agent<Ticket, SupportReply>`.

## Why

- **Better answers.** Four short prompts beat one long prompt full of "if it is about refunds, then...".
- **Less risk.** `technical` has no order tools, so it cannot misuse them.
- **Predictable.** The model only classifies. Which agent runs is decided by a Java predicate you can test.
- **One run.** One run id, one token count and one trace for the whole desk, which hand-written glue did not give
  you. Steps 08 and 09 depend on that.

## Good to know

`GraphAgent` is itself an `Agent<Ticket, SupportReply>`, so the command line barely changed.

`ISOLATED` means that a specialist sees only what the edge passes to it. Step 08 revisits that choice.

## Run it

```bash
./mvnw -q spring-boot:run
```

Try one message per route, and follow the `node` lines in the trace:

- `Where is my order 1003?`
- `Order 1001 is not for me after all, can I return it?`
- `My headphones will not pair with my laptop`
- `Do you have gift cards?`

## What is missing

One agent judges refunds alone: policy, fraud risk and customer value in a single prompt. That is **step 05**.

**Next:** `git switch step-05-parallelization`
