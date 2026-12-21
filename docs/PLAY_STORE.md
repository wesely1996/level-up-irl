# Google Play release checklist

The `play` flavor is ready for Google Play: it uses Play's in-app update API instead of the
GitHub update check, and CI builds a signed **AAB** (`app-play-release.aab`) for every release.

## One-time setup (owner actions)
1. Create a Google Play Developer account.
2. Create the app with package name **`com.levelupirl.app`**. It can never change afterwards.
3. Enroll in **Play App Signing** and use the existing release key (the one in the
   `ANDROID_KEYSTORE_*` secrets) as the **upload key**.
4. Store listing (texts below), screenshots (`docs/screenshots/`, or real device
   captures), 512×512 icon, 1024×500 feature graphic.
5. **Privacy policy URL:** `https://github.com/wesely1996/level-up-irl/blob/main/docs/PRIVACY.md`
6. **Data safety form:** "No data collected", "No data shared". Optional network use
   (update checks, lesson downloads, user-supplied AI keys) carries no personal data, see PRIVACY.md.
7. **Content rating questionnaire:** no violence, no user-generated content shared with others,
   no ads. Expected rating: Everyone / PEGI 3.
8. **Target audience:** 13+ (self-improvement, fitness tests).
9. Upload the AAB from the GitHub release's workflow run (artifact `play-bundle`) to an
   internal testing track first.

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
> • A book nook to call home: dress your character, adopt a pet and furnish a room that grows with your level.
> • Coach and lessons: a wise owl suggests what to work on, with lessons on demand. Add your own AI key for lessons written just for you.
> • Training room: tick the equipment you have and get workouts that fit it, your level and your time.
> • Widgets: log activities and check off habits from your home screen.
> • Private: no account, no ads, no tracking. Everything stays on your phone.
