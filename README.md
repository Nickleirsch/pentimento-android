# Pentimento

Pentimento is an Android notebook for poets. It keeps every draft of a poem, so you can see how a line changed, bring back a line you cut, and compare the versions side by side.

## Status

This project is discontinued. Development has moved to the web app at [pentimento-app.vercel.app](https://pentimento-app.vercel.app). This repository is kept for reference and is no longer maintained.

## Features

- **Library**: all of your poems in one place.
- **Editor**: write and revise a poem. The working draft is saved on the device.
- **Versions**: commit a version whenever you want a checkpoint. Restoring an old version never erases history.
- **Timeline**: see the history of a poem, version by version.
- **Compare**: put two versions next to each other and see what changed.
- **Graveyard**: lines you cut but did not lose. Short fragments are ignored.
- **Alternates**: look up synonyms, rhymes and related words for a word at the end of a line. This needs an internet connection. The Datamuse API will require an API key from early 2027.
- **Sound**: highlight the sound patterns in a poem, such as repeated vowels and consonants. The analysis is based on spelling, not pronunciation.
- **Read aloud**: hear a poem read back with the device's text-to-speech voice.
- **Export**: save a poem as plain text, Markdown, PDF, or Markdown with its full history.

Everything is stored on the device. The only network use is the word lookup in Alternates.

## Requirements

- Android 8.0 (API 26) or newer
- Android Studio (recent version) with the Android SDK, or the command line with JDK 17

## Building

Clone the repository, then build a debug APK:

```
./gradlew assembleDebug
```

On Windows, use `gradlew.bat assembleDebug`.

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Copy it to a phone and open it to install. You may need to allow installs from your file manager or browser first.

To run on a device or emulator from Android Studio, open the project folder and press Run.

## Tech stack

- Kotlin
- Jetpack Compose with Material 3
- Room for local storage
- Navigation Compose
- Kotlin coroutines
- Datamuse API for word lookups (requires an API key from early 2027)

## Project layout

```
app/src/main/java/com/nickleirsch/pentimento/
  data/      Room entities, DAOs, database and PoemRepository
  export/    Export to text, Markdown and PDF
  net/       Datamuse word lookups
  speech/    Read-aloud support
  text/      Diff, sound analysis
  ui/        Screens, view models, theme
```

`PoemRepository` is the single place where the app reads and writes poems.

## Notes

- `local.properties` holds your machine's Android SDK path. It is not committed and should not be.
- Generated output (`build/`, `.gradle/`, `.idea/`) is ignored by git. See `.gitignore`.

## License

Not yet chosen.
