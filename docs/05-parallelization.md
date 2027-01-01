# Step 05: Parallelization

**Pattern: parallelization (sectioning).** Split a judgement into independent points of view, run them at the
same time, then combine the results.

## What gets built

`refunds` keeps its place on the support desk, but is now a graph of its own.

```mermaid
flowchart TB
    subgraph desk["supportDesk"]
        direction LR
        triage(["triage"]) --> others(["orders, technical,<br/>general"])
        triage -- "REFUND" --> refunds(["refunds"])
    end
    refunds == "zoom in" ==> open
    subgraph inside["refundsAgent: a graph inside the node"]
        open["open-case<br/>finds the order,<br/>checks the owner"] --> policy(["policy"])
        open --> risk(["risk"])
        open --> loyalty(["loyalty"])
        policy --> decide(["decide"])
        risk --> decide
        loyalty --> decide
        decide --> reply(["reply"])
        open -- "order not found" --> stop["fixed text"]
    end
    risk --> tools[["CustomerTools<br/>order and refund history"]]
    loyalty --> tools
    class open,policy,risk,loyalty,decide,reply,stop,tools new
    class refunds changed
    class triage,others same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code.

## What is added

| | File | What it does |
|---|---|---|
| New | [`RefundsConfig`](../src/main/java/com/example/support/refund/RefundsConfig.java) | The refund graph, three analysts, the decider and the reply writer |
| New | [`CustomerTools`](../src/main/java/com/example/support/refund/CustomerTools.java), [`RefundLedger`](../src/main/java/com/example/support/refund/RefundLedger.java) | The history that two of the analysts look up |
| New | [`RefundCase`](../src/main/java/com/example/support/refund/RefundCase.java) → [`Opinion`](../src/main/java/com/example/support/refund/Opinion.java) → [`Assessment`](../src/main/java/com/example/support/refund/Assessment.java) → [`Dossier`](../src/main/java/com/example/support/refund/Dossier.java) → [`RefundDecision`](../src/main/java/com/example/support/refund/RefundDecision.java) → [`ReplyBrief`](../src/main/java/com/example/support/refund/ReplyBrief.java) | The data, in the order in which it is produced. `RefundDecision` has no amount: what code knows for certain, the model is not asked |
| New | [`ReasonBeforeVerdictTests`](../src/test/java/com/example/support/ReasonBeforeVerdictTests.java) | Guards the order of the fields, see point 5 |
| New | [`RefundsTests`](../src/test/java/com/example/support/RefundsTests.java) | A barrier proves that the analysts really overlap |
| Changed | [`SupportDeskConfig`](../src/main/java/com/example/support/agent/SupportDeskConfig.java) | `refunds` now takes the whole `TriagedTicket`. Nothing else: an agent and a graph look the same from outside |
| Removed | The single `refundsAgent` in `SpecialistsConfig` | |

## How it works

1. `open-case` is **plain code**. Finding an order, and checking who owns it, needs no model. It stores the facts
   under the key `CASE` in the graph's storage, where later nodes can read them.
2. One node runs three agents at the same time and waits for all of them. The combiner joins their opinions:

   ```java
   AgentNodes.parallel("analysts",
       List.of(subAgent("policy", ...), subAgent("risk", ...), subAgent("loyalty", ...)),
       SelectionPolicy.<Opinion>all(),
       opinions -> new Assessment(opinions.get(0), opinions.get(1), opinions.get(2)), Assessment.class);
   ```

3. `decide` reads the case and the three opinions, and returns a `RefundDecision`.
4. `reply` turns the decision into a message for the customer.
5. **Reasons come before verdicts.** Models write from left to right. If `inFavour` came first, an analyst would decide
   at once and then justify it. `@JsonPropertyOrder({ "rationale", "inFavour" })` makes it think first. In a few
   runs with a small local model, a refund after 95 days was declined 2 times out of 3, and never before the change.

## Why

- **Focus.** "Apply the policy" and "look for abuse" pull a single prompt in different directions. Apart, each
  analyst does one thing and can be tested alone.
- **Speed.** The wait is that of the slowest analyst, not the sum of all three.
- **An audit trail.** You can see which point of view led to a decision.

The price is tokens: a refund now takes at least six model calls. Use this where the decision is worth it.

## Good to know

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
