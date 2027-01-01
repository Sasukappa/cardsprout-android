# CardSprout

An Android app for learning words in another language. It teaches new words on cards, asks for them by multiple choice and typing, and repeats them at growing intervals. Everything runs on your phone, and the app has no internet permission.

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Home screen with today's points, the streak and three decks">
  <img src="docs/screenshots/teaching-card.png" width="200" alt="Card that teaches the Italian word strada, with a button to hear it">
  <img src="docs/screenshots/typing-review.png" width="200" alt="Typed answer with a small typo, marked as Almost">
</p>
<p>
  <img src="docs/screenshots/speed-review.png" width="200" alt="Speed review with a countdown, three lives and four options">
  <img src="docs/screenshots/decks.png" width="200" alt="Deck page with its words and the time of their next reviews">
  <img src="docs/screenshots/settings.png" width="200" alt="Settings with daily goal, theme and backup">
</p>

The screenshots use sample data.

- [Features](#features)
- [How to download & install on your phone](#how-to-download--install-on-your-phone)
- [Privacy & safety](#privacy--safety)
- [How it works](#how-it-works)
- [Limitations](#limitations)
- [Development](#development)
- [Attribution](#attribution)

## Features

- **Spaced repetition:** a word is learned after six right answers. It comes back after 4 hours, then at growing intervals of up to 180 days.
- **Multiple choice and typing:** pick the word from four options or type it yourself. A small typo counts as almost right, not as wrong.
- **Practice and speed review:** extra rounds that never change your review dates. Speed review gives you 6 seconds per word and three lives.
- **Your own decks:** add any words you like, in 27 languages. Italian and Spanish starter decks with 25 words each are included.
- **Pronunciation:** the offline voices on your phone read the words aloud. A button in each session mutes them.
- **Daily goal and streak:** aim for 150, 500, 1000 or 1500 points a day.
- **Export and import:** save your decks, progress and streak as a JSON file, and load it on any phone.
- **Animations and haptics:** cards slide, right answers pop, wrong ones shake, and each result comes with a short vibration.
- **Themes:** light, dark or the same as your phone.

## How to download & install on your phone

You need Android 8.0 or newer.

### Option A: install the APK directly

1. On your phone, open this repository's [**Releases**](https://github.com/Sasukappa/cardsprout-android/releases) page.
2. Under the latest release, tap the file ending in `.apk` to download it.
3. Tap the downloaded file. If Android asks, allow your browser to **install unknown apps**, then go back and tap **Install**.

Play Protect may warn you, because the app doesn't come from the Play Store. If you'd rather not trust a downloaded file, use Option B.

### Option B: build from source & install via USB

You need [JDK 21](https://adoptium.net/) and the Android SDK (platform 36) on your computer. The simplest way to get the SDK and `adb` is [Android Studio](https://developer.android.com/studio).

1. Download the code:

   ```bash
   git clone https://github.com/Sasukappa/cardsprout-android.git
   cd cardsprout-android
   ```

2. Tell Gradle where the SDK is, by setting `ANDROID_HOME` or creating a file named `local.properties` that contains:

   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```

3. Build the app. On Windows, use `gradlew.bat` instead of `./gradlew`.

   ```bash
   ./gradlew assembleDebug
   ```

4. On the phone, open **Settings > About phone > Software information** and tap **Build number** seven times. Then go to **Settings > Developer options** and turn on **USB debugging**. On some phones, Build number is directly under About phone.
5. Connect the phone with a USB cable and accept the prompt on its screen.
6. Install the app:

   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

If you see `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, the installed copy was built on another computer. Export a backup in its settings, uninstall it, install the new one and import the backup.

## Privacy & safety

- **100% offline.** The app has no internet permission, so it can't send anything anywhere. You can check this in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml).
- **No accounts, analytics, ads or trackers.**
- **No cloud backup.** Decks and progress stay in the app's private storage. Uninstalling the app deletes them, so export a backup first.
- **No access to your files.** Export and import use Android's file picker, so the app only sees the file you choose.

## How it works

### Review schedule

Every right answer grows a word by one level. At level 6 the word is learned, and [`WordProgress.kt`](app/src/main/kotlin/com/cardsprout/app/WordProgress.kt) plans its reviews: the first after 4 hours, the next ones after 1, 6, 12, 24, 48, 96 and 180 days. A mistake while learning adds a 12-hour step before the first full day.

| Answer in a review | What happens |
|---|---|
| Right | The word moves to the next longer interval |
| Almost right | It comes back in 4 hours, and its interval drops one step |
| Wrong | It comes back in 12 hours, and the intervals start over |

Any mistake in the very first review repeats the 4 hours instead.

[`LearningSession.kt`](app/src/main/kotlin/com/cardsprout/app/LearningSession.kt) picks the questions. A learning session takes up to five words and asks them in turns until each one reaches level 6. At levels 2 and 5 you type the word, at the others you pick it. Reviews mix both.

### Typed answers

[`AnswerScore.kt`](app/src/main/kotlin/com/cardsprout/app/AnswerScore.kt) ignores capital letters, extra spaces, text in brackets and punctuation other than apostrophes. If a word has several forms separated by a comma, semicolon or slash, each of them is accepted.

Typos are counted as Levenshtein distance: the number of letters you'd have to add, remove or replace. Each one lowers the score, more so in short answers, and starting with the right letter earns 0.1. A score of 1 is right, 0.5 or more is almost right, and anything lower is wrong. For example, `libo` for `libro` scores 0.77.

### Saving

[`AppStore.kt`](app/src/main/kotlin/com/cardsprout/app/AppStore.kt) keeps everything in one Jetpack DataStore file, with the decks as JSON. It saves after every answer, so you can leave a session at any time without losing progress.

### Pronunciation

[`Speaker.kt`](app/src/main/kotlin/com/cardsprout/app/Speaker.kt) uses Android's text-to-speech engine. If the default voice for a language needs the internet, it looks for one on the phone that doesn't. If there is none, the app stays silent and the card tells you where to add a voice.

### Backup files

[`Backup.kt`](app/src/main/kotlin/com/cardsprout/app/Backup.kt) merges an imported file into your data and never removes anything:

- Decks are matched by name and words by their text. Missing ones are added.
- If you already have a word, your translation stays and the progress that is further along is kept.
- The longer streak is kept, as long as it's still running.
- A file that isn't a valid backup is refused and changes nothing.

You can also write decks by hand. This is a complete file:

```json
{
  "decks": [
    {
      "name": "Kitchen",
      "language": "fr",
      "words": [
        { "word": "four", "translation": "oven" },
        { "word": "couteau", "translation": "knife" }
      ]
    }
  ]
}
```

`language` is a code such as `it`, `es` or `fr`.

## Limitations

- Questions go one way, from the translation to the word you're learning.
- There's no sync between phones, only export and import.
- The app itself is in English.

## Development

Run the tests and lint:

```bash
./gradlew testDebugUnitTest lintDebug
```

The Compose plugin version in [`build.gradle.kts`](build.gradle.kts) has to match the Kotlin version built into the Android Gradle plugin.

## Attribution

The headings use Noto Sans by The Noto Project Authors, under the SIL Open Font License 1.1. See [`licenses/NotoSans-OFL.txt`](licenses/NotoSans-OFL.txt).

## License

[MIT](LICENSE)
