# Google Play release checklist

The `play` flavor uses Google Play's in-app update API instead of the GitHub update check, and CI builds a signed
**AAB** (`app-play-release.aab`) for every release. Google's rules below were checked on 2026-12-24; check them again before publishing.

## Still to do in the app

1. **Finish the update button.** It starts a flexible update, but nothing installs it after the download. The app must check for a
   downloaded update and call `completeUpdate()` ([Google's guide][updates]). File: `app/src/play/.../update/UpdatePanel.kt`.
2. **AI lessons.** Google requires an in-app way to report offensive content in apps that generate content with AI ([policy][ai]). It doesn't
   say whether an optional feature with the player's own key counts. Either add a "Report this lesson" button or leave AI
   lessons out of the Play build.
3. **Say that scores are game approximations**, not medical or IQ measurements.
4. **Decide the youngest age.** Onboarding accepts players from 8 years on, but the target audience below is 13+.

## One-time setup (owner actions)

1. Create a Google Play Developer account. Personal accounts created after 13 November 2023 must first run a **closed test with at least 12
   testers for 14 days in a row** before an app can go public ([details][testers]). Plan a few weeks for this.
2. Create the app with package name **`com.levelupirl.app`**. It can never change afterwards.
3. Enroll in **Play App Signing** and choose to **use the existing release key** (the one in the `ANDROID_KEYSTORE_*` secrets) as the app
   signing key ([details][signing]). Then phones with the GitHub version can update from Play. With a key created by Google, players would have to
   export a backup, uninstall the app and start again.
4. Store listing (texts below), phone screenshots (single screens from `app/build/screenshots/` or from a real phone),
   512×512 icon, 1024×500 feature graphic.
5. **Privacy policy URL:** `https://github.com/wesely1996/level-up-irl/blob/main/docs/PRIVACY.md`
6. **Data safety form** ([definitions][safety]):
   - With AI lessons in the Play build, "No data collected" would be wrong. Google counts everything the app sends off the phone, also to other
     companies' servers. Declare fitness info (score, equipment) and other user-generated content (the note) as collected, **optional**, for app
     functionality, encrypted in transit.
   - It doesn't have to be declared as "shared", because the player starts it and expects it.
   - Without AI lessons in the Play build: no data collected, no data shared.
7. **Health apps declaration:** required for every app; declare the fitness features ([details][health]).
8. **Content rating questionnaire:** no violence, no user-generated content shared with others,
   no ads. Expected rating: Everyone / PEGI 3.
9. **Target audience:** 13+ (self-improvement, fitness tests).
10. Upload the AAB from the GitHub release's workflow run (artifact `play-bundle`, kept for 30 days) to an internal testing track first, then to the
    closed test.

## Store listing

**Title:** Level Up IRL: Life RPG

**Short description (80):** Turn real-life training into a cozy pixel RPG. Your stats mirror you.

**Full description:**
> Level Up IRL turns self-improvement into a cozy pixel-art role-playing game.
>
> • Real stats: take a quick check-up of push-ups, quizzes, puzzles and more. 100 is the average adult, and there's no limit.
> • Use it or lose it: train and your stats grow; skip training and they slowly fade.
> • Daily quests: pick weekly and monthly goals and get fair daily quests.
> • Habits and streaks: check off habits and keep your streaks alive.
> • Real rewards: price your own treats (a chocolate bar, an hour of gaming) and earn them with coins.
> • A book nook to call home: dress your character, adopt a pet and furnish your room. Levels unlock the best pieces.
> • Coach and lessons: a wise owl suggests what to work on, with lessons on demand. Add your own AI key for lessons written just for you.
> • Training room: tick the equipment you have and get workouts that fit it, your level and your time.
> • Widgets: log activities and check off habits from your home screen.
> • Private: no account, no ads, no tracking. Your progress stays on your phone.

[updates]: https://developer.android.com/guide/playcore/in-app-updates/kotlin-java
[ai]: https://support.google.com/googleplay/android-developer/answer/13985936
[testers]: https://support.google.com/googleplay/android-developer/answer/14151465
[signing]: https://support.google.com/googleplay/android-developer/answer/9842756
[safety]: https://support.google.com/googleplay/android-developer/answer/10787469
[health]: https://support.google.com/googleplay/android-developer/answer/14738291
