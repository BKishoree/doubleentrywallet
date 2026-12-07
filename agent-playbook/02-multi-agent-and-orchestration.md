# Multi-Agent Systems & Production Orchestration

Production failures in multi-agent systems rarely come from model intelligence—they come from **coordination breakdowns, context loss at handoffs, and missing external guardrails**.

---

## 1. Multi-Agent Topologies

1. **Sequential Pipeline:** Agent A $\to$ Agent B $\to$ Agent C (e.g., Planner $\to$ Coder $\to$ Reviewer $\to$ Verifier). Simple and deterministic.
2. **Supervisor / Hierarchical:** A central Orchestrator delegates to specialized Worker agents (Researcher, Backend Engineer, DB Architect, Security Auditor) and merges their outputs.
3. **Stateful Directed Graph (LangGraph pattern):** Nodes are agents/tools; edges are deterministic or conditional transitions backed by persistent state/checkpoints and human-in-the-loop pause points.
4. **Swarm / Shared-Board:** Autonomous peer agents post updates and hand off work on a shared message board. Best reserved for large parallelizable tasks with clear ownership boundaries.

---

## 2. Solving the Handoff Problem

When Agent A passes work to Agent B, passing the entire raw chat transcript inflates token cost and injects noise. Treat handoffs like **microservice API contracts**:

### Scoped Context + Structured Handoff Contract
Every handoff between agents should pass a compact, schema-validated payload containing:
1. **`task_id` / `run_id`:** Traceability across agents.
2. **`origin_agent` & `destination_agent`:** Explicit ownership transfer.
3. **`objective`:** Exact deliverable and definition of done.
4. **`payload`:** Only the relevant diffs, file paths, or structured findings (never raw multi-turn history).
5. **`non_negotiable_constraints`:** Invariants that must not be dropped (e.g., *"Use `BIGINT` minor units; preserve `ON DELETE RESTRICT`"*).
6. **`state_pointer`:** Reference to logs/artifacts if deeper inspection is needed.

---

## 3. Externalized Guardrails (Never Rely on Prompts Alone)

An LLM cannot reliably police itself. Production guardrails live **outside** the model loop in deterministic code:

* **Hard Circuit Breakers:** Enforce max iterations, max tool calls, token budgets, and wall-clock timeouts so a Coder/Reviewer loop cannot spin indefinitely.
* **Deterministic Validation:** Run actual compilers (`mvn test-compile`), linters, SAST scanners, and schema validators—never accept an agent's claim that "code looks valid" without running the build.
* **PII & Secret Scrubbing:** Strip credentials, tokens, and raw PII before sending context to models or logging traces.
* **Human-in-the-Loop (HITL) Gates:** Require explicit human approval before destructive actions (DB migrations on prod, force pushes, external payments, production deployments).

---

## 4. Observability & Evaluations

* **Distributed Tracing:** Instrument every agent hop, tool call, latency, and token cost with OpenTelemetry (or LangSmith / Arize / Phoenix).
* **Two-Tier Evals:**
  1. **Component Evals:** Test each agent's prompt + schema in isolation against golden test cases.
  2. **Trajectory Evals:** Test the end-to-end multi-agent path in CI/CD to verify both final accuracy and efficient tool/hop count.
