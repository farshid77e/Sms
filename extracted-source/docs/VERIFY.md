# SMS Nova 2.0.65 — Verification checklist

## Search
1. Search a contact name and confirm conversation results appear.
2. Search a phrase found in an older message and confirm message results appear at the same time as conversation results.
3. Search a phone number with Persian digits, Latin digits, spaces and country prefix.

## Spam and blocking
1. Receive a message classified by the AI model; verify the model event count increases once.
2. Receive messages from a blocked number and matching user keyword; verify their source counts.
3. Mark a conversation as spam manually; verify the manual action count.
4. Add a blocked number that already has a conversation; verify that conversation moves to Spam immediately.
5. Test the same number in local and international formats.
6. Trust a sender and restore a conversation; confirm future messages respect the whitelist/manual restore behavior.
7. Verify old records without evidence remain labelled unknown rather than being assigned a guessed source.

## Message status
1. In Personalization, inspect sending, sent, delivered and failed previews.
2. Send a multipart SMS and confirm it is marked sent only after all parts succeed.
3. Confirm delivery state changes only after delivery reports for all parts arrive.
4. Force a send failure and confirm the red error mark.
5. Verify the same indicator is used in both chat rendering paths.

## Backup / restore
1. Create a backup after normal database writes and confirm the ZIP contains `smsnova.db`.
2. Restore a backup from schema 11 and confirm Room migrates it to schema 12.
3. Confirm conversations, messages, spam rules and settings remain present after restore.

## Notifications
1. Verify avatar position in collapsed and expanded notification on Samsung One UI.
2. Verify tap, mark-read, quick-reply, copy-code and delete actions still work.

## History and paging
1. Open a conversation with more than 20 messages.
2. Scroll upward and confirm older pages load without a hard 20-message ceiling.
