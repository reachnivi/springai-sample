# Step 09: Human-in-the-loop and durable execution

**Patterns: human-in-the-loop** (a person decides at the critical point) **and durable execution** (a run
survives waiting, failures and restarts). They belong together: people take hours to answer, and no process
should have to stay up for that.

## What gets built

Refunds are now really issued. Above 100.00, a manager has to approve first.

```
... decide ──┬── declined, or up to 100 ───────────────────────────┐
             │                                                     ▼
             └── above 100 ─▶ approve ─▶ apply-verdict ─────────▶ settle ─▶ reply
                                ║                              (code pays)
                                ║ run stops, state is on disk
                                ▼
                          manager answers, now or next week
```

## Why

- **Autonomy should match the stakes.** The agents prepare everything, and a person confirms what is costly or
  hard to undo. Asking for every small refund would only teach managers to click "yes".
- **The limit is an edge condition**, not a sentence in a prompt. No customer can talk their way around it.
- **The same checkpoints handle crashes.** If the model provider fails while the reply is written, the analysis is
  not paid for twice. (Parallel nodes are one unit: if an analyst fails, all three run again.)

## Where to look

| File | What to notice |
|---|---|
| [`RefundsConfig`](../src/main/java/com/example/support/refund/RefundsConfig.java) | `AgentNodes.interrupt("approve", ...)` takes a `RefundProposal` and, on resume, outputs a `ManagerVerdict` |
| [`DurabilityConfig`](../src/main/java/com/example/support/durability/DurabilityConfig.java) | `CheckpointFeature` saves the run after every node |
| [`SupportCli`](../src/main/java/com/example/support/cli/SupportCli.java) | Catches `InteractionRequiredException`, then calls `resumeResult(runId, verdict)`. An interruption is not a failure |
| [`RefundLedger`](../src/main/java/com/example/support/refund/RefundLedger.java) | The run id is an **idempotency key**. A crash between paying and saving repeats the step, and must not pay twice |
| [`HumanInTheLoopTests`](../src/test/java/com/example/support/HumanInTheLoopTests.java) | Restarts the whole application between the question and the answer |

Two kinds of identity are at work: the **session id** is the conversation, and the **run id** is one piece of
work that may need several attempts.

## Run it

```bash
./mvnw -q spring-boot:run
```

Try:

1. `My espresso machine, order 1002, stopped heating. I want a refund.`
2. Answer `later`, and note the `/approve ...` command it prints.
3. `exit`, and start the application again.
4. Paste the command. Only the remaining steps run.

Small refunds (`I want to return order 1001`) go through without asking. To see crash recovery, switch your
network off in the middle of a run, switch it on again, and type `/retry`.

Checkpoints are JSON files in `.checkpoints`, deleted when a run completes. **They contain customer data**, so
protect them like your database. The ledger and the conversations are in-memory samples, and do start afresh.

## What is missing

Ask `What is in order 2001?`. It belongs to another customer, and the `orders` agent will tell you anyway. Nothing
stops a card number from reaching the model either. Both are fixed in **step 10**.

**Next:** `git switch step-10-guardrails-observability`
