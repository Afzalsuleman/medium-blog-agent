# Design: medium-blog-agent

Stack: Spring Boot + Spring AI (Anthropic Claude), Java 17, Maven.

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
- `research`: search/fetch tools exposed to Claude via Spring AI tool calling.
- `style`: style-guide extraction.
- `draft`: writer + fact-checker, job state (one job per topic, persisted to disk).
- `render`: diagrams, Markdown to Medium-friendly output.

## Config (env only, never committed)
`ANTHROPIC_API_KEY`, `TELEGRAM_BOT_TOKEN`, `TELEGRAM_OWNER_CHAT_ID`, search provider key (TBD: Tavily or Brave).

## Notes
- Claude subscription does not include API access; an Anthropic API key (separate billing) is required.
- Copyright: style analysis only; never copy text from source articles.
