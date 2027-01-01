# Step 04: Prompt chaining and routing

**Patterns: prompt chaining** (one agent's output is the next one's input) **and routing** (classify first, then
hand over to a specialist).

## What gets built

The support desk becomes a graph. Triage runs first, then exactly one of four specialists.

```
                         ┌─ ORDER ─────▶ orders ────┐
Ticket ─▶ triage ────────┼─ REFUND ────▶ refunds ───┼─▶ SupportReply
       (Triage record)   ├─ TECHNICAL ─▶ technical ─┤
                         └─ otherwise ─▶ general ───┘
```

## Why

- **Better answers.** Four short prompts beat one long prompt full of "if it is about refunds, then...".
- **Less risk.** `technical` has no order tools, so it cannot misuse them.
- **Predictable.** The model only classifies. Which agent runs is decided by a Java predicate you can test.
- **One run.** One run id, one token count and one trace for the whole desk, which hand-written glue did not give
  you. Steps 08 and 09 depend on that.

## Where to look

| File | What to notice |
|---|---|
| [`SupportDeskConfig`](../src/main/java/com/example/support/agent/SupportDeskConfig.java) | `edge(from, to, condition, transformer)`. The compiler checks that connected nodes have matching types |
| [`SpecialistsConfig`](../src/main/java/com/example/support/agent/SpecialistsConfig.java) | One job, one short prompt and a minimal tool set per agent |
| [`RoutingTests`](../src/test/java/com/example/support/RoutingTests.java) | Every route is covered without a real model |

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
