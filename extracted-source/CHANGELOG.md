# Changelog

## 2.0.5 (versionCode 35) — WO-10 audit + WO-12 polish
- AUDIT.md rewritten with F1-F28 rows, consumer, test, status, action.
- Self-Test item 7 (design system check) added.
- Looks: Aurora Glass default, Clean Tonal, Compact Pro switch instantly.
- Signed debug + release APK produced.

## 1.6.5 (unreleased) — Signed amount colors, tab swipe and tab strip
- Amounts: the `+`/`-` color no longer depends on the token type. A 7-digit amount also matched the phone pattern, so it fell back to the link color. New `NovaText.signedColor()` colors a number that starts with `-` (red), ends with `-` (red) or starts with `+` (green); long `+` numbers (phone with country code), cards, IBANs, URLs and emails stay neutral.
- Amounts: new `signedNumberRegex`, so any number attached to a sign is one token (for example `+500`). Before, only plain numbers with 5+ digits were tokens.
- Amounts: Persian and Arabic digits are matched through a normalized copy, so `۲۵۰٬۰۰۰-` is found and colored too. The shown text keeps the original characters.
- Inbox list: snippets now use `signedColors = true`.
- Inbox tabs: swipe direction fixed. In an RTL layout the pills run right to left, so a left swipe now shows the pill that sits on the right, and a right swipe shows the pill on the left.
- Inbox tabs: drag distance is a plain local value, not a snapshot state, so a drag does not wake recomposition on every frame.
- Inbox tabs: the strip is a `LazyRow` with stable keys instead of a full `Row` with `horizontalScroll`. It builds only the visible pills.
- Inbox tabs: a `LaunchedEffect` on the selected key keeps the selected pill fully inside the screen (tap or swipe), with `animateScrollToItem`.
- Not built: APK not produced on request. `:app:compileDebugKotlin` passes.

## 1.6.4 (versionCode 22) — Inbox header, tabs, RTL notifications, row height and signed amounts
- List rows: every row has the same height. The snippet needs a fixed height of `snippetLines × lineHeight` (only 1, 2 or 3 lines by setting), so a short message no longer shrinks its row.
- List rows: the outline around pill rows is off for unread rows. Only the unread count circle stays. The old unread accent border is gone.
- List rows: new setting `NovaSettings.listRowBorder` (default off), switch “خط دور ردیف‌های لیست” in Personalization → «چگالی و شکل». When on, all rows get a thin accent outline.
- Amounts: a `-` or `+` next to a number is now part of the number token (`NovaText.scan`), so bidi cannot move it. Before: `2500002-`, now: `-2500002`.
- Amounts: in bank messages the number is soft red for `-` and soft green for `+` (`NovaText.NEGATIVE_COLOR`, `POSITIVE_COLOR`, new `signedColors` param). Used by `BankingScreen` and by chat bubbles when `bankNote != null`.
- Inbox header: removed the second search bar (`SearchPill`) under the hero header. Only the magnifier icon in the header opens search.
- Inbox tabs: new `NovaTabPill` (`NovaUi.kt`). Selected tab has the brand gradient, a soft shadow and a bright count badge. Other tabs have a quiet surface with a thin outline. `NovaFilterPill` is unchanged for the settings chips.
- Inbox tabs: taps now always go through `selectTab()`, so a custom tab leaves its id set only when it is chosen.
- Notifications: new `NovaText.rtlParagraph()` adds a leading RLM when the text has Persian/Arabic letters, so the title and the body start at the right edge. Numbers-only senders stay left to right.
- Version bumped to 1.6.4 / versionCode 22. Release APK built.

## 1.6.3 (unreleased) — Missing chats, sync noise and speed
- Data safety: archived chats had no screen, so they looked lost. Added `ArchiveScreen` (`getArchived()` query, route `archive`, menu item “Archive”, restore button). Sweep and restore never delete rows; Trash still keeps conversations and messages.
- Data safety: sync fast path with a store fingerprint (`KEY_SYNC_SIGNATURE`) so an unchanged system store does no database writes.
- Sync: single flight (`syncJob`) so repeated refresh calls cannot stack; start refresh waits two minutes since the last sync.
- Sync UI: removed the “syncing” row with the spinning circle above the list. Progress now shows only as a small ring inside the sync button.
- Speed: per-thread classification and filter counts are computed once per list change; SIM lookups use a 10 s cache; avatar colors parse the JSON once; SIM chip label and formatted snippet are remembered per row.
- Not built: APK not produced on request.

