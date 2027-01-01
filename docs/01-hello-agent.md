# Step 01: Hello, agent

**Pattern: single LLM call.** One prompt in, one answer out. Everything later is made of these.

## What gets built

A terminal assistant for Acme Store. It answers general questions and admits what it does not know.

```
you ──String──▶ supportAgent ──String──▶ you
                    │
                    ▼
                  model
```

## Why

You could call `ChatClient` directly. Wrapping it in an `Agent<I, O>` costs one line and gives you a **typed,
composable unit**: every later step combines agents through this same interface, whether there is one model
behind it, a whole graph, or a remote process.

## Where to look

| File | What to notice |
|---|---|
| [`SupportAgentConfig`](../src/main/java/com/example/support/agent/SupportAgentConfig.java) | `ChatClientAgent.of(chatClient)` is the whole agent |
| [`SupportCli`](../src/main/java/com/example/support/cli/SupportCli.java) | `agent.result(input)` returns the output plus messages, token usage and a run id |
| [`HelloAgentTests`](../src/test/java/com/example/support/HelloAgentTests.java) | `ScriptedChatModel` tests an agent without an API key |

## Run it

```bash
./mvnw -q spring-boot:run
```

Try:

- `Do you sell standing desks?`
- `Where is my order 1003?`
- `My name is Ada`, then `What is my name?`

## What is missing

It cannot answer the order question: it has no access to your data. That is **step 02**. It also forgets your
name immediately, because each run starts from nothing. That is **step 08**.

**Next:** `git switch step-02-tools`
