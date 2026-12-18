# SMS Nova Architecture (2.0.65)

## Layers
- data/settings: AppSettings (single model), SettingsRepository (DataStore + migration).
- data/db: Room entities/DAOs, including conversation_state for per-chat overrides and spam_classification_events for persisted spam decisions.
- ui/theme: NovaTokens, NovaTheme, LocalNova (single source of tokens).
- ui/designsystem: NovaScaffold, NovaTopBar, NovaCard, NovaListRow, NovaMenu, NovaSheet, NovaDialog, NovaSwitchRow, NovaSliderRow, NovaSegmentedRow, NovaChoiceRow, NovaColorRow, NovaColorPickerSheet, NovaChip, NovaEmptyState.
- ui/chat: BubbleView (single bubble), ChatBackground (single wallpaper).
- text: NovaText (bidi/digits pipeline).
- bank: BankMessageParser (pure Kotlin).

## Rules
- One AppSettings model, one SettingsRepository, one NovaTheme.
- No composable reads DataStore directly; no hard-coded Color(0x / RoundedCornerShape / DropdownMenu / AlertDialog / ModalBottomSheet outside designsystem/theme.
- Settings persist via DataStore; per-chat overrides via conversation_state table.
- UI components come from ui/designsystem only.
