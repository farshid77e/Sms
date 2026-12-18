# SMS Nova

Offline SMS/MMS messenger. Default SMS app. MVVM + Room + Compose Material 3.

## Implemented
- SMS send/receive, multipart grouping, system inbox sync and Paging history
- Conversation list with contacts, unread badges, pin/mute/archive/hide/trash and multi-select actions
- Chat bubbles, composer, reactions, dual-SIM support and delivery reports
- OTP detection, quick copy and notification actions
- Hybrid Persian spam filter (manual blocked numbers, whitelist, user keywords, built-in rules and on-device linear model)
- Spam dashboard with blocked-number, keyword and trusted-sender management
- Persistent spam classification event ledger (database schema v12)
- Search across conversations and message bodies
- Backup/restore of the Room database
- App lock, hidden conversations, scheduled messages, quick replies and channels
- Banking classification and transaction parsing
- Personalization: themes, palettes, bubbles, wallpapers, fonts, digits, list density and notification settings
- Home screen widget, Jalali date converter and multilingual resources

## Known limitations / device verification
- SMS delivery reports depend on carrier and destination support; SMS read receipts are not assumed.
- MMS behavior depends on carrier/APN and still requires device-level verification.
- Notification RemoteViews need testing across Android versions and OEM skins.
- Some localization resources may be incomplete.
- Release signing requires the external keystore and CI secrets; they are not included in the source archive.

## Build
See prompt build commands. minSdk 24, targetSdk 35, compileSdk 35. Current work version: 2.0.65 (versionCode 99).
## Persian smart spam filtering

This source includes a hybrid, on-device Persian spam filter. It preserves the existing blocked-number, whitelist, and user-keyword controls and adds the compact linear model in `app/src/main/assets/`. The same decision engine is used for incoming SMS delivery and inbox synchronization. See `SPAM_MODEL_NOTES.md` for model provenance, validation metrics, compatibility details, and limitations.


## Spam engine diagnostics
Open **Settings → Debug** to inspect whether the bundled linear model was loaded, verify its SHA-256 and vocabulary metadata, view the configured threshold and real SMS model-evaluation count, and run a model-only test against sample text. Manual tests are counted separately from real SMS evaluations. Counters are in-memory and reset when the app process restarts. Model loading and test scoring run off the main thread.

## Current maintenance pass (2.0.65)
See `AUDIT.md` for the inventory of existing features and exact changes. Existing search, backup/restore, app lock, multi-select, archive/trash/hidden and personalization features were improved rather than duplicated.
