# Privacy Policy: Level Up IRL

_Last updated: 2027-01-01_

Level Up IRL is built to be private by design. **The app never sends the developer anything on its own.** There are no accounts, no ads,
no analytics and no tracking. Only one optional feature sends anything about you: lessons written by an AI provider that you
set up yourself. The developer gets something only if you choose to report such a lesson.

## What stays on your phone
Everything you enter: your character, birth year and sex (used only to compare your
fitness tests with people like you, to check the minimum age, to estimate calories and to show the body map that fits you), weight and height if you enter them, habits, activities,
workouts, recorded routes, equipment and things you have at home, test results, goals, rewards and lessons. It is stored only in the app's private storage on your device.

- **Android backup:** if you use Android's own device backup, the game database is
  included in it, under your Google account and Google's terms. App settings and API keys are not included.
- **Backup files:** when you export a backup, you choose where the file goes. It contains your whole character and history, also weight, height and
  workouts, but no API keys. Recorded routes are left out unless you switch them on in the settings.

## Weight, height and workouts
Weight and height are optional. The app uses them only to estimate the calories of your training. You can change or delete them at any time on the
Body page of the training hall. The questions about your health before the first workout are not saved. The app is not a medical device.

## Location
The app asks for your location only if you switch on GPS for a run, walk or ride. It is used only while that workout is running, also when the
screen is off, to measure distance and pace and to draw your route. Android shows a notification during that time. Routes stay on your phone and are
never sent anywhere. They can show where you live, so you can delete a single route or all of them, and keep the workout. Android's own backup
(above) includes them.

## When the app goes online
Only for these features. Your name, birth year, sex, weight, height, workouts and location are never sent.

| Feature | Sends | To |
|---|---|---|
| Check for updates (GitHub build) | A standard web request, no personal data | GitHub (api.github.com) |
| Opening the Coach tab (lesson list, at most once a day) or a library lesson | A standard web request, no personal data | GitHub (raw.githubusercontent.com) |
| Updates (Play build) | Handled by Google Play | Google |
| "Ask the coach for a lesson" (only if you add your own API key) | The skill you chose, your score for it, your optional note, whether the practice should be easy or challenging (the app decides this from how you handle tests and quests) and what you have for this skill: your training equipment for strength and dexterity, or your things at home (for example art supplies for creativity), including the ones you typed in yourself | The AI provider you picked (Anthropic, OpenAI or Google), under their terms |
| "Report this lesson" (only for AI lessons, and only when you tap "Send report") | The text of the lesson, the reason you picked, your optional note and the app version. The lesson can mention what you asked for and your level | The developer, through a private Google Form, under Google's terms |

Reports are used only to look into the problem you reported. "Test connection" in the AI settings sends only a short greeting with your key, nothing about you.

Your API key is encrypted on the device with the Android Keystore and is only sent to the
provider you chose.

## Notifications
Reminders and the workout timer are created on the device. No push server is involved.

## Children
The app is for players aged 13 and over. New players enter their date of birth. The app uses it to check the age, saves only the year, and keeps that on the phone.

## Contact
Questions: open an issue at https://github.com/wesely1996/level-up-irl/issues
