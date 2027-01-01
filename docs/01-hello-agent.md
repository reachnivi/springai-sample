# Step 01: Hello, agent

**Pattern: single LLM call.** One prompt in, one answer out. Everything later is made of these.

## What gets built

A terminal assistant for Acme Store. It answers general questions and admits what it does not know.

```mermaid
flowchart LR
    you([You]) -- "String" --> cli["SupportCli<br/>terminal loop"]
    subgraph app["Spring Boot application"]
        cli -- "result(message)" --> agent(["supportAgent<br/>Agent&lt;String, String&gt;"])
        agent --> client["ChatClient<br/>adds the system prompt"]
    end
    client <-- "1 call" --> model[("Model<br/>Claude or Ollama")]
    class cli,agent,client new
    class you,model same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

In every guide, **green** is new in that step, **yellow with a dashed border** is changed, and grey was there before.
Rounded boxes are agents, which call the model. Square boxes are plain code.

## What is added

| | File | What it does |
|---|---|---|
| New | [`SupportAgentConfig`](https://github.com/reachnivi/springai-sample/blob/step-01-hello-agent/src/main/java/com/example/support/agent/SupportAgentConfig.java) | Defines the agent. `ChatClientAgent.of(chatClient)` is all there is to it |
| New | [`SupportCli`](../src/main/java/com/example/support/cli/SupportCli.java) | Reads a line, runs the agent, prints the answer and the token count |
| New | [`application.yml`](../src/main/resources/application.yml) | Model settings for Claude. [`application-ollama.yml`](../src/main/resources/application-ollama.yml) replaces them for local models |
| New | [`HelloAgentTests`](https://github.com/reachnivi/springai-sample/blob/step-01-hello-agent/src/test/java/com/example/support/HelloAgentTests.java) | `ScriptedChatModel` tests an agent without a model |

## How it works

1. Spring AI creates a `ChatModel` for the provider you chose. The agent only knows that interface.
2. A `ChatClient` adds the system prompt ("You are the customer support assistant of...") to every call.
3. `ChatClientAgent` wraps it as an `Agent<String, String>`:

   ```java
   return ChatClientAgent.of(chatClient);
   ```

4. `SupportCli` calls `agent.result(message)`, which returns the output plus messages, token usage and a run id.

## Why

You could call `ChatClient` directly. Wrapping it in an `Agent<I, O>` costs one line and gives you a **typed,
composable unit**: every later step combines agents through this same interface, whether there is one model
behind it, a whole graph, or a remote process.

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
