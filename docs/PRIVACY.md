# Privacy Policy: Level Up IRL

_Last updated: 2026-12-24_

Level Up IRL is built to be private by design. **The app never sends the developer anything on its own.** There are no accounts, no ads,
no analytics and no tracking. Only one optional feature sends anything about you: lessons written by an AI provider that you
set up yourself. The developer gets something only if you choose to report such a lesson.

## What stays on your phone
Everything you enter: your character, birth year and sex (used only to compare your
fitness tests with people like you, and to check the minimum age), habits, activities, workouts, equipment, test results, goals, rewards and
lessons. It is stored only in the app's private storage on your device.

- **Android backup:** if you use Android's own device backup, the game database is
  included in it, under your Google account and Google's terms. App settings and API keys are not included.
- **Backup files:** when you export a backup, you choose where the file goes. It contains your whole character and history, but no API keys.

## When the app goes online
Only for these features. Your name, birth year and sex are never sent.

| Feature | Sends | To |
|---|---|---|
| Check for updates (GitHub build) | A standard web request, no personal data | GitHub (api.github.com) |
| Opening the Coach tab (lesson list, at most once a day) or a library lesson | A standard web request, no personal data | GitHub (raw.githubusercontent.com) |
| Updates (Play build) | Handled by Google Play | Google |
| "Ask the coach for a lesson" (only if you add your own API key) | The skill you chose, your score for it, your optional note, whether the practice should be easy or challenging (the app decides this from how you handle tests and quests) and, for strength and dexterity lessons, the equipment you picked in the equipment room | The AI provider you picked (Anthropic, OpenAI or Google), under their terms |
| "Report this lesson" (only for AI lessons, and only when you tap "Send report") | The text of the lesson, the reason you picked, your optional note and the app version. The lesson can mention what you asked for and your level | The developer, through a private Google Form, under Google's terms |

Reports are used only to look into the problem you reported. "Test connection" in the AI settings sends only a short greeting with your key, nothing about you.

Your API key is encrypted on the device with the Android Keystore and is only sent to the
provider you chose.

## Notifications
Reminders are created on the device. No push server is involved.

## Children
The app is for players aged 13 and over. New players enter their date of birth. The app uses it to check the age, saves only the year, and keeps that on the phone.

## Contact
Questions: open an issue at https://github.com/wesely1996/level-up-irl/issues
