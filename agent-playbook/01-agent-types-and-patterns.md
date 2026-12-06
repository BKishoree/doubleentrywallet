# Agent Types & Design Patterns

Based on Anthropic's *"Building Effective Agents"*, OpenAI's *"A Practical Guide to Building Agents"*, and Google's *"Agents"* whitepaper, the first rule of agent engineering is: **start with the simplest pattern that solves the problem, and only add autonomy when deterministic code paths fall short.**

---

## 1. Workflows vs. Agents (Core Distinction)

| Dimension | Workflow | Autonomous Agent |
| :--- | :--- | :--- |
| **Control Flow** | Deterministic code orchestrates LLMs and tools along predefined paths. | The LLM dynamically decides which tools to call, in what order, and when to stop. |
| **Predictability** | High — easy to test, debug, and bound latency/cost. | Lower — requires strict loop caps, sandboxing, and trajectory evals. |
| **Best For** | Well-defined pipelines (classify $\to$ extract $\to$ validate $\to$ save). | Open-ended tasks where steps cannot be hardcoded in advance (coding, deep research). |

---

## 2. The 7 Core Patterns

### 1. Single-Step / Augmented LLM
* **How it works:** One LLM call augmented with retrieval (RAG), structured outputs, or single-turn tool calls.
* **Use when:** A single prompt + schema solves the task (e.g., summarizing a ledger audit log or classifying a support ticket).

### 2. Prompt Chaining
* **How it works:** Fixed sequence of LLM calls where each step processes the previous step's output, with programmatic validation gates in between.
* **Use when:** A task decomposes cleanly into fixed sub-steps (e.g., Draft SQL DDL $\to$ Validate 3NF & constraints $\to$ Generate JPA entity).

### 3. Routing
* **How it works:** A lightweight classifier/LLM inspects the input and routes it to a specialized downstream prompt, model, or workflow.
* **Use when:** Distinct input categories require different expertise or cost tiers (e.g., simple Q&A $\to$ fast/cheap model; distributed locking design $\to$ reasoning model).

### 4. Parallelization (Sectioning & Voting)
* **How it works:**
  * **Sectioning:** Split independent subtasks across parallel LLM calls (e.g., reviewing 5 microservices simultaneously).
  * **Voting:** Run the same prompt multiple times to get consensus on high-risk checks (e.g., security vulnerability scanning).

### 5. ReAct / Single-Agent Tool Loop
* **How it works:** One `LlmAgent` operates in an iterative **Thought $\to$ Action (Tool Call) $\to$ Observation** loop until the task is complete.
* **Use when:** The agent needs to explore, read files, run tests, and adapt based on compiler/test feedback (e.g., fixing a failing Maven build).

### 6. Orchestrator-Workers
* **How it works:** A central **Orchestrator** dynamically breaks an unpredictable task into subtasks, delegates them to specialized **Workers** in parallel, and synthesizes the final result.
* **Use when:** You cannot know ahead of time how many files or domains a task will touch (e.g., multi-service refactoring or codebase-wide security audits).

### 7. Evaluator-Optimizer
* **How it works:** A **Generator** produces an artifact; an **Evaluator** critiques it against explicit criteria and sends structured feedback back in a loop until it passes.
* **Use when:** There are clear pass/fail criteria (e.g., SQL constraint compliance, unit test pass rate, OWASP security checklist).

---

## 3. When NOT to Use Multi-Agent Autonomy
* Do **not** use an autonomous agent if a deterministic script, regex, SQL constraint, or single LLM call solves the problem.
* Do **not** split into multiple agents until a single agent fails due to **context bloat** (too many conflicting rules/tools in one prompt) or **parallelism requirements**.
