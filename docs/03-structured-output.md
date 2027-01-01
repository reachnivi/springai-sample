# Step 03: Structured output

**Pattern: structured output.** The model fills in a type you define, so its answer can drive ordinary code.

## What gets built

A second agent, `triageAgent`, that turns a message into a `Triage` record. Plain Java then calls the two agents
in turn.

```
Ticket ──▶ triageAgent ──Triage(category, sentiment, orderId, summary)──▶ Java ──▶ supportAgent ──▶ answer
```

## Why

Programs need values, not prose. `triage.category() == REFUND` is something the compiler checks and a `switch` can
branch on. It also splits one vague job ("help the customer") into two sharp ones, which are easier to prompt and
to test.

## Where to look

| File | What to notice |
|---|---|
| [`Triage`](../src/main/java/com/example/support/ticket/Triage.java) | The record **is** the prompt: names, enum constants and descriptions become the JSON schema |
| [`SupportAgentConfig`](../src/main/java/com/example/support/agent/SupportAgentConfig.java) | `.inputType(Ticket.class, Ticket::message).outputType(Triage.class)` gives an `Agent<Ticket, Triage>` |
| [`SupportDesk`](../src/main/java/com/example/support/ticket/SupportDesk.java) | Hand-written orchestration. Remember it for the next step |

## Run it

```bash
./mvnw -q spring-boot:run
```

Try:

- `My espresso machine from order 1002 arrived broken and I am furious`
- `How do I pair my wireless keyboard?`

## What is missing

`SupportDesk` starts **two unrelated runs**: two run ids, two usage counts, and nothing to trace, resume or
give a shared memory to. And every kind of request still goes to the same generalist. Both are fixed in
**step 04**.

**Next:** `git switch step-04-routing`
