# Run it on your machine with Ollama

[Ollama](https://ollama.com) serves open models on your own computer. No API key, no cost, and no customer data leaves
your machine. Every step of this project works with it.

```mermaid
flowchart LR
    agents(["Your agents"]) --> chat["ChatModel<br/>Spring AI interface"]
    chat -- "default" --> claude["AnthropicChatModel"] --> api[("Claude API<br/>needs a key")]
    chat -- "profile: ollama" --> local["OllamaChatModel"] --> server[("Ollama<br/>localhost:11434")]
```

## Set it up

1. Install Ollama from [ollama.com/download](https://ollama.com/download) and start it: open the app, or run
   `ollama serve`.

2. Download a model, once. It takes about 5 GB of disk, and about 8 GB of memory while it runs:

   ```bash
   ollama pull qwen3:8b
   ```

3. Switch the profile on, and run any step as its guide says:

   ```bash
   export SPRING_PROFILES_ACTIVE=ollama
   ```

   ```bash
   ./mvnw -q spring-boot:run
   ```

   In PowerShell, the first command is `$env:SPRING_PROFILES_ACTIVE = "ollama"`.

## How it is built

Both providers are on the classpath, and one property picks the one to use. The agents ask for a `ChatModel` and never
find out which one they got:

| File | What it does |
|---|---|
| [`pom.xml`](../pom.xml) | `spring-ai-starter-model-ollama` next to `spring-ai-starter-model-anthropic` |
| [`application.yml`](../src/main/resources/application.yml) | `spring.ai.model.chat: anthropic` |
| [`application-ollama.yml`](../src/main/resources/application-ollama.yml) | `spring.ai.model.chat: ollama`, the model, and its settings |

Three settings matter for agents:

- **`num-ctx`**, the context window. Ollama's default can be as small as 4096 tokens. What does not fit is dropped
  without an error, and an agent that silently loses its instructions is hard to debug.
- **`think: false`**. Reasoning models think before every answer. In a test, that made calls several times slower.
- **`retry.max-attempts: 0`**. Retries help with a busy cloud service. Here they would only hide for minutes that Ollama
  is not running.

## Use another model

```bash
ollama pull qwen3:14b
```

```bash
export OLLAMA_MODEL=qwen3:14b
```

It must support **tools** (look for that label in the [Ollama library](https://ollama.com/library)), because
everything from step 02 on depends on them. If Ollama runs on another machine, set `OLLAMA_BASE_URL`.

## What to expect from a small model

The structure of the system does not depend on the model: routing, parallel analysts, approval, checkpoints and
guardrails are code. The **judgement** does. This is what happened in test runs with `qwen3:8b`:

| What happened | What we did, and what it teaches |
|---|---|
| Without tools (step 01), it invented a delivery status for an order | Step 02 adds tools. A model without data makes some up |
| It said "let me look up your order", and stopped | Prompts now say "right away, without announcing it" |
| It approved a refund 95 days after delivery, against the 30-day policy | The analysts now write their reasons before their verdict (step 05). That helps, but it still gets this wrong at times. Above 100, a wrong decision stops at the manager (step 09) |
| Two refund analysts gave an opinion without looking up the history they were told to check | Still happens. A larger model follows such instructions more closely |
| Asked for another customer's order, it made one up without looking | Still possible. No data leaked, but guardrails cannot stop a model from inventing things |

Going smaller is not worth it: `llama3.2` (3B) ran, but sent a refund request to the wrong specialist and returned
broken JSON.

If a reply does not fit the Java type it should fill, the run fails with a message such as `Unexpected
end-of-input`. Ask again, or use `/retry` from step 09 on.

**Speed.** On four CPU cores without a GPU, a model call mostly took 5 to 20 seconds, a simple question about
30 seconds, and a refund close to two minutes. A GPU or a recent Mac is much faster. Ollama may also work through the "parallel"
analysts of step 05 one after the other. If you have the memory, start it with `OLLAMA_NUM_PARALLEL=3`.

## If something goes wrong

| Message | Fix |
|---|---|
| `Connection refused` | Ollama is not running. Start the app, or `ollama serve` |
| `model 'qwen3:8b' not found` | `ollama pull qwen3:8b` |
| `does not support tools` | Choose a model with the **tools** label |
| Asks for an API key, or a `401` from Anthropic | The profile is not active in this terminal. Set `SPRING_PROFILES_ACTIVE` again |
