# Step 14: Tools from an MCP server

**Pattern: shared tools over the Model Context Protocol (MCP).** A system offers its data and functions once, and any
agent can use them: this one, the one in your IDE, or one written in another language.

## What gets built

The product team runs a catalog with prices, stock and manuals. The `technical` and `general` agents look things up
there instead of guessing.

```mermaid
flowchart LR
    subgraph support["Support desk: your terminal"]
        technical(["technical"]) --> guard["Guardrails<br/>and tracing"]
        general(["general"]) --> guard
        guard --> filter["MCP client<br/>allowed tools only"]
    end
    subgraph catalog["Catalog: another process, port 8082"]
        endpoint["MCP server<br/>/mcp"] --> tools[["searchProducts<br/>productManual"]]
    end
    filter <-- "MCP over HTTP" --> endpoint
    class filter,endpoint,tools new
    class technical,general changed
    class guard same
    classDef new fill:#d4f4dd,stroke:#1a7f37,stroke-width:3px,color:#0b3d1c
    classDef changed fill:#fff3c4,stroke:#bf8700,stroke-width:2px,stroke-dasharray:6 3,color:#4d3800
    classDef same fill:#eef1f4,stroke:#8c959f,color:#24292f
```

**Green** is new in this step, **yellow with a dashed border** is changed, grey was there before. Rounded boxes are
agents, which call the model. Square boxes are plain code. There is no agent and no model in the catalog.

## What is added

| | File | What it does |
|---|---|---|
| New | [`CatalogApplication`](../src/main/java/com/example/catalog/CatalogApplication.java), [`catalog.yml`](../src/main/resources/catalog.yml) | The MCP server, a Spring Boot application of its own |
| New | [`CatalogTools`](../src/main/java/com/example/catalog/CatalogTools.java) | Two methods with `@McpTool`, the counterpart of `@Tool` |
| New | [`CatalogClientConfig`](../src/main/java/com/example/support/catalog/CatalogClientConfig.java) | Which of the server's tools our agents may see |
| New | [`CatalogTests`](../src/test/java/com/example/support/CatalogTests.java) | Both applications over real HTTP, and what happens when the catalog is down |
| Changed | [`SpecialistsConfig`](../src/main/java/com/example/support/agent/SpecialistsConfig.java) | `technical` and `general` get the tools, if there are any |
| Changed | `application.yml`, `pom.xml` | The connection, and the MCP client and server starters |

## How it works

```mermaid
sequenceDiagram
    participant T as technical
    participant G as Guardrails
    participant M as MCP client
    participant C as Catalog (port 8082)
    M->>C: tools/list
    C-->>M: searchProducts, productManual, with descriptions
    Note over T,M: to the model, tools like any other,<br/>named catalog_searchProducts and catalog_productManual
    T->>G: catalog_searchProducts(name "keyboard")
    G->>M: still within the limit
    M->>C: tools/call
    C-->>T: KB-7: Wireless keyboard, 49.90, 120 in stock
    T->>C: catalog_productManual(productId "KB-7"), the same way
    C-->>T: Pairing: hold Fn and B for three seconds ...
```

1. **The connection is configuration**, in `application.yml` under `spring.ai.mcp.client`. Spring AI makes a
   `ToolCallbackProvider` of it, and that goes into `defaultTools` like a class with `@Tool` methods.
2. **Guardrails, metrics and traces cover the new tools** without a change. They sit between the agent and the tool, and
   do not care where the tool lives.
3. **The protocol is the revision of July 2026** (`protocol: modern`). It has no handshake and no sessions: every
   request stands alone, so any instance behind a load balancer can answer it. Many servers out there still speak an
   older revision. For those, leave `protocol` out.
4. **If the catalog is down**, its tools are missing from the next request, and the agent answers without them. If it
   goes down in the middle, the model gets the error as the result of the tool call.

## Why

Remember step 11? **A2A** connects you to another *agent*, with its own model and judgement. **MCP** connects you to *tools
and data*. The catalog has nothing to decide, so MCP is the right one.

Keep using `@Tool` for what belongs to your application, like `OrderTools`. MCP pays off when a system has another
owner, or more than one agent needs it.

**An MCP server is code you trust with your prompt.** The names and descriptions of its tools, and all its results, are
text that your model reads, and may follow. That is why `CatalogClientConfig` lists the allowed tools: one that appears on
the server tomorrow does not reach the agents until you have looked at it. Keep an eye on servers you do not run
yourself.

## Run it

Two terminals. In the first, the catalog. It needs no model and no key:

```bash
./mvnw -q spring-boot:run -Dstart-class=com.example.catalog.CatalogApplication
```

In the second, the desk, set up for your provider as always:

```bash
./mvnw -q spring-boot:run -Dspring-boot.run.arguments="--spring.ai.mcp.client.enabled=true"
```

Try:

- `How do I pair my wireless keyboard with another laptop?` Only the manual knows about `Fn` and `Esc`. The catalog logs each
  call in the first terminal.
- `Do you have desk lamps in stock?` Our first version of the prompt did not say "look it up". The model was happy to
  recommend two lamps that do not exist. Having a tool is not the same as using it.
- The first question again, without the catalog. The answer sounds just as sure, and is made up.

The catalog also works for other agents, for example one in your IDE: add `http://localhost:8082/mcp` as an MCP server. It
is open to anyone who can reach it, so secure it before you expose it beyond your machine.

What you just saw is part of the evaluation too. Two cases in
[`evaluation.yml`](../src/main/resources/evaluation.yml), `keyboard-manual` and `stock`, pass only while the catalog is running and connected.

```bash
./mvnw -q spring-boot:run -Dstart-class=com.example.evaluation.EvaluationApplication -Dspring-boot.run.arguments="--spring.ai.mcp.client.enabled=true --evaluation.only=keyboard-manual,stock"
```

## What is missing

A manual says how the product works. It does not say how *we* work: what to ask when a parcel arrives damaged, or how a
warranty claim goes. You could put all of it into the prompts, and every request would carry it along. That is **step 15**.

**Next:** `git switch step-15-skills`
