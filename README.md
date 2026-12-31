# medium-blog-agent

A personal agent you drive from Telegram. Send a topic, and it researches authoritative sources, studies how
good Medium articles are written, drafts a story-first article with diagrams and Java + Python code,
fact-checks it, and sends you a Medium-style HTML preview. You review, ask for changes, and publish by hand.

It runs **locally on your machine**. There is no server to deploy and **no API key**: it calls the
[Claude Code](https://docs.claude.com/en/docs/claude-code) CLI in headless mode (`claude -p`) with your own logged-in Claude subscription.

## How it works

```
Telegram  ->  Spring Boot app (long polling, your chat id only)
                 -> claude -p : research (web search/fetch) -> style study -> draft -> fact-check
                 -> diagrams: SVG from Claude -> PNG via headless Chrome
                 -> article.html (Medium-like preview, diagrams embedded) + article.md  ->  Telegram
You: revise: ... (loop) -> final -> copy/paste into Medium and publish yourself
```

Publishing is manual on purpose: Medium no longer issues new API tokens.

## Requirements

- Java 17+ (the Maven wrapper `./mvnw` is included, so Maven is optional)
- [Claude Code CLI](https://docs.claude.com/en/docs/claude-code) installed and logged in (run `claude` once, interactively)
- Google Chrome, Brave, Edge or Chromium (macOS paths are auto-detected) to render diagrams to PNG
- A Telegram account

## Setup

1. Create a bot: talk to **@BotFather**, send `/newbot`, copy the token.
2. Send any message to your new bot, then open
   `https://api.telegram.org/bot<TOKEN>/getUpdates` and copy your chat id (`"chat":{"id":...}`).
3. Configure secrets (never commit them; `.env.local` is gitignored):
   ```bash
   cp .env.example .env.local
   # edit .env.local: TELEGRAM_BOT_TOKEN and TELEGRAM_OWNER_CHAT_ID
   ```
4. Run:
   ```bash
   ./mvnw spring-boot:run
   ```
   Keep it running (and the machine awake) while you use the bot. Telegram long polling needs no public URL.

Optional settings (`application.properties` or environment): `claude.command` (path to the CLI),
`claude.timeout-minutes` (default 25), `app.data-dir` (default `data`, where jobs are stored).

## Bot commands

| Command | What it does |
|---|---|
| `topic: consistent hashing` | Start a new article (takes roughly 10-20 minutes) |
| `note: <text or link>` | Add your own material; long text or links without a command are saved as notes too |
| `revise: <feedback>` | Revise the current draft |
| `preview` | Resend the HTML preview |
| `final` | Send the paste-ready HTML, Markdown and fallback diagram PNGs |
| `status`, `help` | Current job, command list |

## Publishing to Medium

Open `article.html` in a browser, select all, copy, and paste into the Medium editor. If a diagram does not
paste as an image, upload the matching PNG that the bot sent. Check code blocks, add tags, publish.

## Customising

- Article structure, code languages and link limits: `src/main/resources/prompts/house-style.txt`
- Research, style, draft, fact-check and revise prompts: `src/main/resources/prompts/`
- Preview look: CSS in `HtmlExporter`

## Notes and limits

- The fact-check pass reduces errors but does not guarantee correctness. Run the code and read the article before publishing.
- Each article makes several Claude calls and counts against your subscription's usage limits.
- Personal, single-user use only. The bot ignores every chat except `TELEGRAM_OWNER_CHAT_ID`.
- Generated jobs live in `data/` (gitignored). Design notes: [docs/DESIGN.md](docs/DESIGN.md).

## Tests

```bash
./mvnw test
```
