# Step 03: Structured output

**Pattern: structured output.** The model fills in a type you define, so its answer can drive ordinary code.

## What gets built

A second agent, `triageAgent`, that turns a message into a `Triage` record. Plain Java then calls the two agents
in turn.

```mermaid
flowchart LR
    you([You]) --> cli["SupportCli"]
    cli -- "Ticket" --> desk["SupportDesk<br/>plain Java"]
    desk -- "1. Ticket" --> triage(["triageAgent<br/>Agent&lt;Ticket, Triage&gt;"])
    triage -- "2. Triage<br/>category, sentiment,<br/>orderId, summary" --> desk
    desk -- "3. message + tone" --> agent(["supportAgent"])
    agent --> tools[["OrderTools"]]
    class desk,triage new
    class cli changed
    class you,agent,tools same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code.
Every agent calls the model. That arrow is left out from here on, to keep the diagrams readable.

## What is added

| | File | What it does |
|---|---|---|
| New | [`Triage`](../src/main/java/com/example/support/ticket/Triage.java) | What the model must return. The record **is** the prompt: names, enum constants and descriptions become the JSON schema. Comments do not, so the meaning of each category is in a description |
| New | [`Ticket`](../src/main/java/com/example/support/ticket/Ticket.java) | Who wrote, and what |
| New | [`SupportDesk`](https://github.com/reachnivi/springai-sample/blob/step-03-structured-output/src/main/java/com/example/support/ticket/SupportDesk.java) | Hand-written orchestration: triage, then answer. Remember it for the next step |
| Changed | [`SupportAgentConfig`](https://github.com/reachnivi/springai-sample/blob/step-03-structured-output/src/main/java/com/example/support/agent/SupportAgentConfig.java) | A second bean, `triageAgent` |
| Changed | [`SupportCli`](../src/main/java/com/example/support/cli/SupportCli.java) | Talks to `SupportDesk` instead of the agent |

## How it works

1. Two lines give an agent domain types on both sides:

   ```java
   .inputType(Ticket.class, Ticket::message)   // how to turn a Ticket into a prompt
   .outputType(Triage.class)                   // what to get back
   ```

2. Spring AI derives a JSON schema from `Triage` and adds it to the prompt.
3. The model answers with JSON, for example `{"category": "REFUND", "sentiment": "NEGATIVE", ...}`, which is parsed
   into a `Triage`. Anything that does not fit fails the run instead of slipping through.
4. `SupportDesk` uses the value in an ordinary `switch`: for a `NEGATIVE` sentiment, the second agent is told to
   acknowledge it first.

## Why

Programs need values, not prose. `triage.category() == REFUND` is something the compiler checks and a `switch` can
branch on. It also splits one vague job ("help the customer") into two sharp ones, which are easier to prompt and
to test.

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