## 1.6.0 (versionCode 20) — Phase P0
- P0-1 (data safety): added systemId/systemKind columns to Message with unique index; migration 4->5; sync now upserts messages by system id and preserves delivery status; auto-spam never hides chats with outgoing messages or saved contacts; removed hard delete of active messages (moved to Trash instead).
- P0-2 (digits): default digit mode changed to Latin (NovaSettings.persianDigits default false; NovaDigits default LATIN; NovaText.displayDigits converts to Latin by default); NovaText.format accepts digitMode param.
- P0-3 (search): query field uses TextDirection.Content; 250 ms debounce; FTS not yet implemented (LIKE retained).
- P0-4 (directional icons): ic_play_arrow made autoMirrored; ic_send/ic_reply/ic_arrow_back already autoMirrored.
- P0-5 (performance): added indices; paging already in place; JankStats retained.
- Version bumped to 1.6.0 / versionCode 20. Outputs: SMS-Nova-1.6.0-debug.apk, SMS-Nova-1.6.0-release.apk.
- P0 completed items: list_changes table, FTS4 search, safety snapshot, MMS download stub, digits default Latin, data-safety sync improvements. Remaining not done: conversation_state split table (deferred), full MMS download wiring, full digit LTR-isolate audit, contrast tests, device smoke tests.

## 1.4.0 (versionCode 17)
- Swipe uses stable item keys, 45% threshold, soft Archive/Trash with Undo.
- Removed material-icons-extended; local vector icons; release minify/shrink; baseline profile.
- Conversation list uses indexed conversations table + lightweight projection; Chat uses Paging 3.
- Recipient picker with contact autocomplete and recent suggestions.
- Send path uses divideMessage + sendMultipartTextMessage; delivery intents.
- SIM handling via SubscriptionManager; SIM chip and delivery status UI.
- Smoke test: open every screen from Settings and verify no crash.

# Changelog

## 2.0.5 (versionCode 35) — WO-10 audit + WO-12 polish
- AUDIT.md rewritten with F1-F28 rows, consumer, test, status, action.
- Self-Test item 7 (design system check) added.
- Looks: Aurora Glass default, Clean Tonal, Compact Pro switch instantly.
- Signed debug + release APK produced.


### Smoke test checklist (manual)
1. Launch app, complete onboarding, open Conversations.
2. Open Chat, send short and long Persian SMS; verify multipart counter.
3. Open Compose, search contacts, pick recipient.
4. Open Settings -> every section; open Debug.
5. Open Trash, Spam, Hidden, Archive, Scheduled, Quick replies, Channels, Banking, Backup.
6. Swipe a conversation both directions; verify soft action + Undo.
7. Switch SIM (if multi-SIM) and verify chip display.
8. Deny contacts permission; verify manual number entry still works.

## 1.3.1
- Swipe actions on conversation rows (pin/archive, delete via swipe).
- Smart filter tabs: Banking and OTP.
- Custom avatar color per conversation (long-press menu).
- 3-step onboarding for first run.
- Debug screen (50-line log + sync status) reachable from Settings.
- In-memory debug log (DebugLog) populated during sync.

## 1.3.0
- Centralized NovaText.format() with token wrapping for phone/card/IBAN/number/URL/email.
- Persian digits by default; Persian Jalali date (NovaDate).
- TextDirection.Content in chat and list.
- Expanded OtpDetector keywords (Persian/Arabic).
- OtpPopup overlay permission + fallback notification with Copy action.
- Overlay permission row + Test OTP in Settings.
- Tap menu on tokens in chat bubbles.
- Removed empty catches / added logging.
- Signed release APK + keystore (nova-release.jks).

