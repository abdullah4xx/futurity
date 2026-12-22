# Futurity

**A vault for letters that wait.** You write a letter today, choose the day it opens, and it stays sealed until then: encrypted on your device, on your phone and in the browser, in a vault the server cannot read.

[Landing page](https://abdullah4xx.github.io/futurity/) · [Web vault](https://futurity.abdullah684u.workers.dev/) · [العربية](https://abdullah4xx.github.io/futurity/ar.html)

<p>
  <img src="https://abdullah4xx.github.io/futurity/images/app-onboarding-1.png" width="240" alt="The app's first screen">
  <img src="https://abdullah4xx.github.io/futurity/images/app-signin.png" width="240" alt="The app's sign-in screen">
  <img src="https://abdullah4xx.github.io/futurity/images/vault-signup.png" width="240" alt="Creating an account in the web vault">
</p>

## What it is

- **Letters with a date.** Write it, seal it, and it opens on the day you chose. The date can still move while the letter is upcoming.
- **Text and voice.** A letter is a title and a body, or a voice note when the words are better said than typed.
- **Two doors, one vault.** An Android app written in Kotlin and Compose, and a web vault in the browser. Same account, same key, same letters.
- **Invite only.** An account is created with an invite code, not a public form.
- **Encrypted on the device.** The key is derived from your password on your own device. What reaches the server is ciphertext.
- **A reminder that finds you.** Link the Telegram bot and a message arrives on the morning a letter opens.

## How it works

1. **Write it.** A title and a letter, from the phone or the browser.
2. **Choose the day.** Pick the date it opens. Until then it sits in the vault, sealed and counted.
3. **Open it.** On the day it unlocks by itself, and the reminder reaches you if Telegram is linked.

## Privacy, in plain terms

A letter is encrypted before it leaves the device. The server stores one file per letter, in a private repository it writes to and nothing else reads, together with a locked key envelope it cannot open. Delivery is a date, not a decision: nothing opens early, and nothing can be read on the way.

There is no reset link and no master key. If the password is lost, the letters stay shut. That is the price of a vault nobody else can open, and it is the one thing to understand before the first letter.

## Repository layout

```
app/              Android app: Kotlin, Jetpack Compose
worker/           Public worker: accounts, invites, sessions, key envelope
worker-private/   Private worker: letters, delivery clock, Telegram reminders
gh-pages          Branch holding the landing page
```

Both workers run on Cloudflare Workers over D1 databases. The letters live in a private repository as ciphertext, one file per message.

## Running it

**The app**

```bash
./gradlew assembleDebug        # JDK 17 and the Android SDK
./gradlew test
```

**The workers**

Setup, secrets, migrations, the deploy commands and the full endpoint list are in [`worker/README.md`](worker/README.md). Deployment is manual, from each worker folder.

## Status

Early, and invite only. The vault works end to end: accounts, letters, delivery, the Telegram reminder, the app and the browser. The design is still moving.

---

<div dir="rtl">

# Futurity

**خزنة لرسايل مستنية يومها.** تكتب رسالة النهاردة، تختار اليوم اللي تفتح فيه، وتفضل مقفولة لحد ساعتها: مشفّرة على جهازك، على الموبايل وفي المتصفح، في خزنة السيرفر مش قادر يقراها.

[صفحة المشروع](https://abdullah4xx.github.io/futurity/ar.html) · [الخزنة على الويب](https://futurity.abdullah684u.workers.dev/)

## إيه هو

- **رسايل بتاريخ.** تكتبها، تقفلها، وتفتح يوم اليوم اللي اخترته. والتاريخ لسه ينفع يتغيّر وهي لسه جاية.
- **نص وصوت.** الرسالة عنوان وموضوع، أو رسالة صوتية لو الكلام بيتقال أحسن ما بيتكتب.
- **بابين وخزنة واحدة.** تطبيق أندرويد بـKotlin وCompose، وخزنة في المتصفح. نفس الحساب ونفس المفتاح ونفس الرسايل.
- **بالدعوة بس.** الحساب بيتعمل بكود دعوة، مفيش تسجيل مفتوح.
- **مشفّرة على الجهاز.** المفتاح بيتعمل من الباسورد على جهازك، واللي بيوصل للسيرفر نص مشفّر.
- **تذكرة توصلك.** اربط بوت تليجرام، وتوصلك رسالة الصبح يوم ما الرسالة تفتح.

## إزاي بيشتغل

1. **اكتبها.** عنوان ورسالة، من الموبايل أو من المتصفح.
2. **اختار اليوم.** حدد التاريخ اللي تفتح فيه، ولحد ساعتها قاعدة في الخزنة مقفولة ومعدودة.
3. **افتحها.** يومها بتفتح لوحدها، والتذكرة توصلك لو تليجرام مربوط.

## الخصوصية بكلام واضح

الرسالة بتتشفّر قبل ما تسيب الجهاز. السيرفر بيحفظ ملف لكل رسالة في ريبو خاص بيكتب فيه ومحدش تاني بيقراه، ومعاه ظرف مفتاح مقفول مش قادر يفتحه. والتسليم تاريخ مش قرار: مفيش حاجة بتفتح بدري، ومفيش حاجة بتتقري في السكة.

ومفيش لينك استرجاع ولا مفتاح رئيسي. لو الباسورد راح، الرسايل تفضل مقفولة. ده تمن خزنة محدش غيرك يقدر يفتحها، وهو الحاجة الوحيدة اللي لازم تتوضح قبل أول رسالة.

## الحالة

لسه بدري، والدخول بالدعوة. الخزنة شغالة من الأول للآخر: الحسابات والرسايل والتسليم وتذكرة تليجرام والتطبيق والمتصفح. والشكل لسه بيتظبط.

</div>
