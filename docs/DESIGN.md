# Design: medium-blog-agent

Stack: Spring Boot (Java 17, Maven) running locally on the owner's machine. No deployment, no API key.
LLM: the local `claude` CLI (Claude Code) in headless mode (`claude -p`), using the owner's logged-in Claude subscription.
The app spawns it with `ProcessBuilder`; Claude's own WebSearch/WebFetch tools do the research.

## Flow
1. Telegram message `topic: consistent hashing` (long polling, allowlisted to the owner's chat id only).
2. **Research agent**: web search + fetch of reputable sources (docs, papers, RFCs) and several top Medium
   articles on the topic. Collects facts with source URLs.
3. **Style analysis**: from the Medium articles, extract structure, tone, hook, heading style, length, code style
   into a short style guide. The owner can also send own notes/links; these are treated as primary material.
4. **Draft**: Claude writes Markdown using only facts from the research notes; every claim traceable to a source.
5. **Fact-check pass**: a second Claude call verifies each claim against the notes and flags or removes unsupported ones.
   Code snippets are compiled/run where feasible.
6. **Images**: diagrams as Mermaid/SVG rendered to PNG (no stock or copyrighted images).
7. **Send to Telegram**: Markdown file + images + sources list. Owner replies with feedback (`revise: ...`) to iterate.
8. **Publish**: Medium no longer issues new API tokens, so "publish" = bot sends the final copy-paste-ready
   Markdown/HTML plus images. Owner pastes into Medium and publishes by hand.

## Components (package dev.afzal.blogagent)
- `telegram`: bot, command parsing (`topic:`, `revise:`, `final`), chat-id allowlist.
- `claude`: wrapper that runs `claude -p --output-format json --allowedTools WebSearch,WebFetch` per step, with timeouts.
- `research`: prompts for research steps (no separate search provider needed).
- `style`: style-guide extraction.
- `draft`: writer + fact-checker, job state (one job per topic, persisted to disk).
- `render`: diagrams, Markdown to Medium-friendly output.

## Config (env only, never committed)
`TELEGRAM_BOT_TOKEN`, `TELEGRAM_OWNER_CHAT_ID`. `claude` must be installed and logged in (`claude` once interactively).

## Notes
- Machine must be on and the app running; Telegram long polling needs no public URL.
- Subscription usage limits apply; each article is several `claude -p` calls. Personal, single-user use only.
- Fallback: `copilot -p` (Copilot CLI) can replace Claude behind the same wrapper.
- Copyright: style analysis only; never copy text from source articles.
