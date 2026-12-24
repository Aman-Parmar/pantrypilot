# PantryLedger (repo: pantrypilot)

Expiry-first pantry, auto shopping list, barcode add, recipes-lite, waste log,
Wear OS list check-off. Fully on-device: no account, no server, no ads, and no
INTERNET permission (CI verifies the merged manifest). Display name is
PantryLedger because "Pantry Pilot" already exists on Google Play; repo and
package keep the working name
`com.singhsec.pantrypilot`.

- Phone: Kotlin + Compose Material 3, Room, DataStore, WorkManager, Glance
  widget, CameraX + ML Kit bundled barcode model, Play Billing 8.3.0.
  compile/target SDK 36, minSdk 26.
- Wear: Compose for Wear OS, use-first Tile, list-count complication,
  Data Layer sync (no server).
  target SDK 35, minSdk 30.
- Pro: $3.99/mo, $19.99/yr (7-day trial), $39.99 lifetime. Free = 1 list,
  50 pantry items, core expiry, reminders, widget, export/import always free.
  Existing data is never locked.
- Privacy: https://pantrypilot.singhsec.com/pantrypilot-privacy
  Support: https://pantrypilot.singhsec.com/pantrypilot-support (support@singhsec.com)
  Upload-ready HTML in `website/`.

Build proof is GitHub Actions CI (unit tests, lint, assembleDebug,
bundleRelease, merged-manifest INTERNET check, Roborazzi screenshots in
docs/screenshots/). Play submission pack: docs/play/ (listing, forms, billing).

## License

Proprietary. All rights reserved. See [LICENSE](LICENSE). No commercial use without written permission.
