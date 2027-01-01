# Step 08: Memory

**Patterns: conversational memory and context engineering.** Remembering is easy. Deciding **who sees what**, and
what to forget, is the real work.

## What gets built

Follow-up questions work. The desk loads the conversation before a run and stores the new messages after it.

```mermaid
flowchart TB
    cli["SupportCli<br/>session id"] --> triage
    subgraph desk["supportDesk + SessionFeature"]
        triage(["triage<br/>forked"]) --> forked(["orders, technical,<br/>general, supervisor<br/>forked"])
        triage --> refunds(["refunds<br/>isolated"])
        forked --> remember["remember<br/>adds what was really said"]
        refunds --> remember
    end
    store[("Session store<br/>in memory")] -- "load before the run" --> triage
    remember -- "save after the run" --> store
    store <-. "over 20 turns:<br/>older ones become<br/>a summary" .-> compact(["summarizer"])
    class remember,store,compact new
    class cli,triage,forked changed
    class refunds same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code.

## What is added

| | File | What it does |
|---|---|---|
| New | [`MemoryConfig`](../src/main/java/com/example/support/memory/MemoryConfig.java) | The session store, and a `SessionFeature` with a compaction trigger and strategy |
| New | [`MemoryTests`](../src/test/java/com/example/support/MemoryTests.java) | Follow-ups, separate sessions, and compaction |
| Changed | [`SupportDeskConfig`](../src/main/java/com/example/support/agent/SupportDeskConfig.java) | `.enable(memory)` on the top-level agent only, `FORKED` instead of `ISOLATED`, and the `remember` node |
| Changed | [`SupportCli`](../src/main/java/com/example/support/cli/SupportCli.java) | Keeps a session id, and starts a new one on `/new` |
| Changed | [`application.yml`](../src/main/resources/application.yml), `pom.xml` | `support.memory.*` settings, and the `spring-ai-agent-session` dependency |

## How it works

1. `SupportCli` passes `RunIdentification.forSession(sessionId)` with every message: many runs, one conversation.
2. Before the run, `SessionFeature` loads the earlier messages of that session.
3. `FORKED` nodes start with a **copy** of them, so triage and the specialists know what "it" is. What they add to
   their copy stays private.
4. `remember` is the only node that writes to the shared conversation: the customer's words, and our reply.
5. After the run, the feature saves what was added. Past 20 turns it has the model summarize all but the last 5.

## Why

Models are stateless. Without memory, "when does **it** arrive?" means nothing. But sending everything to everyone
is just as bad: triage JSON and tool results would pile up, cost tokens and distract the model. So:

| Mode | The subagent starts with | Its messages are | Used here for |
|---|---|---|---|
| `ISOLATED` | Nothing | Private | Refunds and its analysts, which get a complete case |
| `FORKED` | A copy of the conversation | Private | Triage and the specialists, which need to know what "it" is |
| `DELEGATED` (the default) | A copy of the conversation | Private, but its request and final answer are added to the parent | Not used: it would record our internal prompts as if the customer had written them |

With everyone isolated or forked, a single `remember` node decides what the conversation contains: the customer's
words and our reply.

**Compaction.** A long conversation costs more with every message. After 20 turns, all but the latest 5 are
replaced by a summary written by the model.

## Run it

```bash
./mvnw -q spring-boot:run
```

Try, in this order:

1. `Where is my order 1003?`
2. `When does it arrive?`
3. `/new`
4. `When does it arrive?` It no longer knows.

To see compaction, lower the limits and chat for three turns:

```bash
./mvnw -q spring-boot:run -Dspring-boot.run.arguments="--support.memory.max-turns=2 --support.memory.keep-turns=1"
```

Sessions live in memory and end with the process. Swapping the `SessionService` for a JDBC one needs no change
to the agents.

## What is missing

Refunds are still only announced, never paid, and nobody would want a model to pay out 349.00 on its own. Also,
if the process dies in the middle of a refund, the work is lost. Both are fixed in **step 09**.

**Next:** `git switch step-09-human-in-the-loop`
