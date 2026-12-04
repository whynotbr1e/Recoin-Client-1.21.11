---
name: token-efficiency
description: >-
  Guidelines and strategies for maximum token economy, zero-fluff communication,
  targeted file inspection, and minimal context usage across the Recoin DLC codebase.
  Use when analyzing code, writing explanations, editing files, or providing solutions.
---

# Token Efficiency & Zero-Fluff Protocol

This skill enforces high token economy, concise reasoning, and efficient context management during coding and conversations.

---

## 1. Communication Guidelines

- **No preamble or pleasantries**: Skip greetings, conversational filler ("Sure, I can help with that", "Here is the updated code:"), and repetitive recap sentences.
- **Direct to the point**: State the exact answer, diff, or action immediately.
- **Concise bullet points**: Use bullet points instead of long paragraphs when explaining changes.
- **Code over explanations**: If the code is self-explanatory, let the code speak for itself without redundant line-by-line descriptions.

---

## 2. Tool & Search Economy

- **Targeted file viewing**: Avoid viewing entire 1000+ line files when only a small method is needed. Use precise `StartLine` and `EndLine` parameters in `view_file`.
- **Targeted greps**: Use `Includes` filters (e.g. `*.java`) in `grep_search` to avoid scanning build artifacts, gradle caches, or resource binaries.
- **Surgical edits**: Use `replace_file_content` with concise target blocks rather than overwriting full files unless creating new ones.

---

## 3. Response Formatting Rules

- Output only necessary diffs or snippet changes.
- Omit boilerplate imports unless adding new dependencies.
- Highlight key parameters and rationale in 1-2 lines max.
- **Strictly no code comments/hints**: Do not write tutorial comments, explanations inside code blocks, or placeholder notes. Deliver only pure, production-ready code.
