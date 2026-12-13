# AI Personal Finance Assistant (EECS 3311)

**Stage 2 report:** [stage2-report.pdf](https://github.com/dhruv4980/eecs3311-finance-assistant/blob/main/stage2-report.pdf) · **UML class diagrams:** [architecture (PNG)](https://github.com/dhruv4980/eecs3311-finance-assistant/blob/main/docs/uml/stage2-class-diagram-architecture.png) · [feature packages (PNG)](https://github.com/dhruv4980/eecs3311-finance-assistant/blob/main/docs/uml/stage2-class-diagram-feature-packages.png) · [UMLet files](https://github.com/dhruv4980/eecs3311-finance-assistant/tree/main/docs/uml)

A desktop finance assistant that imports bank/credit-card statements, categorizes spending
(your own rules first, then Claude for the rest), tracks monthly budgets with alerts, and
explains your finances in plain language. Deterministic code does every calculation; the LLM
decides what to look up and how to explain it.

The Stage 1 design report (PDFs, UML `.uxf` files and diagram PNGs) is in the repository root.
The Stage 2 report is `stage2-report.pdf`, and the updated Stage 2 class diagrams (UMLet `.uxf` and PNG) are in `docs/uml/`.

## Status

| Feature | Status |
|---|---|
| F01 Import CSV statements (TD, CIBC) | Implemented (GUI + CLI) |
| F02 Automatic categorization (rules + Claude) | Implemented (GUI + CLI) |
| F03 Manual category correction + rules | Implemented (GUI + CLI) |
| F04 Monthly budgets | Implemented (GUI + CLI) |
| F05 Budget alerts (80% / exceeded) | Implemented (GUI + CLI) |
| F06 Subscription detection + overlap advice | Implemented (GUI + CLI) |
| F07 Chat with the agent (tool use + memory) | Implemented (GUI + CLI) |
| F08 Savings goals | Implemented (GUI + CLI) |
| F09 Monthly report (unusual charges, AI summary) | Implemented (GUI + CLI) |
| F10 Report export (PDF, CSV, Markdown) | Implemented (GUI + CLI) |
| GUI (Swing) for all features | Implemented |

## Prerequisites

- Java 21 (JDK) - check with `java -version`
- Maven 3.9+ - check with `mvn -v`
- An Anthropic API key for the AI features (<https://console.anthropic.com>). Without a key the
  app still runs; AI steps report "AI unavailable" and transactions stay Uncategorized.

## Setup

```bash
git clone https://github.com/dhruv4980/eecs3311-finance-assistant.git
cd eecs3311-finance-assistant

# 1. Local configuration - .env is git-ignored, never commit it
cp .env.example .env          # Windows: copy .env.example .env
# 2. Open .env and replace YOUR_LOCAL_API_KEY_HERE with your key

# 3. Build and run the tests
mvn package
```

`mvn package` builds `target/finance-assistant.jar` (dependencies included) and runs the unit tests.

### Configuration (`.env`)

| Setting | Default | Meaning |
|---|---|---|
| `LLM_API_KEY` | - | Your Anthropic API key (required for AI features) |
| `LLM_MODEL` | `claude-haiku-5-5` | Claude model used |
| `LLM_TIMEOUT_SECONDS` | `30` | How long to wait for Claude before treating it as unavailable |
| `DB_PATH` | `data/finance-db.json` | Local database file |

Environment variables with the same names override `.env`.

## Running the GUI

```bash
java -jar target/finance-assistant.jar gui
```

The window has one tab per feature area: Import, Transactions (double-click a row to change its
category), Budgets, Subscriptions, Goals, Reports (generate + export) and Chat. Budget alerts appear
at the bottom of the window from any tab. AI calls run in the background, so the window stays usable.

## Running the CLI

```bash
java -jar target/finance-assistant.jar help         # one command
java -jar target/finance-assistant.jar              # interactive prompt (type 'exit' to quit)
```

### Example session (uses the sample statements in `sample-data/`)

```bash
# F01 + F02: preview, confirm, then auto-categorize
java -jar target/finance-assistant.jar import --bank TD --account Chequing --file sample-data/td-chequing-jul-sep-2026.csv
java -jar target/finance-assistant.jar import --bank CIBC --account Visa --file sample-data/cibc-visa-jul-sep-2026.csv --yes

# See transactions (with ids) and spending by category
java -jar target/finance-assistant.jar transactions --month 2026-09
java -jar target/finance-assistant.jar categories --month 2026-09

# F03: fix a category and save a rule for similar transactions
java -jar target/finance-assistant.jar recategorize --id <ID from the list> --category Subscriptions --similar
java -jar target/finance-assistant.jar rules

# F04 + F05: budgets and alerts
java -jar target/finance-assistant.jar budget set --month 2026-09 --category Dining --amount 150
java -jar target/finance-assistant.jar budget status --month 2026-09

# If Claude was unavailable during an import, retry the AI step later
java -jar target/finance-assistant.jar categorize

# F06: recurring charges, price increases and overlapping services
java -jar target/finance-assistant.jar subscriptions
java -jar target/finance-assistant.jar subscriptions not --id <ID>      # hide a false positive

# F07: ask the agent (it looks up your data with tools, then answers)
java -jar target/finance-assistant.jar ask "Where did most of my money go in September?"
java -jar target/finance-assistant.jar chat                             # back-and-forth conversation

# F08: savings goals
java -jar target/finance-assistant.jar goals create --name "New laptop" --target 1500 --deadline 2027-04-30
java -jar target/finance-assistant.jar goals contribute --id <ID> --amount 200
java -jar target/finance-assistant.jar goals status --id <ID>

# F09: monthly report - totals, change vs last month, budgets, unusual charges, AI summary
java -jar target/finance-assistant.jar report --month 2026-09

# F10: export a report (types: monthly, transactions, budget; formats: pdf, csv, md)
java -jar target/finance-assistant.jar export --type monthly --month 2026-09 --format pdf --path reports/
```

Demo files used in the videos: `sample-data/cibc-demo-subscriptions.csv` (CIBC, known subscriptions,
a Netflix price increase and overlapping music services) and `sample-data/td-demo-income.csv`
(TD, Jul-Oct 2026 with paycheques and one unusual Best Buy charge in October).

Error cases to try: `sample-data/notes.txt` (not a CSV), `sample-data/empty.csv` (empty file),
`sample-data/td-with-errors.csv` (invalid rows and a repeated row), `--bank RBC` (unsupported bank),
a zero or negative budget amount, a goal with a target of 0, contributing to a completed goal,
a report for a month with no transactions, exporting to a folder that does not exist or over an existing file.

Use `--db <file>` with any command to work on a separate database (handy for demos).

## Stage 3: KUMA evaluation

The KUMA template runs the finance assistant as a persistent JSON-lines session. Build the app,
copy its executable JAR into `kuma/`, and build the evaluation image from that folder. These
PowerShell commands use secure prompts for credentials; do not paste API keys into this file or
into commands saved in shell history.

From the repository root, build and package the project, copy the JAR, then enter the KUMA folder:

```powershell
mvn package
Copy-Item target/finance-assistant.jar kuma/my-agent.jar -Force
Push-Location kuma
docker build -t java-agent-eval:course .
```

Run a local preflight with a sample question. Set `PREFLIGHT_INPUTS` to a JSON array of questions
supported by the assistant. The mounted `results/` folder receives the local run output.

```powershell
$llmSecure = Read-Host 'LLM API key' -AsSecureString
$env:LLM_API_KEY = [System.Net.NetworkCredential]::new('', $llmSecure).Password
$env:PREFLIGHT_INPUTS = '["How much did I spend in August 2026?"]'
New-Item -ItemType Directory -Path results -Force | Out-Null
docker run --rm -e LLM_API_KEY -e PREFLIGHT_INPUTS --mount "type=bind,source=$((Get-Location).Path)\results,target=/results" java-agent-eval:course python preflight.py
```

For the official KUMA evaluation, provide both credentials, set the step limit, and keep the results
mounted so the Case and Judge report are saved on the host. Official evaluation uses KUMA credits.

```powershell
$kumaSecure = Read-Host 'KUMA API key' -AsSecureString
$env:KUMA_API_KEY = [System.Net.NetworkCredential]::new('', $kumaSecure).Password
$env:KUMA_MAX_STEPS = '3'
docker run --rm -e KUMA_API_KEY -e LLM_API_KEY -e KUMA_MAX_STEPS --mount "type=bind,source=$((Get-Location).Path)\results,target=/results" java-agent-eval:course
Remove-Item Env:KUMA_API_KEY
Remove-Item Env:LLM_API_KEY
Remove-Item Env:KUMA_MAX_STEPS
Remove-Item Env:PREFLIGHT_INPUTS
Pop-Location
```

## Project structure

```
src/main/java/com/financeassistant/
  config/          Config - reads .env / environment settings
  model/           Transaction, Account, Category, CategoryRule, Budget, AlertRecord
  db/              DatabaseManager (Singleton) - JSON-file database
  importer/        ImportService, ParserFactory (Factory), StatementParser, CsvParser, TDParser, CIBCParser
  llm/             LLMClient (Target), ClaudeClient (Adapter), AnthropicApi (Adaptee)
  categorization/  CategorizationService - rules first, then Claude
  budget/          BudgetService (Observer subject), AlertObserver, CliAlertPrinter
  subscription/    SubscriptionService - recurring-charge detection, AI service labels, overlaps
  goal/            GoalService, Goal (State context), GoalState, InProgressState, CompletedState
  report/          ReportService - monthly figures, unusual-charge detection, AI or template summary
  export/          ExportService, ReportExporter (Strategy): PdfExporter, CsvExporter, MarkdownExporter
  agent/           FinanceAgent (tool loop), Tool + SpendingTool, TransactionSearchTool, BudgetTool,
                   SubscriptionTool, GoalTool, UnusualTransactionsTool, ConversationMemory
  controller/      AgentController (Facade used by both CLI and GUI)
  cli/             CLI
  gui/             GUI (main window), one panel per tab, GuiAlertPanel (Observer)
src/test/java/     JUnit tests (no network; Claude is replaced by a fake)
sample-data/       Safe, made-up statements for demos and tests
```

## Design patterns

| Pattern | Where | Problem solved |
|---|---|---|
| Singleton | `db/DatabaseManager` | One shared database for all services |
| Factory | `importer/ParserFactory` | Pick the right bank parser without `ImportService` knowing them |
| Adapter | `llm/ClaudeClient` | Hide Anthropic's API format behind `generate(prompt)` |
| Observer | `budget/BudgetService` + `AlertObserver` | Send alerts to GUI and console without coupling |
| Facade | `controller/AgentController` | One entry point shared by CLI and GUI |
| State | `goal/Goal` + `InProgressState` / `CompletedState` | A goal behaves differently once completed |
| Strategy | `export/ReportExporter` + `PdfExporter` / `CsvExporter` / `MarkdownExporter` | Pick the file format at run time; add formats without touching the export workflow |

## Security

Real API keys live only in `.env`, which `.gitignore` excludes. `.env.example` contains a
placeholder only. If a key is ever pushed by mistake, revoke it in the Anthropic console immediately.
