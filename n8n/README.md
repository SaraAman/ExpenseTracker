# Expense Tracker - n8n workflows and API contracts

Four importable n8n workflows in `workflows/`:

| File | Webhook path | Purpose | Used from |
|---|---|---|---|
| `A-ai-expense-parser.json` | `POST /webhook/expense-tracker/parse` | Turns "Lunch at Subway 12.50 yesterday" into title, amount, category and date | Add expense → *Quick add with AI* |
| `B-ai-spending-chat.json` | `POST /webhook/expense-tracker/chat` | Answers questions about your spending | Insights → *Ask AI* |
| `C-monthly-report-email.json` | `POST /webhook/expense-tracker/monthly-report` | Emails an HTML report for one month | Settings → *Monthly report* |
| `D-budget-alerts.json` | `POST /webhook/expense-tracker/budget-alert` | Emails you when a category reaches 80 % of its budget, and again when it goes over | Sent automatically after you save an expense |

All expense data stays in Room on the phone. The app sends n8n only what each call needs (pre-calculated totals and the most recent expenses), so there is no backend to run.

> Checked offline only: the JSON parses, every connection resolves, and each Code node was run in Node.js against sample inputs (validation, AI-output cleanup, HTML escaping, duplicate alerts). They have not been imported into a live n8n yet. Expect to re-select credentials on import. Built against the same n8n 1.x node versions as the Real Estate workflows (Basic LLM Chain 1.5, Ollama Chat Model 1, Webhook 2, Send Email 2.1). Test in this order: A, B, C, D.

## 1. Setup

**Environment variables** (on the n8n host/container). If your n8n blocks `$env` in nodes (`N8N_BLOCK_ENV_ACCESS_IN_NODE=true`, the default in newer versions), set it to `false` or replace the `$env.X` expressions with n8n Variables.

| Variable | Used for |
|---|---|
| `EXPENSE_FROM_EMAIL` | Sender address for reports and alerts (workflows C, D) |
| `EXPENSE_ALLOWED_EMAILS` | Optional but recommended: comma-separated list of addresses allowed to receive email, e.g. `you@gmail.com`. Without it, anyone who extracts the webhook key from the APK can make your n8n send email to any address. |

**Credentials** (create in n8n, then pick them in each workflow after import):

1. *Header Auth* "Expense Tracker Webhook Key": header name `X-Webhook-Key`, value a long random string (`openssl rand -hex 24`). Used by all four webhooks.
2. *Ollama* "Ollama account": base URL of your Ollama server (`http://localhost:11434`, or `http://host.docker.internal:11434` if n8n runs in Docker). The model is `qwen3:4b`, the same as Real Estate; run `ollama pull qwen3:4b` once. To use OpenAI, Anthropic or Gemini instead, swap the *Ollama Chat Model* node in A and B for that provider's chat model node.
3. *SMTP* "SMTP account": for Gmail use `smtp.gmail.com`, port 465, SSL on, and an App Password (not your normal password).

Then **activate** all four workflows. The app calls the production `/webhook/...` URLs, which only answer while a workflow is active.

## 2. Connect the app

Copy the lines from `local.properties.example` (repo root) into `local.properties`:

```properties
n8n.baseUrl=http://10.0.2.2:5678/
n8n.webhookKey=<the value of credential 1>
```

`10.0.2.2` is your Mac as seen from the Android emulator. On a real phone use your Mac's Wi-Fi IP address. Debug builds allow plain `http`; release builds need `https`.

Rebuild the app. Then in **Settings → Email automations**, enter your email, turn on *Budget alerts*, and try *This month*.

With `n8n.baseUrl` left empty the app still works: Quick add and Ask AI use a simple offline mock (no AI), and the email features are switched off.

## 3. Authentication model

Every call sends one header, `X-Webhook-Key: <shared key>`, which the Webhook node checks. There is no user sign-in (you chose webhook key only), so this suits a personal, single-user setup. The key ships inside the APK and can be extracted, so treat it as a speed bump and set `EXPENSE_ALLOWED_EMAILS`. If you later share one n8n instance between several users, add Firebase anonymous sign-in the way the Real Estate app does.

## 4. Response envelope (all webhooks)

```json
{ "success": true,  "data": { ... }, "error": null }
{ "success": false, "data": null,    "error": { "code": "VALIDATION_ERROR", "message": "..." } }
```

| HTTP | `error.code` | When |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Bad or missing fields (message lists them) |
| 403 | `FORBIDDEN` | Recipient not in `EXPENSE_ALLOWED_EMAILS` (C, D) |
| 502 | `AI_UNAVAILABLE`, `EMAIL_FAILED` | The model or SMTP failed; safe to retry |

