# Engineering Workflows & Repository Setups

How senior software engineers and high-performing teams structure repositories so AI coding agents (Cursor, Claude Code, Copilot, Codex, Antigravity) stay accurate and consistent.

---

## 1. Repository Instruction Standards (`AGENTS.md` / `CLAUDE.md` / `.cursor/rules`)

1. **`AGENTS.md` (Universal Open Standard):**
   * Stewarded under the Linux Foundation / Agentic AI Foundation as a universal *"README for machines"*.
   * Parsed natively across tools (Cursor, GitHub Copilot, OpenAI Codex, Antigravity).
2. **`CLAUDE.md` (Tool-Specific Wrapper):**
   * Keep one source of truth in `AGENTS.md` and import it via `@AGENTS.md` inside `CLAUDE.md` (or mirror `GEMINI.md` / `AGENTS.md`) so rules never drift.
3. **Path-Scoped Rules (`.cursor/rules/*.mdc`):**
   * In large repos/monorepos, use glob-scoped rule files (e.g., `payment-service/**/*.java` vs. `frontend/**/*.tsx`) so you don't waste context window tokens on irrelevant rules.

---

## 2. Rules for Writing High-Signal Instruction Files

* **Keep It Lean (< 150 Lines):** Bloated files dilute model attention and cause agents to ignore critical invariants.
* **Cut Generic Advice:** Never waste space on *"write clean code"* or *"use meaningful variable names"*. Document only **project-specific facts, commands, and non-obvious constraints**.
* **Lead with Exact Commands:** Put exact build, test, lint, and migration commands near the top (e.g., `.\mvnw.cmd test-compile` instead of assuming global `mvn`).
* **Turn Every Bug Into a Rule:** Treat `AGENTS.md` / `GEMINI.md` as code—whenever a review catches a subtle architectural mistake, document the rule immediately so it never repeats.

---

## 3. Production SDLC Multi-Agent Workflow

A proven 5-stage engineering pipeline used across tools like Cline, OpenHands, and LangGraph coding workflows:

```
[1. Planner / Architect]
   • Reads requirements + existing files (read-only)
   • Validates intent, identifies edge cases, outputs scoped task plan
        │
        ▼ (Human Alignment Gate for structural changes)
[2. Coder]
   • Implements ONLY the approved scope in small, clean diffs
   • Follows existing repo conventions & base classes
        │
        ▼
[3. Verifier (Deterministic)]
   • Runs compiler, unit/integration tests, and schema checks
   • Fails fast back to Coder with exact error output
        │
        ▼
[4. Staff Reviewer]
   • Audits diff against invariants, concurrency, security, and DRY
   • Outputs APPROVED or structured REQUEST_CHANGES
        │
        ▼
[5. Human Merge]
```
