# Step 06: Evaluator-optimizer

**Pattern: evaluator-optimizer, also called reflection or generator-critic.** One agent writes, another reviews,
and the draft goes round until it is good enough or the attempts run out.

## What gets built

`replyWriter` keeps its signature, `Agent<ReplyBrief, String>`, but now contains a loop.

```mermaid
flowchart TB
    subgraph refunds["refundsAgent"]
        direction LR
        open["open-case"] --> analysts(["policy, risk, loyalty<br/>in parallel"]) --> decide(["decide"]) --> reply(["reply"])
    end
    reply == "zoom in" ==> draft
    subgraph writer["replyWriter: ModelGraphAgent"]
        direction LR
        draft(["draft"]) --> review(["review<br/>replyCritic"])
        review -- "feedback" --> revise(["revise"])
        revise --> review
        review -- "accepted,<br/>or 3rd draft" --> done["text"]
    end
    class draft,review,revise,done new
    class reply changed
    class open,analysts,decide same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code. The support desk around it is the same as in step 05.

## What is added

| | File | What it does |
|---|---|---|
| New | [`ReplyWriterConfig`](../src/main/java/com/example/support/refund/ReplyWriterConfig.java) | The writer's loop, and `replyCritic`, whose prompt is a checklist and not "is this good?" |
| New | [`Draft`](../src/main/java/com/example/support/refund/Draft.java), [`Critique`](../src/main/java/com/example/support/refund/Critique.java), [`ReviewedDraft`](../src/main/java/com/example/support/refund/ReviewedDraft.java) | What goes round. A draft carries its own number, so the exit condition is a pure function |
| New | [`ReplyWriterTests`](../src/test/java/com/example/support/ReplyWriterTests.java) | Covers both exits: accepted, and out of attempts |
| Removed | The one-call `replyWriter` in `RefundsConfig` | Its callers do not notice |

## How it works

1. `draft` writes a first version and numbers it 1.
2. `review` calls `replyCritic`, a **separate agent** in a fresh conversation. It returns
   `Critique(accepted, feedback)`.
3. Two edges leave `review`. The first is the exit, the second closes the cycle:

   ```java
   .edge(review, g.end, ReplyWriterConfig::isFinal, reviewed -> reviewed.draft().text())
   .edge(review, revise)
   .edge(revise, review)
   ```

4. `revise` shares its conversation with `draft`, so the writer remembers what it wrote and only needs the
   feedback.

## Why

Models are better at spotting a flaw in a text than at avoiding it in the first place. The critic starts from a
fresh conversation, so it is not attached to the draft. This pays off when two things are true: you can **state
what good looks like**, and feedback really improves the result.

Every loop needs an exit you control. Here it is `MAX_DRAFTS`. The framework adds a safety net: a run stops
after 100 graph nodes by default (`GraphWalker.MAX_ITERATIONS`).

## Good to know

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
