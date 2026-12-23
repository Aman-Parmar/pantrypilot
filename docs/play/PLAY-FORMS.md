# Play Console forms — PantryLedger (package com.singhsec.pantrypilot)

## Data Safety
- Does your app collect or share any of the required user data types? **No.**
  The app has no INTERNET permission, no account, no analytics/ads SDKs.
  All data (pantry items, lists, recipes, waste log, settings, optional item
  photos chosen by the user) is stored only on the device and in user-chosen
  export files. Camera frames for barcode scanning are processed on-device
  and never stored or transmitted.
- Is all user data encrypted in transit? **N/A — no data leaves the device.**
  Android cloud Auto Backup is explicitly excluded in backup rules
  (device-to-device transfer and user-chosen export files only).
  (Play Billing purchases are handled by Google Play itself.)
- Can users request data deletion? Data is on-device; uninstalling deletes it,
  and export files are under the user's control. Support: support@singhsec.com.

## Content rating (IARC questionnaire)
- Category: Utility / Food & Drink. No violence, sex, language, gambling,
  controlled substances, or user-generated content sharing. No ads.
- Expected rating: **Everyone**.

## Target audience
- Target age group: **18 and over** (household grocery management).
- Not directed at children; no Families programme enrolment.

## Permissions justification
- **CAMERA** — barcode scanning to add pantry items. Requested in-context only
  when the user taps Scan; frames processed on-device by ML Kit's bundled
  model; app fully usable without it (manual entry).
- **POST_NOTIFICATIONS** — expiry/low-stock reminders the user enables in
  Settings; requested in-context when reminders are turned on.
- No INTERNET, location, contacts, storage, or exact-alarm permission.
  Export/import uses the system file picker (SAF), so no storage permission.

## Ads / monetization declarations
- Contains ads: **No.** In-app purchases: **Yes** (subscription + one-time).
- Financial features: none. Health features: none (inventory/dates only).
