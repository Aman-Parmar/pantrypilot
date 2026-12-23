# Billing products — create exactly these in Play Console

App uses Play Billing Library 8.3.0. Product IDs are hardcoded in
`billing/BillingManager.kt`; prices display from Play at runtime.

| Product ID | Type | Price (US) | Notes |
|---|---|---|---|
| `pantrypilot_pro_monthly` | Subscription | $3.99 / month | Base plan `monthly`, auto-renewing |
| `pantrypilot_pro_annual` | Subscription | $19.99 / year | Base plan `annual`; add a **7-day free trial** offer for new subscribers |
| `pantrypilot_pro_lifetime` | One-time (in-app product) | $39.99 | Non-consumable; do not mark consumable |

Free vs Pro (enforced in-app, existing data never locked):
- Free: 1 shopping list, 50 pantry items, core expiry, reminders, widget,
  export/import (always free), price-compare calculator.
- Free: barcode scanning, 1 list, 50 items, expiry, reminders, widget, export.
- Pro: unlimited items/lists, auto-list, templates,
  recipes-lite, waste stats, Wear OS check-off/tile.
Restore purchases button is on the paywall; entitlement re-queried on every
app start and the offline cache is refreshed in both directions once Play
answers, so a lapsed/refunded subscription stops counting as Pro (covers
grace period / account hold state changes from Play).
