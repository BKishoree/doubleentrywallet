# Top GitHub Repositories, Credits & Sources

Synthesized from verified open-source agent repositories, framework documentation, and official engineering guides. *(Star counts fluctuate dynamically and reflect approximate public standings at the time of research.)*

---

## 1. Most-Starred Open-Source Coding Agents (GitHub)

| Repository | Credits / Maintainer | Link | Core Architecture & Takeaway |
| :--- | :--- | :--- | :--- |
| **OpenHands** *(formerly OpenDevin)* | OpenHands Community | https://github.com/OpenHands/OpenHands | Sandboxed autonomous software engineer with terminal, browser, and event-stream architecture (~85k–94k+ stars). |
| **Cline** *(formerly Claude Dev)* | Cline | https://github.com/cline/cline | IDE-native VS Code agent built around a strict **Plan / Act** checkpoint workflow (~60k–72k+ stars). |
| **Aider** | Aider-AI (Paul Gauthier & contributors) | https://github.com/Aider-AI/aider | Terminal-first pair programmer using a repository symbol map (`repo map`) and Git commit discipline (~42k–46k+ stars). |
| **SWE-agent** | Princeton NLP | https://github.com/SWE-agent/SWE-agent | Issue-to-patch autonomous agent with custom Agent-Computer Interface (ACI) for SWE-bench evaluation. |
| **mini-SWE-agent** | Princeton NLP | https://github.com/SWE-agent/mini-SWE-agent | Lightweight reference implementation of SWE-agent. |
| **awesome-cursorrules** | PatrickJS & contributors | https://github.com/PatrickJS/awesome-cursorrules | Community directory of stack-specific `.cursorrules` / `.mdc` templates. |

---

## 2. Most-Starred Multi-Agent Orchestration Frameworks (GitHub)

| Framework | Credits / Maintainer | Link | Orchestration Model |
| :--- | :--- | :--- | :--- |
| **MetaGPT** | geekan / FoundationAgents | https://github.com/geekan/MetaGPT | SOP-driven software company simulation (PM, Architect, Engineer, QA) with structured document handoffs (~61k+ stars). |
| **AutoGen** *(legacy/archived core)* | Microsoft | https://github.com/microsoft/autogen | Conversational multi-agent message-passing and group-chat orchestration (~52k–60k+ stars). |
| **LangGraph** | LangChain | https://github.com/langchain-ai/langgraph | Stateful directed graphs with durable checkpointing, cycles, and human-in-the-loop interrupts (~44k–45k+ stars). |
| **CrewAI** | crewAIInc | https://github.com/crewAIInc/crewAI | Role-based sequential and hierarchical task delegation across specialized agent personas (~41k+ stars). |
| **Google ADK (Python)** | Google | https://github.com/google/adk-python | Code-first agent framework with `LlmAgent`, workflow agents, session state, evals, and A2A/MCP support (~17k–22k+ stars). |

---

## 3. Official Engineering Guides & Standards (Credits & Links)

* **Anthropic — *"Building Effective Agents"* (Erik Schluntz & Barry Zhang):** Workflows vs. Agents, Routing, Orchestrator-Workers, Evaluator-Optimizer — https://www.anthropic.com/research/building-effective-agents
* **OpenAI — *"A Practical Guide to Building Agents"*:** Single-agent baselines, strongly typed tool schemas, layered guardrails, and human handoffs — https://cdn.openai.com/business-guides-and-resources/a-practical-guide-to-building-agents.pdf
* **Agentic AI Foundation — `AGENTS.md` Specification:** Universal, version-controlled repository instruction standard for coding agents — https://agents.md/ | https://github.com/agentsmd/agents.md
* **Google — *"Agents"* Whitepaper & Developer Resources:** Reasoning loops (ReAct, CoT), tool abstractions (Extensions, Functions, Data Stores), and orchestration (covered via Google Cloud / Kaggle Agents whitepaper series).
