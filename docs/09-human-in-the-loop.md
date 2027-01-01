# Step 09: Human-in-the-loop and durable execution

**Patterns: human-in-the-loop** (a person decides at the critical point) **and durable execution** (a run
survives waiting, failures and restarts). They belong together: people take hours to answer, and no process
should have to stay up for that.

## What gets built

Refunds are now really issued. Above 100.00, a manager has to approve first.

```mermaid
flowchart TB
    cli["SupportCli<br/>customer and manager"] --> desk(["supportDesk<br/>+ CheckpointFeature"])
    desk == "REFUND: zoom in" ==> decide
    subgraph refunds["refundsAgent, second half"]
        decide(["decide"]) -- "approved,<br/>above 100" --> approve{{"approve<br/>run stops here"}}
        approve --> verdict["apply-verdict"]
        verdict --> settle["settle<br/>code pays"]
        decide -- "declined,<br/>or up to 100" --> settle
        settle --> reply(["reply"])
    end
    approve -. "RefundProposal" .-> cli
    cli -. "ManagerVerdict,<br/>now or next week" .-> approve
    desk -- "after every node" --> disk[(".checkpoints/<br/>JSON files")]
    settle --> ledger[("RefundLedger")]
    class approve,verdict,settle,disk new
    class cli,desk,decide,ledger changed
    class reply same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code. `open-case` and the analysts come before `decide`, as in step 05.

## What is added

| | File | What it does |
|---|---|---|
| New | [`DurabilityConfig`](../src/main/java/com/example/support/durability/DurabilityConfig.java) | `CheckpointFeature` saves the run after every node |
| New | [`RefundProposal`](../src/main/java/com/example/support/refund/RefundProposal.java), [`ManagerVerdict`](../src/main/java/com/example/support/refund/ManagerVerdict.java) | The question to the manager, and the answer |
| New | [`HumanInTheLoopTests`](../src/test/java/com/example/support/HumanInTheLoopTests.java) | Restarts the whole application between the question and the answer |
| Changed | [`RefundsConfig`](../src/main/java/com/example/support/refund/RefundsConfig.java) | New nodes `approve`, `apply-verdict` and `settle`, and the edge with the limit |
| Changed | [`RefundLedger`](../src/main/java/com/example/support/refund/RefundLedger.java) | Issues refunds. The run id is an **idempotency key**: a crash between paying and saving repeats the step, and must not pay twice |
| Changed | [`SupportCli`](../src/main/java/com/example/support/cli/SupportCli.java) | Asks the manager, and learns `/approve`, `/reject` and `/retry` |
| Changed | [`application.yml`](../src/main/resources/application.yml), `pom.xml` | The limit and the directory, and the `spring-ai-agent-checkpoint` dependency |

## How it works

```mermaid
sequenceDiagram
    actor C as Customer
    participant CLI as SupportCli
    participant Desk as supportDesk
    participant Disk as .checkpoints
    actor M as Manager
    C->>CLI: I want a refund for order 1002
    CLI->>Desk: result(ticket, run id)
    Desk->>Disk: state after every node
    Desk--xCLI: InteractionRequiredException(RefundProposal)
    CLI->>M: Refund 349.00 for order 1002?
    Note over CLI,M: the application may stop and start again here
    M->>CLI: yes
    CLI->>Desk: resumeResult(run id, verdict)
    Disk->>Desk: load the state
    Note over Desk: continues at apply-verdict, nothing runs twice
    Desk->>CLI: reply
    CLI->>C: Your refund is on its way
```

`AgentNodes.interrupt("approve", ...)` takes a `RefundProposal` and stops the run. An interruption is not a failure.
On resume, the output of that node is the manager's `ManagerVerdict`.

## Why

- **Autonomy should match the stakes.** The agents prepare everything, and a person confirms what is costly or
  hard to undo. Asking for every small refund would only teach managers to click "yes".
- **The limit is an edge condition**, not a sentence in a prompt. No customer can talk their way around it.
- **The same checkpoints handle crashes.** If the model provider fails while the reply is written, the analysis is
  not paid for twice. (Parallel nodes are one unit: if an analyst fails, all three run again.)

## Good to know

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
