# Step 05: Parallelization

**Pattern: parallelization (sectioning).** Split a judgement into independent points of view, run them at the
same time, then combine the results.

## What gets built

`refunds` keeps its place on the support desk, but is now a graph of its own.

```
TriagedTicket ─▶ open-case ──┬─▶ policy ──┐
                   (code)    ├─▶ risk ────┼─▶ decide ─▶ reply ─▶ String
                     │       └─▶ loyalty ─┘
                     └── order not found ─────────────────────▶ String
```

## Why

- **Focus.** "Apply the policy" and "look for abuse" pull a single prompt in different directions. Apart, each
  analyst does one thing and can be tested alone.
- **Speed.** The wait is that of the slowest analyst, not the sum of all three.
- **An audit trail.** You can see which point of view led to a decision.

The price is tokens: a refund now takes at least six model calls. Use this where the decision is worth it.

## Where to look

| File | What to notice |
|---|---|
| [`RefundsConfig`](../src/main/java/com/example/support/refund/RefundsConfig.java) | `AgentNodes.parallel(...)` with a combiner. Replacing an agent with a graph only changed its input type for the desk |
| `open-case` in the same file | **Not every node needs a model.** Finding the order, and checking who owns it, is code |
| `CASE` in the same file | Graph storage: working memory for facts that the edges do not carry |
| [`RefundDecision`](../src/main/java/com/example/support/refund/RefundDecision.java) | No amount field. What code knows for certain, the model is not asked |
| [`RefundsTests`](../src/test/java/com/example/support/RefundsTests.java) | A barrier proves that the analysts really overlap |

`SelectionPolicy.all()` waits for everyone. Others trade completeness for speed or resilience: `first()` is a
race, `atLeast(2, timeout)` tolerates a slow or failing branch, `firstMatching(predicate)` takes the first
acceptable result. `all()` is right here, because a refund without the policy opinion would be wrong.

## Run it

```bash
./mvnw -q spring-boot:run
```

Try:

- `I want to return my keyboard, order 1001`: within 30 days.
- `I don't like the headphones from order 1004, refund please`: 95 days, too late.
- `Refund order 2001`: someone else's order, so no analyst runs.

No money moves yet: the desk only announces a decision. Step 09 issues refunds.

## What is missing

The reply goes out unchecked. If it is cold, or promises something the policy does not offer, nobody notices.
That is **step 06**.

**Next:** `git switch step-06-evaluator-optimizer`
