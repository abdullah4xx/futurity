# Contributing

This is a personal project, but issues and pull requests are read. Open an issue first for anything larger than a fix, so we agree on the shape before you spend time on it.

## Build and test

You need JDK 21 and the Android SDK (compile SDK 37, build tools 36).

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

The two Workers have offline tests that need nothing but Node 22:

```bash
cd worker && node --test test/crypto-vectors.test.mjs test/helpers.test.mjs test/web-crypto.test.mjs
cd worker-private && node --test test/paths.test.mjs
```

The smoke scripts in each worker need a running pair of Workers and an admin token, and are run by hand. CI runs the offline tests and the Android build on every push.

## What a change should look like

- **One change per commit**, with an imperative subject line that says what it does: `Open straight into the app when a session is already stored`. The body explains why, when the why is not obvious.
- **Both languages.** Every new piece of UI text goes into `AppStrings.kt` in English and Arabic. Arabic is not a translation pass at the end.
- **No secrets in the repository.** No keystore, no `.env`, no token, no password, no real letter. The release build reads its signing key from the environment.
- **Do not weaken the promise.** Nothing that puts a letter body, a title, a recipient name, a password or a message key in a log, an error message, an analytics event or a notification.
- **Tests for the parts that can be tested.** The crypto wire format has worked examples in `docs/backend-spec.md` and a test that checks them byte for byte; anything touching it needs the same treatment.

## Screenshots

The images in the README are taken from the real APK in a live emulator session, so they cannot drift from the app. If a change alters a screen, say so in the pull request and the images are re-taken before the next release.