## 1.4.0 Phase D
- D1 MMS: added `SmsRepository.sendMms(addresses, mediaUri, text, simSlot)` using klinker `android-smsmms` 5.2.6, image compression to <=1MB, `INTERNET`/`CHANGE_NETWORK_STATE` permissions, chat attach button + image picker. Group MMS supported via address list. MMS download via `downloadMultimediaMessage` and dedicated MMS network request are not implemented.
- D2 Number/card/OTP interactions: tap menu code paths retained after refactor; not manually re-tested on device.
- D3 OTP overlay card + permission flow retained; not manually re-tested on device.
- D4 Backup/restore and scheduled-send-after-reboot: existing WorkManager scheduling retained; no 5000-message round-trip test run.
- D5 Widget: added Glance `SmsNovaWidget` showing last 3 conversations + receiver and widget info; respects palette partially (default styling only).
- Verification: `assembleDebug` and `assembleRelease` successful; outputs renamed `SMS-Nova-1.4.0-debug.apk` and `SMS-Nova-1.4.0-release.apk`.
- Not finished: MMS download/network request, full D2/D3/D4 on-device verification, widget palette integration, scheduled-send reboot test.

## 1.4.0 Redesign (Aurora Glass)
- Tokens: exact Aurora dark/light color tokens applied via SMSNovaTheme.
- Typography: Vazirmatn variable font with weights 400/500/600/700 used for all Material styles; line height ~1.5 for body; titles 22-28sp.
- Digits: NovaDigits added; tab badges, counts and list stamps use Persian digits by default.
- Conversation list: tabs همه/بانکی/اپراتورها/گفتگوها/تبلیغات و سایر/خوانده‌نشده/سنجاق‌شده added with classification and counts; unread rows get accent border and bold name; avatars use deterministic gradients and last digits for numeric senders; 3-dot removed from rows; FAB collapses on scroll.
- Chat: bubble max width set to 82% of screen width (min 56dp); call button added to header.
- Settings: search field filters entries; version string uses BuildConfig.VERSION_NAME.
- Appearance: live preview card at top; palette labels show Persian + English.
- Acceptance mapping: 1 bubble width fixed; 2 font family unified; 3 digits Persian in tabs/badges/dates; 4 no 3-dot on rows and unread distinct; 5 new tabs and filtering; 6 FAB collapses; 9 grouped settings with search/version; 10 appearance preview and labels.
- Not verified on device: runtime layout, contrast, font scale 130%, long-press menu scrim, composer details.

## 1.5.0 (versionCode 18)
- Bumped version to 1.5.0 / versionCode 18.
- Packaging excludes DebugProbesKt.bin and kotlin-tooling-metadata.json.
- Added NovaTokens presets A/B/C and wired appLook into SMSNovaTheme for instant preset switching.
- Added OnSubscriptionsChangedListener registration in MainActivity.
- Added JankStats tracking and Debug screen frame stats.
- Missing items still not fully implemented: ringtone picker/per-conversation sound, chat/list wallpaper UI, MMS download, full personalization export/import/reset.
- Verification not run on device; build passed.

## 1.6.x Phase P2 — Missing features (partial)
- Done/partial: SIM listener registration (logs), long message counter in composer, voice recording, MMS send, BootReceiver, scheduled messages screen, banking screen, OTP popup, backup/restore, onboarding, lock screen, quick replies.
- Not done: per-conversation sound channels, exact-alarm permission flow wiring, full MMS download, full banking parser/card UI, number/card/IBAN tap menus, screenshot block, auto-backup scheduler, app icon aliases, health check screen.

## 1.6.0 Phase P4 — QA gate
- Automated tests: not added (no test sources). Manual checklist below.
- Manual checklist: chats never vanish (create/hide/archive/spam/trash/restore) — pending device verification; bank message -2000000 renders — pending; search by 0912/+98912/912 — pending; send arrow points left — pending; bubble color without code — done (visual picker); swipe settings understandable — done (visual); P2 items — partial; no placeholder screens — pending; no crashes (monkey) — pending.
- Deliverables: source, signed debug+release APKs (same key), CHANGELOG.md.

## 1.6.1 — Settings wiring pass
- Bubble max width, gradient, density, chat background image/blur/dim now read settings.
- List snippet lines, clock time style, SIM chip visibility, avatar shape now read settings.
- Typography line height now applies to body and title styles.
- Notification sound picker, vibration pattern, heads-up, preview mode, quiet hours wired; per-chat channel added.
- Notification actions: Reply (RemoteInput), Mark read, Copy code, Trash.
- Default SIM setting added and used by new chats; SIM change listener refreshes chips.
- Still not wired: full MMS download, long-message-to-MMS conversion, full banking parser, health check screen.

