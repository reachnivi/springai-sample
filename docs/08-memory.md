# Step 08: Memory

**Patterns: conversational memory and context engineering.** Remembering is easy. Deciding **who sees what**, and
what to forget, is the real work.

## What gets built

Follow-up questions work. The desk loads the conversation before a run and stores the new messages after it.

```
               ┌──────────────── session store ◀───────────────┐
               ▼ load                                    store │
Ticket ─▶ [ triage ─▶ one of the specialists ─▶ remember ] ────┘
              └── fork ──┴── fork                └─ adds what was really said
```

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

## Where to look

| File | What to notice |
|---|---|
| [`MemoryConfig`](../src/main/java/com/example/support/memory/MemoryConfig.java) | `SessionFeature` with a compaction trigger and strategy |
| [`SupportDeskConfig`](../src/main/java/com/example/support/agent/SupportDeskConfig.java) | `.enable(memory)` on the top-level agent only, `FORKED` nodes, and `remember` |
| [`SupportCli`](../src/main/java/com/example/support/cli/SupportCli.java) | `RunIdentification.forSession(sessionId)`: many runs, one conversation |
| [`MemoryTests`](../src/test/java/com/example/support/MemoryTests.java) | Follow-ups, separate sessions, and compaction |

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
