# Futurity

**Seal a letter or a voice note today. It opens on the day you chose.**

[العربية](#ar) · [Install](#install) · [What it is](#what-it-is) · [What it does](#what-it-does) · [Build from source](#build-from-source) · [The backend](#the-backend) · [How the letters stay private](#how-the-letters-stay-private) · [Repository layout](#repository-layout)

[![Latest release](https://img.shields.io/github/v/release/abdullah4xx/futurity?label=release&color=EDEDED&labelColor=0A0A0B)](https://github.com/abdullah4xx/futurity/releases/latest)
[![Android CI](https://github.com/abdullah4xx/futurity/actions/workflows/futurity-android-owner-ui.yml/badge.svg)](https://github.com/abdullah4xx/futurity/actions/workflows/futurity-android-owner-ui.yml)
[![Backend CI](https://github.com/abdullah4xx/futurity/actions/workflows/backend.yml/badge.svg)](https://github.com/abdullah4xx/futurity/actions/workflows/backend.yml)
[![License](https://img.shields.io/badge/license-MIT-EDEDED?labelColor=0A0A0B)](LICENSE)

<p align="left">
  <img src="docs/screenshots/onboarding-1.png" width="24%" alt="First launch">
  <img src="docs/screenshots/onboarding-2.png" width="24%" alt="Sync and backup">
  <img src="docs/screenshots/onboarding-3.png" width="24%" alt="Appearance">
  <img src="docs/screenshots/sign-in.png" width="24%" alt="Sign in">
</p>

<p align="left">
  <img src="docs/screenshots/home.png" width="24%" alt="Home, signed in">
  <img src="docs/screenshots/vault.png" width="24%" alt="The vault, with four sealed capsules">
</p>

## How it works

1. **Write it.** A title and a letter, from the phone or the browser, or a voice note when the words are better said than typed.
2. **Choose the day.** Pick the date it opens. Until then it sits in the vault, sealed and counted.
3. **Open it.** On the day it unlocks by itself, and the reminder reaches you if Telegram is linked.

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
- The date can still move while the capsule is sealed and waiting. Once it opens, it stays as it was written.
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

**Android.** Download the newest APK from [Releases](https://github.com/abdullah4xx/futurity/releases): the newest release is the signed build. `v1.1.0` was the first signed release. It installs over the build already on the phone (`com.futurity.app`, same signing key) and keeps the vault, requires Android 7.0 or newer, and needs no Google services.

**Web.** [futurity.abdullah684u.workers.dev](https://futurity.abdullah684u.workers.dev) is the vault in a browser: sign up with an invite code, then read, write and manage the same letters from a desktop.

**The project page.** [abdullah4xx.github.io/futurity](https://abdullah4xx.github.io/futurity/) shows what Futurity is in a minute, with an [Arabic version](https://abdullah4xx.github.io/futurity/ar.html).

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

There is no reset link and no master key. If the password is lost, the letters stay shut. That is the price of a vault nobody else can open, and it is the one thing worth understanding before the first letter.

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

<div dir="rtl">

<a id="ar"></a>
## العربية

**اقفل رسالة النهاردة، وهي تفتح يوم ما تختاره انت.**

[English](#futurity) · [التركيب](#ar-install) · [الفكرة](#ar-idea) · [بيعمل إيه](#ar-does) · [البناء من المصدر](#ar-build) · [الخادم](#ar-backend) · [إزاي الرسايل بتفضل خاصة](#ar-private) · [هيكل المشروع](#ar-layout)

<a id="ar-idea"></a>
### الفكرة

فوتشوريتي خزنة لكلامك انت. بتكتب رسالة أو بتسجّل رسالة صوتية، بتختار اليوم اللي تفتح فيه، وبعدها بتقفلها. لحد اليوم ده بتفضل في الخزنة نص مشفّر، وفي يومها بتفتح في التطبيق. ولو رابط تليجرام بتوصلك تذكرة إن رسالة معادها حان، من غير ما التذكرة تشيل كلمة من اللي كتبته.

المشروع تلات حاجات على خادم واحد: تطبيق أندرويد بـKotlin وJetpack Compose، وصفحة ويب هي نفس الخزنة في المتصفح، وعاملين على Cloudflare، واحد بيحفظ الحسابات والتاني بيحفظ الرسايل. المفتاح اللي بيفتح الرسالة بيتعمل من الباسورد على الجهاز نفسه ومابيسيبوش، فمش الـworkers ولا الريبو الخاص بيعرفوا يقراوا اللي قفلته.

الحساب بالدعوة بس: التسجيل في صفحة الويب بكود دعوة، والتطبيق بيسجّل دخول على الحساب اللي عملته هناك. مفيش شاشة تسجيل في التطبيق بالقصد، ومفيش استرجاع باسورد: اللي ينساه الرسايل بتفضل مقفولة عليه، وده نفس الضمانة اللي بتحفظ خصوصيتها.

<a id="ar-does"></a>
### بيعمل إيه

**الكتابة**
- رسالة بعنوان ونص، أو رسالة صوتية بتسجلها في التطبيق، لحد 10 ميجا.
- الاتنين في نفس القايمة، وأي واحدة فيهم تنفع تتحفظ مسودة وتكمّلها بعدين.

**الختم**
- تاريخ ووقت للفتح في المستقبل، ومش محتاج حاجة تانية. `Seal & schedule` بتشفّر الرسالة على الجهاز قبل ما تطلع منه.
- النص والصوت بيتشفّروا بـAES-256-GCM بمفتاح خاص بالحساب، مربوط بالحساب وبالرسالة نفسها، فالنص المشفّر لو اتنقل لحساب تاني أو لرسالة تانية مابيفتحش.
- والتاريخ ينفع يتغيّر وهي لسه مقفولة ومستنية، وبعد ما تفتح بتفضل زي ما اتكتبت.

**الخزنة**
- الرسايل المقفولة مستنية في الخزنة ومعاها يوم فتحها، والشاشة الرئيسية بتعدّها: *تلات رسايل مستنية يومها*.
- أي رسالة تنفع تتمسح قبل معادها، والمسح بيوصل للخادم، فمابترجعش من جهاز تاني.
- والرسايل اللي فتحت بتروح للناحية التانية من الخزنة، تتقري وتتسمع، والصوت بيتنزّل ويتفكّ ساعة ما تفتحه بس.

**التسليم**
- مهمة دورية على العامل الخاص بتشتغل كل دقيقة وبتسلّم اللي معاده جه، وبعدها بتحط تذكرة من غير مضمون. التذكرة بتقول إن رسالة معادها حان وخلاص، والرسالة نفسها مابتمشيش في أي قناة تشوفها بنصها.
- فتح الرسالة في التطبيق هو اللي بيخليها مقروءة، على أي جهاز داخل بيه على الحساب.

**الحساب**
- تسجيل الدخول مرة واحدة وخلاص: الجلسة والمفتاح المغلّف على الجهاز بيرجعوا أول ما التطبيق يفتح، فبيفتح على الخزنة على طول والرسايل بتتفك.
- الإعدادات فيها الحساب، والمظهر والحركة، وقنوات التسليم، وتحديثات التطبيق. والخزنة تنفع تطلب قفل الجهاز أو البصمة قبل ما تفتح.
- التطبيق بيحدّث نفسه من إصدارات الريبو ده، وبيرفض أي APK مش موقّع بنفس مفتاح التطبيق المثبت.

**الشكل**
- لغة تصميم واحدة أسود مطفي وذهبي، وعلامة شمس، وشاشة افتتاح بتحترم إعداد الحركة في النظام، ونصوص عربية وإنجليزية.

<a id="ar-install"></a>
### التركيب

**أندرويد:** نزّل آخر نسخة من [الإصدارات](https://github.com/abdullah4xx/futurity/releases). محتاج أندرويد 7.0 أو أحدث، ومابيحتاجش خدمات جوجل.

**الويب:** [futurity.abdullah684u.workers.dev](https://futurity.abdullah684u.workers.dev) هي الخزنة في المتصفح: اعمل حسابك بكود دعوة، وبعدها اكتب رسايلك من الحاسوب.

**صفحة المشروع:** [abdullah4xx.github.io/futurity](https://abdullah4xx.github.io/futurity/) بتشرح المشروع في دقيقة، ومعاها [نسخة عربية](https://abdullah4xx.github.io/futurity/ar.html).

<a id="ar-build"></a>
### البناء من المصدر

محتاج JDK 21 وحزمة تطوير أندرويد (compile SDK 37، build tools 36).

```bash
git clone https://github.com/abdullah4xx/futurity.git
cd futurity

./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

بناء الإصدار بيقرا مفتاح التوقيع من متغيرات البيئة، فمفيش حاجة سرية جوه الريبو:

```bash
KEYSTORE_PATH=/path/to/upload.jks STORE_PASSWORD=... KEY_PASSWORD=... ./gradlew :app:assembleRelease
```

<a id="ar-backend"></a>
### الخادم

عاملين على الخطة المجانية في Cloudflare، وقاعدتين D1، وريبو خاص واحد بيحفظ النص المشفّر.

العامل العام (`worker/`) بيحفظ الحسابات والدعوات والجلسات والإعدادات والظرف المقفول بتاع المفتاح، وبيقدّم صفحة الخزنة والـAPI من نفس العنوان، فالمتصفح مابيحتاجش CORS. والعامل الخاص (`worker-private/`) بيحفظ فهرس الرسايل وبيكتب في الريبو وبيشغّل ساعة التسليم وتنبيهات تليجرام، ومابيثقش في أي user id جاي في الطلب: بيسأل العامل العام صاحب التوكن الأول.

```bash
cd worker && npm install
npx wrangler d1 migrations apply futureme-db --remote
npx wrangler secret put PASS_PEPPER      # و ADMIN_TOKEN
npx wrangler deploy
```

`worker/README.md` هو دليل التشغيل الكامل: كل مسار، والمخططان، ومهمة التسليم، ومسار ربط تليجرام، وأوامر النسخ الاحتياطي وتدوير الأسرار، ونص التجربة اللي اتنفذت على العاملين المنشورين.

**الحالة دلوقتي:** العاملين منشورين وبيجاوبوا، وقاعدتي البيانات متعمّلهم migration، ونص الهوية شغال: التطبيق بيسجّل دخول على النشر الحقيقي، وصفحة الويب بتعمل حسابات حقيقية. وناقص سرّين على العامل الخاص، وهما الحاجتين الوحيدين اللي لسه مش شغالين: حفظ الرسالة المقفولة (`GITHUB_TOKEN`، والعامل الخاص بيرد `500 storage_misconfigured` لحد ما يتظبط) وإرسال التذكرة (`TELEGRAM_BOT_TOKEN`). كل واحد فيهم `wrangler secret put` واحدة ونشر.

<a id="ar-private"></a>
### إزاي الرسايل بتفضل خاصة

- **على الجهاز:** الباسورد مابيتحفظش. مفتاح الرسايل بيتعمل منه بـArgon2id، وهو اللي بيشفّر الرسايل. وتوكن الجلسة والمفتاح المغلّف بيتحفظوا في `EncryptedSharedPreferences`، وينفع Android Keystore يغلّفه، والنص المشفّر في Room.
- **على الخادم:** ظرف الحساب هو مفتاح الرسايل مغلّف بمفتاح متعمل من الباسورد، والخادم بيحفظه ومابيعرفش يفتحه. والباسورد نفسه بيتأكد بـPBKDF2-SHA-256 على salt لكل حساب وpepper على الخادم.
- **في مخزن المحتوى:** فولدر لكل حساب، وملف لكل رسالة، في ريبو خاص العاملين بيكتبوا فيه بتوكن مقصور على الريبو ده بس. والفهرس في D1 مابيحفظش غير اللي النظام محتاجه للتسليم: صاحب الرسالة ونوعها وتواريخها وحالتها ومكان نصها المشفّر.
- **الخادم بيشوف إيه عن الرسالة:** صاحبها، ونوعها نص ولا صوت، وتاريخ إنشائها ومعادها، وهل اتسلّمت ولا اتمسحت، وحجم نصها المشفّر، ومدة الرسالة الصوتية. ومابيشوفش عنوان ولا نص ولا اسم مستلم ولا بايت من الصوت.

<a id="ar-layout"></a>
### هيكل المشروع

```
futurity/
├── app/                      تطبيق أندرويد (Kotlin, Jetpack Compose)
├── worker/                   العامل العام: الحسابات، الإعدادات، صفحة الخزنة
├── worker-private/           العامل الخاص: الرسايل، الصوت، المزامنة، التسليم، تليجرام
├── docs/
│   ├── backend-spec.md       مواصفات الخادم: المخطط، صيغة التشفير، التجربة
│   └── screenshots/          صور الـREADME
└── .github/workflows/        الـCI: الـAPKs، اختبارات أندرويد، اختبارات الخادم
```

### الاختبارات

اختبارات التطبيق بتغطي صيغة التشفير والريبو ومدير التحديث والشاشات، وبتشتغل في الـCI مع كل push مع بناء debug وبناء release. والعاملين عندهم اختبارات offline للـcrypto vectors والـhelpers وقواعد المسارات وملف الرسالة، وبتشتغل في نفس الـworkflow. أما سكربتات الـsmoke فمحتاجة عاملين شغالين وتوكن أدمن، وبتتشنغل بالإيد:

```bash
ADMIN_TOKEN=... node worker/test/smoke.mjs
```

### الرخصة

[MIT](LICENSE).

</div>
