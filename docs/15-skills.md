# Step 15: Agent skills

**Pattern: skills with progressive disclosure.** Knowledge about *how to do something* lives in folders. The agent sees a one-line
description of each, and loads the full text only when it needs it.

## What gets built

Three procedures of the support team, for the `technical` and `general` agents.

```mermaid
flowchart TB
    subgraph files["src/main/resources/skills"]
        s1["descaling/SKILL.md"]
        s2["damaged-delivery/SKILL.md"]
        s3["warranty-claim/SKILL.md"]
    end
    files -- "read at startup" --> tool["Skill tool"]
    tool -- "always: names and<br/>descriptions" --> agents(["technical, general"])
    agents -- "Skill(descaling)" --> guard["Guardrails<br/>and tracing"]
    guard --> tool
    tool -. "only now: all the steps" .-> agents
    agents --> catalog[["Catalog<br/>over MCP"]]
    class s1,s2,s3,tool new
    class agents changed
    class guard,catalog same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code.

## What is added

| | File | What it does |
|---|---|---|
| New | [`skills/descaling`](../src/main/resources/skills/descaling/SKILL.md), [`skills/damaged-delivery`](../src/main/resources/skills/damaged-delivery/SKILL.md), [`skills/warranty-claim`](../src/main/resources/skills/warranty-claim/SKILL.md) | The procedures, in plain Markdown |
| New | [`SkillsConfig`](../src/main/java/com/example/support/skill/SkillsConfig.java) | Makes one tool of all of them, with the `SkillsTool` of the Spring AI community |
| New | [`SkillsTests`](../src/test/java/com/example/support/SkillsTests.java) | The full text is not in the prompt until the skill is loaded |
| Changed | [`SpecialistsConfig`](../src/main/java/com/example/support/agent/SpecialistsConfig.java) | `technical` and `general` get the tool, and are told to follow a skill that fits |
| Changed | [`Triage`](../src/main/java/com/example/support/ticket/Triage.java) | Questions about a warranty go to `technical`, which has the skill |
| Changed | `pom.xml` | `spring-ai-agent-utils`, a community project |

## How it works

A skill is a folder with a `SKILL.md`. Its header is what the agent always sees:

```markdown
---
name: descaling
description: How to descale an espresso machine step by step. Use it when its orange light is on, or the coffee gets cold or slow.
---
# Descaling the espresso machine
It takes 30 minutes. Walk the customer through all the steps, in this order: ...
```

1. At startup, the names and descriptions go into the description of a tool called `Skill`.
2. A customer writes about an orange light. The model sees that `descaling` fits, and calls `Skill` with that name.
3. The result of the call is the rest of the file. Now the model knows the steps, and answers.

The description decides everything: it has to say **when** to use the skill, and not only what it is.

## Why

With three skills you could still put it all in the prompt. With thirty you would pay for all of it in every request, and
the model would have to find the two lines that matter. Loaded on demand, a skill costs one line until it is used.

There is a second reason: the people who know the procedure can write it. A new skill is a Markdown file, and needs no
Java. The format is the same one that coding agents use.

| Where to put what | Example | Why |
|---|---|---|
| The prompt | Tone, safety ("unplug it") | Counts for every message |
| A skill | How to claim the warranty | Needed now and then, and has steps |
| A tool | The price of a product | Data: changes, and has to be exact |
| Code | A manager approves above 100 | Must hold, whatever the model thinks |

That is also why the **refund policy is not a skill**. The policy analyst needs it every time, and a model may
forget to load a skill.

**Skills are instructions**, so treat them like code: review changes, and do not install skills of strangers without reading
them. The format also allows scripts next to the `SKILL.md`. Our agents have no tool to run any, and a support desk
should not have one.

## Run it

Start the catalog, and then the desk, as in [step 14](14-mcp.md):

```bash
./mvnw -q spring-boot:run -Dstart-class=com.example.catalog.CatalogApplication
```

```bash
./mvnw -q spring-boot:run -Dspring-boot.run.arguments="--spring.ai.mcp.client.enabled=true"
```

Try, and look for `tool Skill` in the trace:

- `The orange light of my espresso machine is on. What do I have to do?`
- `My headphones from order 1004 broke after three months. Is there still a warranty?` Our first
  version sent this to `refunds`, which has no skills. A skill only helps if the message reaches an agent that has it.
- Add a skill of your own: a folder in `src/main/resources/skills` with a `SKILL.md`. Then ask for it.

The evaluation has a case for each of the two questions: `orange-light` and `warranty`.

## What is missing

The supervisor splits a message with two questions between two specialists. With four questions it loses track, and some
questions fit none of the specialists. That is **step 16**.

**Next:** `git switch step-16-planning`
