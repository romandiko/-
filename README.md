# PuhoVyk AI Assistant

Android assistant for the PuhoVyk store.

## MVP capabilities
- Chat with an OpenAI model using the Responses API.
- Voice dictation via the Android speech recognition service.
- Attach photos for visual analysis.
- Import the first worksheet of .xlsx files and read CSV/TXT files.
- Generate Markdown tables, aligned monospace Telegram tables, table images, and .xlsx workbooks.
- Send text, table images, and Excel files to a configured Telegram group after the owner presses a send button.
- Store OpenAI and Telegram credentials encrypted with an AES-GCM key protected by Android Keystore.

## Configuration
1. Install the APK.
2. Create an OpenAI API key in the OpenAI API platform. ChatGPT subscriptions do not automatically include API usage; API billing is separate.
3. Create or select a Telegram bot with BotFather and add it to the target group.
4. Enter the OpenAI API key, the current Telegram bot token, and the group chat ID in the app.
5. Save the connections.

The old bot token shown in screenshots should be revoked. Use a freshly generated token only.

## Privacy and security
- Keys are stored encrypted on the device; they are not committed to this repository.
- User prompts, attached images, and extracted spreadsheet text are sent to the configured OpenAI API for processing.
- Telegram content is sent only when the user presses one of the send buttons.
- This is an early MVP. Do not use it as the only record of business transactions or payroll calculations without checking the generated result.

## Build
GitHub Actions builds a debug APK on pushes to `main`. Download the artifact named `PuhoVyk-Telegram-debug` from the latest successful Actions run.
