# Step 02: Tools

**Pattern: tool use, also known as the ReAct loop** (reason, act, observe, repeat). This is the line between
a chatbot and an agent: **the model decides what to do next**, based on what it has just observed.

## What gets built

The same assistant, now able to look up orders and estimate deliveries.

```mermaid
flowchart LR
    you([You]) --> cli["SupportCli"]
    cli --> agent(["supportAgent"])
    agent <-- "loops until<br/>it has an answer" --> model[("Model")]
    agent <-- "call / result" --> tools[["OrderTools<br/>findOrder<br/>estimateDelivery"]]
    tools --> repo[("OrderRepository<br/>sample orders")]
    agent -. "events" .-> trace["ConsoleTrace<br/>prints each step"]
    class tools,repo,trace new
    class agent changed
    class you,cli,model same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code.

## What is added

| | File | What it does |
|---|---|---|
| New | [`OrderTools`](../src/main/java/com/example/support/order/OrderTools.java) | `@Tool` methods. The descriptions are prompt text. "Not found" is returned, not thrown, so the model can react |
| New | [`Order`](../src/main/java/com/example/support/order/Order.java), [`OrderRepository`](../src/main/java/com/example/support/order/OrderRepository.java) | Five sample orders, standing in for your database |
| New | [`ConsoleTrace`](../src/main/java/com/example/support/trace/ConsoleTrace.java) | An `AgentListener` that prints each model and tool call. Keep an eye on its output from now on |
| Changed | [`SupportAgentConfig`](https://github.com/reachnivi/springai-sample/blob/step-02-tools/src/main/java/com/example/support/agent/SupportAgentConfig.java) | `.defaultTools(orderTools)`, `.listener(trace)`, and a prompt that says to call the tools right away |
| Changed | [`SupportAgentTests`](https://github.com/reachnivi/springai-sample/blob/step-02-tools/src/test/java/com/example/support/SupportAgentTests.java) | Scripts a tool call, then checks that the model received the result |

## How it works

The model never runs your code. It answers with a request to do so, and `ChatClient` carries it out:

```mermaid
sequenceDiagram
    actor You
    participant Agent as supportAgent (ChatClient)
    participant Model
    participant Tools as OrderTools
    You->>Agent: Where is my order 1003?
    Agent->>Model: question + tool descriptions
    Model-->>Agent: call findOrder("1003")
    Agent->>Tools: findOrder("1003")
    Tools-->>Agent: Desk lamp, IN_TRANSIT
    Agent->>Model: question + tool result
    Note over Agent,Model: repeats while the model asks for tools
    Model-->>Agent: text, no tool call: done
    Agent-->>You: Your desk lamp is on its way.
```

The agent's type is still `Agent<String, String>`, so `SupportCli` did not change at all.

## Why

Step 01 could not say where an order was. Putting every order in the prompt would be slow, costly and a privacy
problem. With tools, the model asks for exactly what it needs, when it needs it.

## Run it

```bash
./mvnw -q spring-boot:run
```

Try (sample orders are 1001 to 1004, and 2001):

- `Where is my order 1003?` Look for two model calls with a tool call in between.
- `Which of my orders 1001 and 1002 was more expensive?` The model chooses to call the tool twice.
- `Where is order 9999?`

## What is missing

The answer is free text. Your Java code cannot branch on it, route it, or store it in a typed column.
That is **step 03**.

**Next:** `git switch step-03-structured-output`
