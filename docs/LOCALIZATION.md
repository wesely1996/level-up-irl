# Localization

The app is English-only for now, but ready for translations:

- **Per-app language (Android 13+):** `app/src/main/res/xml/locales_config.xml` lists the offered
  languages. Add a `<locale android:name="de" />` line per translation.
- **Resource filtering:** `androidResources.localeFilters` in `app/build.gradle.kts` keeps only
  shipped languages in the APK (library translations are dropped). Add the language there too.
- **Strings:** `res/values/strings.xml` holds only the app name and the widget descriptions. UI copy written in Compose
  is still inline. To translate, move a screen's text into `strings.xml`
  (`stringResource(R.string.x)` in Compose), then add `res/values-<lang>/strings.xml`.
  Move screen by screen; game content (activities, tests, quiz questions, exercises, equipment, cosmetics, badges,
  lessons) is data and would get its own translated files.
- **Text inside art:** the sign in `scenes/shop.png` says "Reward Shop"; other languages need their own
  picture (the screen reader text is separate).
- **Pixel font:** our edited Pixelify Sans (`tools/art/fix_font.py`) covers Latin scripts. Languages using other scripts need an
  additional OFL font with a fallback in `Theme.kt`.
