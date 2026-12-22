# Futurity

**Seal a letter or a voice note today. It opens on the day you chose.**

[العربية](#العربية) · [Install](#install) · [What it is](#what-it-is) · [What it does](#what-it-does) · [Build from source](#build-from-source) · [The backend](#the-backend) · [How the letters stay private](#how-the-letters-stay-private) · [Repository layout](#repository-layout)

[![Android CI](https://github.com/abdullah4xx/futurity/actions/workflows/futurity-android-owner-ui.yml/badge.svg)](https://github.com/abdullah4xx/futurity/actions/workflows/futurity-android-owner-ui.yml)
[![Backend CI](https://github.com/abdullah4xx/futurity/actions/workflows/backend.yml/badge.svg)](https://github.com/abdullah4xx/futurity/actions/workflows/backend.yml)
[![License](https://img.shields.io/badge/license-MIT-EDEDED?labelColor=0A0A0B)](LICENSE)

<p align="center">
  <img src="docs/screenshots/onboarding-1.png" width="24%" alt="First launch">
  <img src="docs/screenshots/onboarding-2.png" width="24%" alt="Sync and backup">
  <img src="docs/screenshots/onboarding-3.png" width="24%" alt="Appearance">
  <img src="docs/screenshots/sign-in.png" width="24%" alt="Sign in">
</p>

## What it is

Futurity is a time capsule for your own words. You write a letter or record a voice note, pick the day it should arrive, and seal it. Until that day it sits in your vault as ciphertext; on the day it becomes readable in the app, and if you have linked Telegram you get a nudge that a capsule is due, never what is inside it.

Three pieces share one backend: an Android app in Kotlin and Jetpack Compose, a web page that is the same vault in a browser, and two Cloudflare Workers that hold identity and ciphertext. The key that opens a letter is derived from the account password on the device and never leaves it, so neither the Workers nor the private repository can read anything you sealed.

Accounts are invite-only. Signup happens on the web page with an invite code the owner issues; the app signs in to the account you made there. There is no sign-up screen in the app on purpose, and no password reset path: a forgotten password means the letters cannot be opened by anyone, which is the same promise that keeps them private.

## What it does

**Write**
- A letter with a title and a body, or a voice note recorded in the app, up to ten megabytes.
- Both are written into the same list, and either can be saved as a draft and finished later.

**Seal**
- A delivery date and time, in the future, and nothing else is needed. `Seal & schedule` encrypts the letter on the device before it goes anywhere.
- Text and audio are encrypted with AES-256-GCM under a per-account message key, bound to the account and the message id, so a ciphertext moved to another account or another letter will not open.

**The vault**
- Sealed capsules wait in the vault with the date they open. The home screen counts them: *three capsules awaiting their moment*.
- A capsule can be deleted before it is due, and a delete travels to the server as a tombstone, so it does not come back from another device.
- Delivered capsules move to the opened side of the vault, where they can be read and the voice notes played. Audio is fetched and decrypted only when it is opened.

**Delivery**
- A cron on the private worker runs every minute and delivers what is due, then queues a content-free nudge. The nudge says a capsule is due and nothing more; the letter itself never travels through a channel that would see it in plaintext.
- Opening a capsule in the app is what makes it readable, on any device signed in to the account.

**The account**
- Sign in once and stay in: the session and the device-wrapped key are restored on a cold start, so the app opens straight into the vault and the letters still decrypt.
- Settings holds the account, appearance and motion, the delivery channels, and app updates. The vault can require the device lock or a fingerprint before it opens.
- The app updates itself from this repository's releases, and refuses any APK not signed with the same key as the installed app.

**Look**
- One matte-black and gold design language, a sunburst mark, an opening splash that respects the system motion setting, and Arabic and English strings throughout.

## Install

**Android.** Download the newest APK from [Releases](https://github.com/abdullah4xx/futurity/releases). It installs beside any older preview build (`com.futurity.app`), requires Android 7.0 or newer, and needs no Google services.

**Web.** [futurity.abdullah684u.workers.dev](https://futurity.abdullah684u.workers.dev) is the vault in a browser: sign up with an invite code, then read, write and manage the same letters from a desktop.

## Build from source

You need JDK 21 and the Android SDK (compile SDK 37, build tools 36).

```bash
git clone https://github.com/abdullah4xx/futurity.git
cd futurity

./gradlew :app:assembleDebug        # installable debug APK
./gradlew :app:testDebugUnitTest    # the unit tests
```

The release build reads its signing key from the environment, so nothing secret is in the repository:

```bash
KEYSTORE_PATH=/path/to/upload.jks STORE_PASSWORD=... KEY_PASSWORD=... ./gradlew :app:assembleRelease
```

## The backend

Two Workers on Cloudflare's free plan, two D1 databases, and one private repository that holds the ciphertext.

| | Public worker | Private worker |
| --- | --- | --- |
| Code | `worker/` | `worker-private/` |
| Holds | accounts, invite codes, sessions, settings, the locked key envelope | the letter index, repository writes, the delivery clock, Telegram |
| Sees a letter | never | its owner, type, dates, size and ciphertext |
| Trusts | its own session tokens | a token it verifies with the public worker, never a user id from a body |

The public worker serves the web vault and its API from one origin, and the page calls `/letters/*` on that origin so the browser never needs CORS. The private worker is bound to it and asks it whose token it holds before it does anything.

```bash
cd worker && npm install
npx wrangler d1 migrations apply futureme-db --remote
npx wrangler secret put PASS_PEPPER      # and ADMIN_TOKEN
npx wrangler deploy
```

`worker/README.md` is the full operating manual: every endpoint, both schemas, the delivery tick, the Telegram link flow, the backup and rotation commands, and the exact walkthrough that was run against the deployed pair.

**Status.** Both workers are deployed and answering, both databases are migrated, and the identity half is live: the app signs in against the real deployment and the web page creates real accounts. Two secrets are still missing on the private worker, so storing a sealed letter and sending a nudge are the two things not switched on yet: `GITHUB_TOKEN` (the deployed private worker answers `500 storage_misconfigured` until it is set) and `TELEGRAM_BOT_TOKEN` (the webhook is not registered, so no nudge has been sent). Each is one `wrangler secret put` and a deploy.

## How the letters stay private

- **On the device.** The password is never stored. A message key (MEK) is derived from it with Argon2id, and the MEK is what encrypts letters; the session token and the device-wrapped MEK live in `EncryptedSharedPreferences`, the MEK can be wrapped by the Android Keystore, and ciphertext sits in Room.
- **On the server.** The account's envelope is the MEK wrapped with a key derived from the password, and the server stores it without ever being able to open it. The password itself is checked with PBKDF2-SHA-256 over a per-account salt and a server pepper.
- **In the content store.** One folder per account, one file per message, in a private repository the Workers write to with a token scoped to that repository alone. The Workers hold ciphertext they cannot open, and the D1 index holds only what the system needs to deliver: owner, type, dates, flags and the blob that holds the ciphertext.
- **What the server can see about a letter:** its owner, whether it is text or voice, when it was created, when it is due, whether it was delivered or deleted, its ciphertext size, and a voice note's duration. Not a title, a body, a recipient name, or a byte of audio.

## Repository layout

```
futurity/
├── app/                      the Android app (Kotlin, Jetpack Compose)
│   └── src/main/java/com/example/
│       ├── core/             crypto wire format, audio recording, updates, localisation
│       ├── data/             models, the API client, Room, the repositories, the outbox
│       └── ui/               screens, components, theme, state
├── worker/                   public worker: identity, settings, the web vault page
├── worker-private/           private worker: letters, voice, sync, delivery, Telegram
├── docs/
│   ├── backend-spec.md       the backend build spec: schema, wire format, walkthrough
│   └── screenshots/          the images in this README
└── .github/workflows/        CI: the APKs, the Android tests, the backend tests
```

## Tests

The Android app has unit tests for the crypto wire format, the repository, the update manager and the screens, and they run in CI on every push together with a debug and release build. The two Workers have offline tests for the crypto vectors, the pure helpers and the path and message-file rules, and those run in the same workflow; their end-to-end smoke scripts need a running pair of Workers and an admin token, and are run by hand:

```bash
ADMIN_TOKEN=... node worker/test/smoke.mjs
```

## License

[MIT](LICENSE).

---

## العربية

**فوتشوريتي: رسالة تختمها اليوم وتفتحها في اليوم الذي تختاره أنت.**

فوتشوريتي تطبيق أندرويد وصفحة ويب لكتابة رسائل ورسائل صوتية إلى نفسك في المستقبل. تكتب الرسالة أو تسجّل صوتك، وتختار اليوم الذي تريد أن تصل فيه، ثم تختمها. تبقى في خزنتك مشفّرة حتى ذلك اليوم، ثم تصبح مقروءة في التطبيق. وإن ربطت تيليجرام وصلك تنبيه يقول إن رسالة موعدها حان، من غير أن يحمل التنبيه كلمة واحدة من الرسالة.

المشروع ثلاثة أجزاء تشترك في خادم واحد: تطبيق أندرويد بـKotlin وJetpack Compose، وصفحة ويب هي الخزنة نفسها في المتصفح، وعاملان على Cloudflare يحفظان الحسابات والنص المشفّر. المفتاح الذي يفتح الرسائل يُشتق من كلمة المرور على الجهاز ولا يغادره، فلا العاملان ولا المستودع الخاص يستطيع قراءة ما ختمته.

إنشاء الحساب بدعوة فقط: التسجيل يجري في صفحة الويب بكود دعوة يصدره صاحب المشروع، والتطبيق يسجّل الدخول إلى الحساب الذي أنشأته هناك. لا توجد شاشة تسجيل في التطبيق، ولا يوجد استرجاع لكلمة المرور: من ينساها لا يستطيع فتح رسائله، وهي نفس الضمانة التي تحفظ خصوصيتها.

### ماذا يفعل

- **الكتابة.** رسالة بعنوان ونص، أو رسالة صوتية تسجّلها داخل التطبيق. والاثنتان في القائمة نفسها، ويمكن حفظ أي منهما كمسودة وإكمالها لاحقًا.
- **الختم.** تختار تاريخ التسليم ووقته في المستقبل، ثم تختم. يُشفَّر النص أو الصوت على الجهاز بـAES-256-GCM قبل أن يخرج منه.
- **الخزنة.** الرسائل المختومة تنتظر في الخزنة مع تاريخ فتحها، والشاشة الرئيسية تعدّها. ويمكن حذف رسالة قبل موعدها، والحذف يصل إلى الخادم فلا تعود من جهاز آخر. والرسائل التي حان موعدها تنتقل إلى جانب الرسائل المفتوحة لتُقرأ ويُسمع صوتها.
- **التسليم.** مهمة دورية على العامل الخاص تعمل كل دقيقة وتسلّم ما حان موعده، ثم تضع تنبيهًا لا يحمل مضمونًا. الرسالة نفسها لا تمرّ في أي قناة تراها بنصّها.
- **الحساب.** تسجّل الدخول مرة واحدة وتبقى داخل التطبيق: الجلسة والمفتاح المغلف على الجهاز يُستعادان عند إعادة التشغيل، فتُفتح الخزنة مباشرة وتُفكّ الرسائل. والإعدادات تضم الحساب والمظهر والحركة وقنوات التسليم وتحديثات التطبيق، ويمكن أن تطلب الخزنة قفل الجهاز أو بصمة الإصبع قبل فتحها.
- **الشكل.** لغة تصميم واحدة بالأسود المطفي والذهبي، وعلامة شمسية، وشاشة افتتاح تحترم إعداد الحركة في النظام، ونصوص عربية وإنجليزية.

### التثبيت

**أندرويد:** نزّل أحدث نسخة من [الإصدارات](https://github.com/abdullah4xx/futurity/releases). تحتاج أندرويد 7.0 أو أحدث، وتُثبَّت بجانب أي نسخة تجريبية أقدم.

**الويب:** [futurity.abdullah684u.workers.dev](https://futurity.abdullah684u.workers.dev) هي الخزنة في المتصفح: أنشئ حسابك بكود دعوة، ثم اكتب رسائلك وأدرها من الحاسوب.

### البناء من المصدر

تحتاج JDK 21 وحزمة تطوير أندرويد (compile SDK 37، build tools 36).

```bash
git clone https://github.com/abdullah4xx/futurity.git
cd futurity

./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

بناء الإصدار يقرأ مفتاح التوقيع من متغيرات البيئة، فلا شيء سري داخل المستودع:

```bash
KEYSTORE_PATH=/path/to/upload.jks STORE_PASSWORD=... KEY_PASSWORD=... ./gradlew :app:assembleRelease
```

### الخادم

عاملان على الخطة المجانية في Cloudflare، وقاعدتا D1، ومستودع خاص واحد يحفظ النص المشفّر. العامل العام (`worker/`) يحفظ الحسابات والدعوات والجلسات والإعدادات ومغلف المفتاح المقفل، ويقدّم صفحة الخزنة وواجهتها من أصل واحد. والعامل الخاص (`worker-private/`) يحفظ فهرس الرسائل ويكتب في المستودع ويشغّل ساعة التسليم وتنبيهات تيليجرام، ولا يثق بمعرّف مستخدم يأتي في الطلب: يسأل العامل العام صاحب الرمز أولًا.

`worker/README.md` هو دليل التشغيل الكامل: كل مسار، والمخططان، ومهمة التسليم، ومسار ربط تيليجرام، وأوامر النسخ الاحتياطي وتدوير الأسرار، ونص التجربة التي نُفّذت على العاملين المنشورين.

**الحالة الآن:** العاملان منشوران ويجيبان، وقاعدتا البيانات مهاجرتان، ونصف الهوية يعمل: التطبيق يسجّل الدخول على النشر الحقيقي، وصفحة الويب تنشئ حسابات حقيقية. وينقص سرّان على العامل الخاص، وهما الشيئان الوحيدان غير المشغّلين بعد: حفظ الرسالة المختومة (`GITHUB_TOKEN`، والعامل الخاص يجيب `500 storage_misconfigured` حتى يُضبط) وإرسال التنبيه (`TELEGRAM_BOT_TOKEN`). كل واحد منهما `wrangler secret put` واحدة ونشر.

### كيف تبقى الرسائل خاصة

- **على الجهاز:** كلمة المرور لا تُحفظ. يُشتق مفتاح الرسائل منها بـArgon2id، وهو الذي يشفّر الرسائل. ورمز الجلسة والمفتاح المغلف يُحفظان في `EncryptedSharedPreferences`، ويمكن أن يغلفهما Android Keystore، والنص المشفّر في Room.
- **على الخادم:** مغلف الحساب هو مفتاح الرسائل مغلفًا بمفتاح مشتق من كلمة المرور، ويحفظه الخادم من غير أن يستطيع فتحه. وكلمة المرور نفسها تُتحقق بـPBKDF2-SHA-256 على ملح خاص بكل حساب وفلفل على الخادم.
- **في مخزن المحتوى:** مجلد لكل حساب، وملف لكل رسالة، في مستودع خاص يكتب فيه العاملان برمز مقصور على ذلك المستودع. ولا يحفظ فهرس D1 إلا ما يحتاجه النظام للتسليم: صاحب الرسالة ونوعها وتواريخها وحالتها والموضع الذي يحفظ نصها المشفّر.
- **ما يراه الخادم عن الرسالة:** صاحبها، ونوعها نص أو صوت، وتاريخ إنشائها وموعدها، وهل سُلّمت أو حُذفت، وحجم نصها المشفّر، ومدة الرسالة الصوتية. ولا يرى عنوانًا ولا نصًّا ولا اسم مستلم ولا بايتًا من الصوت.

### الرخصة

[MIT](LICENSE).