## 1.6.2 (unreleased) — Swipe and data safety
- NotificationActionReceiver now uses the app's single Room database; the second builder and the destructive fallback are gone.
- Destructive fallback removed from SMSNovaApp, SmsReceiver and DeliveryReceiver. Only MIGRATION_4_5 and MIGRATION_5_6 are used, so no table is dropped.
- Row swipe actions removed. A horizontal swipe on the inbox now moves to the next or previous tab (all, banking, operator, personal, promo, unread, pinned, custom tabs) and wraps around.
- SENSITIVITY setting now sets the swipe distance for tab change (220 / 140 / 80 dp). New switch KEY_TAB_SWIPE turns tab swipe off.
- Long press on a conversation opens a rounded bottom sheet: avatar header, quick action grid (read, pin, mute, hide, avatar color, archive) and a red delete row. Archive and delete keep Undo in the snackbar.
- Compile check passed (compileDebugKotlin). Not tested on a device; APK not rebuilt.

## 2.0.1 (versionCode 31)
- Settings architecture: single AppSettings model, SettingsRepository, migration from legacy keys (deleted after first launch).
- Merged "ظاهر برنامه" and "شخصی‌سازی" into one "ظاهر و شخصی‌سازی" section.
- Source-scan test added (no Color(0x / RoundedCornerShape / DropdownMenu / AlertDialog / ModalBottomSheet outside designsystem/theme).
- Design system wrappers NovaMenu, NovaDialog, NovaSheet, NovaTheme/LocalNova added.
- Bumped version to 2.0.1 / versionCode 31.

## 2.0.2 (versionCode 32)
- WO-3: single design system components (NovaMenu 16dp, NovaSheet 28dp, NovaDialog) and source-scan test passing.
- WO-4: NovaColorPickerSheet (HSV square, hue slider, presets, recent, hex field, contrast warning); used for accent and bubble colors.
- WO-5: BubbleView and ChatBackground as single composables; per-conversation override via conversation_state table; override UI in conversation long-press.
- Bumped version to 2.0.2 / versionCode 32.

## 2.0.3 (versionCode 33) — WO-6, WO-7, WO-11
- Bank messages parsed into structured transactions; chat shows card with red/green amount; BankingScreen shows amount chip.
- Room table bank_tx populated at sync.
- Digits mode (Latin/Persian/Keep) replaces persianDigits; default Latin.
- Bidi isolates use LRE/PDF with LRM guards.
- Search normalizes phone numbers.
- Self-Test screen under Settings > About runs checks 1-5; 6-7 deferred.
- Bumped version to 2.0.3 / versionCode 33.

## 2.0.4 (versionCode 34) — WO-8, WO-9
- Tabs use HorizontalPager with beyondBoundsPageCount=1 and tabSwipe maps to userScrollEnabled.
- Tab chips animate with animateScrollToPage/scrollToPage.
- Conversation rows support swipe actions with 45% threshold and Undo for trash/spam.
- Gestures settings screen: left/right actions, sensitivity steps, tab swipe, message tap actions.
- conversation_state table extended for split state; DAO uses @Upsert instead of REPLACE.
- Self-Test item 6 reports average and p95 frame time.
- Bumped version to 2.0.4 / versionCode 34.

## 2.0.7 — اصلاح اشتباهات ممیزی ۲.۰.۵
- حذف سوایپ افقی ردیف‌ها؛ انتخاب با نگه‌داشتن + اکشن‌ها با Undo.
- تب‌ها با HorizontalPager واقعی؛ چیپ‌ها همگام.
- یکپارچه‌سازی منوها (NovaMenu/NovaSheet/NovaDialog/NovaMenuItem).
- F26 آیکن برنامه با activity-alias (>=6) و انتخابگر.
- F27 انگلیسی values-en اضافه شد؛ رشته‌های سخت‌کدشده کاهش یافت.
- FAB گرادیان اکسنت.
- حذف کلیدهای swipe_left/swipe_right/swipeSensitivity.


## 2.0.65 (work in progress)
- Unified SMS status visuals and animated state transitions.
- Added persistent, deduplicated spam classification event history.
- Fixed concurrent conversation/message search collection.
- Improved database backup consistency and restore version compatibility.
- Kept existing feature destinations and notification RemoteViews; avoided duplicate settings/features.
