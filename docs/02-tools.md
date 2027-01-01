# Step 02: Tools

**Pattern: tool use, also known as the ReAct loop** (reason, act, observe, repeat). This is the line between
a chatbot and an agent: **the model decides what to do next**, based on what it has just observed.

## What gets built

The same assistant, now able to look up orders and estimate deliveries.

```
            ┌────────── tool result ──────────┐
            ▼                                 │
question ─▶ model ── "call findOrder(1003)" ─▶ OrderTools
            │
            └── text: done ─▶ answer
```

## Why

Step 01 could not say where an order was. Putting every order in the prompt would be slow, costly and a privacy
problem. With tools, the model asks for exactly what it needs, when it needs it.

## Where to look

| File | What to notice |
|---|---|
| [`OrderTools`](../src/main/java/com/example/support/order/OrderTools.java) | `@Tool` methods. The descriptions are prompt text. "Not found" is returned, not thrown, so the model can react |
| [`SupportAgentConfig`](../src/main/java/com/example/support/agent/SupportAgentConfig.java) | `.defaultTools(orderTools)` is all it takes; `ChatClient` runs the loop |
| [`ConsoleTrace`](../src/main/java/com/example/support/trace/ConsoleTrace.java) | An `AgentListener` that prints each model and tool call. Keep an eye on its output from now on |
| [`SupportAgentTests`](../src/test/java/com/example/support/SupportAgentTests.java) | Scripting a tool call, then checking the model received the result |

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
