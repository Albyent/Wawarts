# Wawarts

Wawarts is a sleek, minimalist offline Android app for tracking expenses, multi-wallet & savings pocket balances, incoming & outgoing loans, payday payoff planning, and spending statistics. All data stays on-device in an Android Room SQLite database with full JSON backup/restore and CSV export.

## Key Features

- **Home Overview**: Instantly shows what's left to spend this month (capped by active spendable balances and optional monthly budget), how much you've spent, cash left after open loans, savings pocket summary, quick log buttons, top spending categories (tappable to drill into transactions), and privacy masking.
- **Wallets & Savings Pockets**: Track Cash, E-Wallets (GCash, Maya, etc.), Banks, Credit Cards, and dedicated Savings Pockets (such as multiple GoTyme Go Save pockets) with optional goal targets and one-tap transfers.
- **Loans & Payoff Plan**: Track both **I Owe** (lending platforms like SPayLater, SLoan, GLoan, Maya Credit, or friends) and **Owed to Me** (money lent to friends). Automatically aggregates all outgoing loans by platform and person against your expected monthly income so you know exactly how much to set aside and pay each one. Supports partial repayments and **Tracking only** mode.
- **Statistics**: Date-range selector (`This Month`, `Last Month`, `3 Months`, `This Year`, `All Time`), interactive animated spending bar chart (period bars + 6-month Spent vs Income trend), interactive category donut chart with tap-to-inspect slices, category budget limit bars, and wallet spending breakdown.
- **Activity**: Fast searchable and filterable transaction ledger grouped by day with daily net summaries.
- **Settings**: System / Light / Dark themes, 5 minimalist accent palettes, configurable currency (defaults to PHP `₱`), custom categories & monthly limits, full JSON backup/restore, and CSV export.

## Build

Requires JDK 17+ and Android SDK Platform 35.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```
