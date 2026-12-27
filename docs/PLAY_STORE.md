# Google Play release checklist

The `play` flavor uses Google Play's in-app update API instead of the GitHub update check, and CI builds a signed
**AAB** (`app-play-release.aab`) for every release. Google's rules below were checked on 2026-12-24; check them again before publishing.

## Still to do in the app

1. **Try the report button** before every Play release (step 7 of the next section). Google requires an in-app way to report offensive content in apps
   that generate content with AI ([policy][ai]). It is the warning triangle in the corner of AI lessons, since version 2.1.0.

The update button is finished ([Google's guide][updates]), but it can only be tried for real with two versions on a Play testing track.

## Report form for AI lessons (owner action)

Reports go to a private Google Form, because the app has no server. Only the form's owner can read them.

1. On [forms.google.com](https://forms.google.com), click **Blank form** and name it, for example "Level Up IRL reports".
2. Add four questions. Leave **Required** off at least for the note, which can be empty, and add no rules to the answers:

   | Question | Type |
   |---|---|
   | Reason | Short answer |
   | Note | Paragraph |
   | Lesson | Paragraph |
   | Version | Short answer |
3. In **Settings → Responses**, set **Collect email addresses** to **Do not collect** and keep **Limit to 1 response** off. The app sends no email address, so Google would refuse
   every report otherwise.
4. Click **Publish**. Under **Manage → General access**, choose anyone with the link.
5. Click **⋮ → Pre-fill form**. Type the answers `REASON`, `NOTE`, `LESSON` and `VERSION` into the matching questions. Click
   **Get link** and copy the link.
6. Put the link into `REPORT_FORM` in `app/build.gradle.kts` and release a new version. The app reads the form's address and fields from it.
7. Send a test report from the app and check that it arrives. In the form, **Responses → ⋮ → Get email notifications for new responses** sends an email for
   every report.

Google's help: [publishing and pre-filled links][forms], [responses][responses]. The app sends the answers to the form's own web address. Google doesn't
document that as an interface for apps, so repeat step 7 before every Play release.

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
     companies' servers. Declare fitness info (score, equipment) and other user-generated content (the note, things at home the player typed in) as collected, **optional**, for app
     functionality, encrypted in transit. Reports about AI lessons (the lesson text and a note) are user-generated content too.
   - It doesn't have to be declared as "shared", because the player starts it and expects it.
   - Without AI lessons in the Play build: no data collected, no data shared.
   - Weight, height, workouts, calories and GPS routes never leave the phone, so they don't have to be declared as collected.
7. **Health apps declaration:** required for every app; declare the fitness features ([details][health]). The store description has to say that
   the app isn't a medical device; the text below does.
   **Foreground service declaration** ([details][fgs]), each type with a description and a link to a short video:
   - `health`: "Workout timer: counts sets, rests and intervals and plays sounds while the phone is locked. Starts when the player taps Start and
     ends with the workout."
   - `location`: "Measures distance, pace and route of a run, walk or ride the player starts with GPS switched on. Ends with the workout."

   The app declares `HIGH_SAMPLING_RATE_SENSORS`, because Android wants one listed sensor permission for the `health` type. It reads no sensor
   through it. If the review objects, see [`WORKOUT_PLAN.md` §9](WORKOUT_PLAN.md#9-workout-player).
   **Location:** only while the app is used, never background location (`ACCESS_BACKGROUND_LOCATION` isn't in the app). Tracking goes on with the
   screen off, so the review may still ask about it. The video for `location` should show that the player starts it.
8. **Content rating questionnaire:** no violence, no user-generated content shared with others,
   no ads. Expected rating: Everyone / PEGI 3.
9. **Target audience:** 13 and over. The app enforces this for new characters.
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
> • A whole workout app inside: strength, calisthenics, cardio, HIIT, flexibility and balance, at home, at the gym or outdoors, for the
>   muscles, intensity and time you choose. With timers, spoken cues, weight suggestions, records, programs, statistics and GPS for runs.
> • Use what you have: tick your things at home, from watercolors to a guitar, and get ideas for what to do with them. A pen and a notebook are enough.
> • Calorie estimates, if you want them. They never earn coins, and there are no weight goals.
> • Widgets: log activities and check off habits from your home screen.
> • Private: no account, no ads, no tracking. Your progress stays on your phone.
>
> Level Up IRL is not a medical device and does not diagnose, treat, cure, or prevent any medical condition. Ask a doctor before you start training if you
> have a health problem.

[updates]: https://developer.android.com/guide/playcore/in-app-updates/kotlin-java
[ai]: https://support.google.com/googleplay/android-developer/answer/13985936
[forms]: https://support.google.com/docs/answer/2839588
[responses]: https://support.google.com/docs/answer/139706
[testers]: https://support.google.com/googleplay/android-developer/answer/14151465
[signing]: https://support.google.com/googleplay/android-developer/answer/9842756
[safety]: https://support.google.com/googleplay/android-developer/answer/10787469
[fgs]: https://support.google.com/googleplay/android-developer/answer/13392821
[health]: https://support.google.com/googleplay/android-developer/answer/14738291
