# Step 06: Evaluator-optimizer

**Pattern: evaluator-optimizer, also called reflection or generator-critic.** One agent writes, another reviews,
and the draft goes round until it is good enough or the attempts run out.

## What gets built

`replyWriter` keeps its signature, `Agent<ReplyBrief, String>`, but now contains a loop.

```
ReplyBrief ─▶ draft ─▶ review ──┬── accepted, or 3rd draft ─▶ String
                         ▲      │
                         │      └── feedback ─▶ revise ─┐
                         └─────────────────────────────┘
```

## Why

Models are better at spotting a flaw in a text than at avoiding it in the first place. The critic starts from a
fresh conversation, so it is not attached to the draft. This pays off when two things are true: you can **state
what good looks like**, and feedback really improves the result.

Every loop needs an exit you control. Here it is `MAX_DRAFTS`. The framework adds a safety net: a run stops
after 100 graph nodes by default (`GraphWalker.MAX_ITERATIONS`).

## Where to look

| File | What to notice |
|---|---|
| [`ReplyWriterConfig`](../src/main/java/com/example/support/refund/ReplyWriterConfig.java) | The cycle is two edges. The critic's prompt is a checklist, not "is this good?" |
| [`Draft`](../src/main/java/com/example/support/refund/Draft.java) | Carries its own number, so the exit condition is a pure function |
| [`ReplyWriterTests`](../src/test/java/com/example/support/ReplyWriterTests.java) | Both exits are covered: accepted, and out of attempts |

This step uses the third kind of agent. To choose between them:

| Agent | Use it when | In this project |
|---|---|---|
| `ChatClientAgent` | The standard tool loop is enough | triage, orders, analysts |
| `ModelGraphAgent` | It is **one** agent, but you want to draw its inner loop | `replyWriter` |
| `GraphAgent` | You coordinate **several** agents or plain code | `supportDesk`, `refundsAgent` |

## Run it

```bash
./mvnw -q spring-boot:run
```

Try `My espresso machine, order 1002, leaks everywhere. This is a disgrace!` and look for `review` and `revise`
in the trace. A good first draft is accepted at once, so `revise` may not appear. To force it, add a picky rule
to the critic, such as "ends with a haiku".

## What is missing

Routing picks exactly one specialist. A customer who asks two things at once gets half an answer. That is
**step 07**.

**Next:** `git switch step-07-supervisor`