A wrong `X-Webhook-Key` is rejected by n8n itself with 403 and a plain-text body. The app handles that and tells you to check `n8n.webhookKey`.

## 5. Contracts

### A. Parse: `POST /webhook/expense-tracker/parse`

```json
{ "text": "Lunch at Subway 12.50 yesterday", "categories": ["Food", "Transport", "Bills"], "today": "2026-12-03" }
```
Response `data`:
```json
{ "title": "Lunch at Subway", "amount": 12.5, "category": "Food", "date": "2026-12-02", "note": "" }
```
The model's answer is re-checked in n8n and again in the app: `amount` is null unless it is a positive number, `category` is null unless it exactly matches one you sent, and `date` is null if it is malformed or in the future. The app only fills the form; you still review it and press *Add expense*.

### B. Chat: `POST /webhook/expense-tracker/chat`

```json
{
  "message": "Where did my money go this month?",
  "history": [ { "role": "user", "text": "..." }, { "role": "assistant", "text": "..." } ],
  "summary": {
    "currency": "$", "today": "2026-12-03",
    "month": "December 2026", "monthTotal": 125.7,
    "lastMonth": "November 2026", "lastMonthTotal": 310.0,
    "categories": [ { "name": "Food", "spent": 42.5, "budget": 300 } ],
    "lastMonthCategories": [ ... ],
    "recentExpenses": [ { "date": "2026-12-02", "title": "Grocery run", "amount": 42.5, "category": "Food" } ]
  }
}
```
Response `data`: `{ "reply": "..." }`. Nothing is stored in n8n: the app keeps the conversation in memory, sends the last 10 turns, and sends a fresh summary with every question (this month and last month, plus up to 60 recent expenses). Totals are calculated in the app because small models are unreliable at arithmetic.

### C. Monthly report: `POST /webhook/expense-tracker/monthly-report`

```json
{
  "email": "you@example.com", "month": "2026-11", "monthLabel": "November 2026", "currency": "$",
  "total": 300, "previousTotal": 250, "expenseCount": 14,
  "categories": [ { "name": "Food", "emoji": "🍔", "spent": 320, "budget": 300 } ],
  "topExpenses": [ { "date": "2026-11-05", "title": "Dinner", "amount": 80, "category": "Food" } ]
}
```
Response `data`: `{ "status": "sent" }`. All values are HTML-escaped before going into the email.

### D. Budget alert: `POST /webhook/expense-tracker/budget-alert`

```json
{ "alertId": "2026-12:3:exceeded", "email": "you@example.com", "level": "exceeded",
  "category": "Food", "emoji": "🍔", "currency": "$", "monthLabel": "December 2026", "spent": 330, "budget": 300 }
```
`level` is `warning` (80 % or more) or `exceeded` (over 100 %). Response `data`: `{ "status": "sent" }` or `{ "status": "duplicate" }`.

How alerts are decided: after every save, the app checks this month's spending per category (categories with a budget of 0 are skipped). Each level is sent at most once per category per month, and no warning is sent after an over-budget alert. An alert is only marked as sent once n8n confirms, so a failed one is tried again after your next save. n8n also ignores a repeated `alertId` (kept in workflow static data, last 2000 entries; this only persists for active-workflow runs, not manual test runs).

## 6. Quick tests (replace host and key)

```bash
curl -X POST "$N8N/webhook/expense-tracker/parse" -H "X-Webhook-Key: $KEY" -H "Content-Type: application/json" \
  -d '{"text":"Uber to office 8.40 today","categories":["Food","Transport","Bills"],"today":"2026-12-03"}'

curl -X POST "$N8N/webhook/expense-tracker/budget-alert" -H "X-Webhook-Key: $KEY" -H "Content-Type: application/json" \
  -d '{"alertId":"test-1","email":"you@example.com","level":"warning","category":"Food","emoji":"🍔","currency":"$","monthLabel":"December 2026","spent":250,"budget":300}'
```
Use the `/webhook-test/...` URL while the workflow is open in the editor, and `/webhook/...` once it is active.

## 7. Known limits

- A local `qwen3:4b` can take a minute or more per answer on a laptop. Debug builds wait up to 400 s; release builds wait 60 s.
- The monthly report is sent when you tap the button, not automatically. A scheduled send would need the app to upload data on a schedule (WorkManager), since n8n has no copy of your expenses.
- Budget alerts are checked only when you save an expense, not when you change a category's budget.
- Alerts and reports go by email only. To use Telegram or Slack instead, replace the *Send Email* node in C or D.
