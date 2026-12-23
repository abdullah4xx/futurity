<div align="center">

# ⏳ Futurity (فيتوريتي)
### Secure Time-Capsule & Encrypted Message Vault
### خزنة الرسائل المشفرة وكبسولات الزمن الآمنة

[![Android - Kotlin & Compose](https://img.shields.io/badge/Android-Kotlin_%26_Jetpack_Compose-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Backend - Cloudflare Workers](https://img.shields.io/badge/Backend-Cloudflare_Workers-F38020?style=for-the-badge&logo=cloudflare&logoColor=white)](https://workers.cloudflare.com)
[![Material Design 3](https://img.shields.io/badge/Design-Material_3-757575?style=for-the-badge&logo=materialdesign&logoColor=white)](https://m3.material.io)

[English](#english) | [العربية](#العربية)

</div>

---

<a name="english"></a>
## 🌟 Overview

**Futurity** is a state-of-the-art Android and Web application designed for sending encrypted time-capsule messages that unlock at a precise future date. Built with **Jetpack Compose** and backed by **Cloudflare Workers**, Futurity combines elegant design, high-security encryption, gold foil scratch-off interactions, voice wavecards, and interactive feature tours.

### ✨ Key Features

- **⏳ Time-Capsule Vault:** Lock messages until a specific future delivery date. Experience delightful gold-foil scratch-off reveals and smooth Telegram-style dissolve animations.
- **🎙️ Voice & Audio Waveforms:** Record and play voice capsules with atmospheric waveform visualizers.
- **👁️ Animated Password Eyes:** Custom almond eye toggle with realistic glancing iris and smooth eyelid morphs across all password fields in both App and Web.
- **🗺️ Interactive Spotlight Tours:** Step-by-step guided feature tours for Home, Vault, and Settings with smart anti-overlap positioning.
- **🔐 Biometric Security & Google Sign-In:** Protected with biometric lock (Fingerprint / Face ID) and Google Credential Manager authentication.
- **🎨 4 Material 3 Themes:** Fully customizable color themes, atmospheric backdrops, and dark mode support.
- **☁️ Cloud Backup & Archive:** Seamless cloud sync with Cloudflare Workers and robust local/cloud archive management.

---

<a name="العربية"></a>
## 🌟 نبذة عن التطبيق

**Futurity (فيتوريتي)** هو تطبيق متطور لنظام أندرويد والويب مخصص لإرسال رسائل كبسولات الزمن المشفرة التي تفتح في تاريخ مستقبلي محدد. تم بناء التطبيق باستخدام **Jetpack Compose** ومدعوم بخوادم **Cloudflare Workers** السحابية، ليقدم تجربة مستخدم فريدة تجمع بين التصميم الفاخر، الأمان العالي، تفاعلات الخدش الذهبي، الموجات الصوتية، والجولات الاستكشافية التفاعلية.

### ✨ الميزات الرئيسية

- **⏳ خزنة كبسولات الزمن:** قفل الرسائل حتى تاريخ تسليم مستقبلي محدد، مع تجربة خدش ورقائق ذهبية وتأثيرات تفكك أنيقة.
- **🎙️ رسائل وموجات صوتية:** تسجيل وتشغيل الرسائل الصوتية مع عارض موجات صوتية تفاعلي.
- **👁️ أيقونة العين المتحركة لكلمات السر:** تصميم حركة عين لوزية مع حدقة تلتفت وجفون متجاوبة في جميع حقول كلمات المرور للتطبيق والويب.
- **🗺️ جولات استكشافية تفاعلية:** جولات إرشادية ذكية ومصممة بعناية لتوضيح كل قسم في الشاشة الرئيسية والخزنة والإعدادات.
- **🔐 أمان حيوي وتسجيل دخول جوجل:** حماية بالبصمة والتعرف الوجهي مع تكامل آمن لحساب جوجل.
- **🎨 4 ثيمات Material 3:** خيارات ألوان متقدمة، خلفيات جوية ساحرة، ودعم الوضع الليلي.
- **☁️ نسخ احتياطي وأرشفة سحابية:** مزامنة سحابية سريعة وآمنة عبر Cloudflare Workers وإدارة محكمة للأرشيف.

---

## 📱 UI Showcase & Screenshots / استعراض الواجهات

| Home & Vault / الرئيسية والخزنة | Gold Foil Scratch / الخدش الذهبي | Password Eye / أيقونة العين |
|:---:|:---:|:---:|
| *Time capsules & secure envelope cards* | *Scratch to reveal future messages* | *Smooth animated almond eye toggle* |

---

## 🛠️ Tech Stack & Architecture / التقنيات والهندسة المعمارية

- **Frontend Mobile:** Kotlin, Jetpack Compose, Material 3, Navigation Compose, Coroutines & Flow, Coil.
- **Frontend Web:** HTML5, Modern CSS, Vanilla ES6+ JavaScript modules.
- **Backend:** Cloudflare Workers, TypeScript, Secure KV / D1 Storage.
- **Security:** Android BiometricPrompt, Jetpack Credential Manager, End-to-End Encryption patterns.

---

## 🚀 Getting Started / البدء السريع

### Android App
1. Clone the repository / استنساخ المستودع:
   ```bash
   git clone https://github.com/your-username/futurity.git
   ```
2. Open in Android Studio / افتح المشروع في أندرويد استوديو.
3. Sync Gradle and run on your emulator or device / قم بمزامنة جردل وتشغيل التطبيق.

### Cloudflare Worker Backend
1. Navigate to worker directory / الانتقال إلى مجلد الوーカー:
   ```bash
   cd worker
   ```
2. Install dependencies & deploy / تثبيت الاعتمادات والنشر:
   ```bash
   npm install
   npx wrangler deploy
   ```

---

## 📄 License / الترخيص
Distributed under the MIT License. See `LICENSE` for more information.
موزع تحت رخصة MIT. راجع ملف `LICENSE` للمزيد من التفاصيل.
