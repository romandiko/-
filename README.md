# PuhoVyk Telegram

A small Android utility for sending messages to a Telegram group through the official Telegram Bot API.

## What it does
- Checks a Telegram bot token with `getMe`.
- Finds the group chat ID from bot updates.
- Sends a text message with `sendMessage`.

## Build
GitHub Actions builds a debug APK on every push to `main`. Download the artifact named `PuhoVyk-Telegram-debug` from the Actions run.

## Important security notes
- Never commit a bot token to this repository.
- The app does not save the token; it stays only in the current screen while the app is open.
- If a token is exposed, revoke it with BotFather and create a new one.
- The app sends messages only when the user taps the Send button. It does not connect ChatGPT to Telegram automatically.
