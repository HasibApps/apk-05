<div align="center">

<img src="docs/banner.svg" alt="PDF Library — HSC শিক্ষার্থীদের জন্য PDF লাইব্রেরি" width="100%">

# 📚 PDF Library · v8.0.0

**HSC শিক্ষার্থীদের বই, গাইড ও PDF—অনলাইন এবং অফলাইনে পড়ার সহজ লাইব্রেরি।**

[![Build & Release](https://github.com/HasibApps/apk-05/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/HasibApps/apk-05/actions/workflows/build.yml)
[![PDF Library v8.0.0](https://img.shields.io/badge/v8.0.0-debug%20APK%20built-087f5b)](https://github.com/HasibApps/apk-05/actions/runs/48500687645)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Signing](https://img.shields.io/badge/APK-debug%20signed-orange)](#-apk-তথ্য)

### [⬇️ v8.0.0 Debug APK artifact ডাউনলোড করুন](https://github.com/HasibApps/apk-05/actions/runs/48500687645)

[📋 **APK লিংক কপি পেজ**](https://hasibapps.github.io/apk-05/download/)

✅ GitHub Actions-এ **installable debug APK** তৈরি হয়েছে। Run page খুলে `PDFLibrary-v8.0.0-debug-apk` artifact ডাউনলোড করুন (artifact ZIP-এর ভেতরে APK থাকবে)। এটি Android debug key-তে সাইন করা—v7 Release-এর ওপর update হবে না; আগে v7 uninstall লাগতে পারে। **Signed Release APK** এখনো তৈরি/প্রকাশিত হয়নি। Copy পেজটি চালু করতে repository Settings → Pages-এ **GitHub Actions** source enable করে `Publish APK link copy page` workflow চালাতে হবে।

<sub>Debug-signed APK artifact · Android 7.0+ · GitHub Actions build · Package: `com.pdflibrary`</sub>

</div>

---

## ⬇️ ডাউনলোড

| ধরন | ফাইল / লিংক | ব্যবহার |
| :-- | :-- | :-- |
| 🟡 **Debug APK artifact** | [Artifact download](https://github.com/HasibApps/apk-05/actions/runs/48500687645/artifacts/16380723478) → `PDFLibrary-v8.0.0-debug-apk` | এখন ডাউনলোড করা যাবে; পরীক্ষার জন্য |
| 🟢 **Signed Release** | এখনো প্রকাশিত হয়নি | Actions signing key setup প্রয়োজন |
| 📦 **Releases পেজ** | [GitHub Releases](https://github.com/HasibApps/apk-05/releases) | প্রকাশিত release ও notes |

> **ডাউনলোড লিংক কপি:** GitHub README-তে JavaScript চলে না। Copy পেজটি GitHub Pages-এ host হয়; Pages enable না থাকায় এই মুহূর্তে পেজটি প্রকাশিত নয়। প্রকাশিত হলে সেখানে বোতামটি Actions artifact download page-এর URL কপি করবে (artifact ZIP-এর ভেতরে APK)।

## 🔐 APK তথ্য

| | |
| :-- | :-- |
| **অ্যাপের নাম** | PDF Library |
| **Version** | `8.0.0` · versionCode `8` |
| **Package / Application ID** | `com.pdflibrary` |
| **বর্তমান ফাইল** | `PDFLibrary-v8.0.0-debug.apk` (Actions artifact ZIP-এর ভেতরে) |
| **Android** | Android 7.0+ (minSdk 24) · target API 36 |
| **সাইনিং** | Android debug signing key; install/test-এর জন্য valid, production Release key নয় |
| **APK SHA-256** | `2e2b0be3ac282f9d621015f37b0a61dfc5b1183d0d025536295cdd78991afe3c` |
| **Actions run** | [Build #48500687645](https://github.com/HasibApps/apk-05/actions/runs/48500687645) |
| **Signed Release** | এখনো প্রকাশিত হয়নি |

### ⚠️ v7.0.0 থেকে আপডেট

v7.0.0-এর PDF Library APK/keystore এই রিপোজিটরিতে নেই। এই মুহূর্তের v8 APK **debug key**-তে সাইন করা, তাই v7 Release-এর ওপর update হবে না—ইনস্টল করতে v7 uninstall লাগতে পারে; আগে ডাটা backup নিন। Production Release build-এর জন্য README-র নিচের ধাপ অনুযায়ী নতুন স্থায়ী key যোগ করলে v8 Release ও পরের Release-গুলো একই key-তে সাইন হবে।

### 🔑 GitHub Actions signing key কনফিগারেশন

একটি স্থায়ী PKCS#12 key তৈরি করুন (এটি নিরাপদে সংরক্ষণ করুন; ভবিষ্যৎ আপডেটের জন্য হারাবেন না):

```bash
keytool -genkeypair -storetype PKCS12 -keystore pdf-library-release.p12 \
  -alias pdf-library -keyalg RSA -keysize 3072 -validity 10000
base64 -w0 pdf-library-release.p12   # এই আউটপুট secret-এ দিন; ফাইলে/চ্যাটে নয়
```

GitHub repository → **Settings → Secrets and variables → Actions**-এ যোগ করুন (PKCS#12-এ store ও key password একই রাখুন):

- Secrets: `PDF_LIBRARY_KEYSTORE_BASE64`, `PDF_LIBRARY_STORE_PASSWORD`, `PDF_LIBRARY_KEY_PASSWORD`, `PDF_LIBRARY_KEY_ALIAS` (alias: `pdf-library`)।
- Variables: `PDF_LIBRARY_CERT_SHA256` — `keytool -list -v -keystore pdf-library-release.p12 -alias pdf-library` থেকে SHA-256 fingerprint-এর কোলন বাদ দিয়ে ৬৪টি hex অক্ষর দিন।

Workflow ঐ fingerprint-এর সাথে signed Release APK তুলনা করে। Key/variable অনুপস্থিত থাকলেও debug APK build হয়, তবে signed Release/Release upload হয় না। **Private keystore বা password চ্যাটে পাঠাবেন না**—শুধু GitHub Actions Secrets-এ যোগ করুন।

## ✨ প্রধান ফিচার

### 📚 বিষয় ও বইয়ের লাইব্রেরি
- HSC ও গাইডের বিভিন্ন ক্যাটাগরি—HSC QB, ACS Compact, বিজ্ঞান বিভাগের বই, পাঞ্জেরী, রয়েল, Parallel Text, লেকচার ও ACS Cycle।
- বাংলা, ইংরেজি, ICT, পদার্থবিজ্ঞান, রসায়ন, জীববিজ্ঞান ও উচ্চতর গণিতের মতো বিষয়; প্রথম ও দ্বিতীয় পত্র আলাদা করে সাজানো।
- ক্যাটাগরি ও বিষয়ভিত্তিক নেভিগেশন; ফোন ও বড় স্ক্রিনে ব্যবহার উপযোগী লেআউট।

### 📥 PDF পড়া—অনলাইন ও অফলাইন
- PDF অনলাইনে প্রিভিউ করুন অথবা ডিভাইসে ডাউনলোড করে অফলাইনে পড়ুন।
- ব্যাকগ্রাউন্ড ডাউনলোড, লাইভ অগ্রগতি, নোটিফিকেশন এবং ডাউনলোড বাতিলের সুবিধা।
- ডাউনলোড করা PDF-এর জন্য আলাদা Offline লাইব্রেরি; ইন্টারনেট ছাড়াই পড়ুন।
- PDF রিডারে জুম কন্ট্রোল, পৃষ্ঠা দেখা এবং পড়া চালিয়ে যাওয়ার সুবিধা।

### 🔖 পড়াশোনা গুছিয়ে রাখুন
- গুরুত্বপূর্ণ PDF বুকমার্ক/পিন করুন।
- PDF-কে সম্পন্ন বা বাকি হিসেবে চিহ্নিত করুন।
- বিষয়ভিত্তিক ব্যক্তিগত নোট লিখে সংরক্ষণ করুন।
- সার্চ, ডার্ক/লাইট/সিস্টেম থিম এবং নেভিগেশন সুবিধা।

### 🛠️ কনটেন্ট ব্যবস্থাপনা
- অ্যাডমিন টুল দিয়ে PDF যোগ, সম্পাদনা ও মুছে ফেলা।
- লিংক/শিরোনাম ম্যাপিং এবং ক্যাটাগরি/কার্ড পরিচালনা।
- সংবেদনশীল পরিবর্তনে অ্যাডমিন লগইন সুরক্ষা।

## 📲 ইনস্টল করার নিয়ম

1. উপরের Actions run থেকে **PDFLibrary-v8.0.0-debug-apk** artifact ডাউনলোড করে ZIP extract করুন; ভেতরের APK-টি ইনস্টল করুন।
2. APK ফাইল খুলুন। Android অজানা উৎস থেকে ইনস্টল করার অনুমতি চাইলে ইনস্টলারের জন্য **Allow** দিন।
3. **Install** চাপুন, তারপর অ্যাপ খুলুন।

## 🧪 APK যাচাই

Debug APK-এর SHA-256 GitHub Actions run summary-তে দেখানো হয়েছে। Artifact ZIP extract করে APK যাচাই করতে Android SDK Build Tools ব্যবহার করুন:

```bash
sha256sum PDFLibrary-v8.0.0-debug.apk
apksigner verify --verbose --print-certs PDFLibrary-v8.0.0-debug.apk
```

SHA-256 `2e2b0be3ac282f9d621015f37b0a61dfc5b1183d0d025536295cdd78991afe3c`-এর সঙ্গে মিলিয়ে নিন; `apksigner`-এর `Verified` ফলাফল true হওয়া উচিত।

## ⚙️ বিল্ড ও Release

`.github/workflows/build.yml` GitHub Actions-এ APK build করে, Release APK-তে signing ও identity যাচাই চালায়, Artifact আপলোড করে এবং manual dispatch / `main` push-এ GitHub Release প্রকাশ করে। `arena/**` branch push-এও বিল্ড workflow চালু হয়।

লোকালি বিল্ড করতে JDK 17 ও Android SDK লাগবে:

```bash
./gradlew assembleDebug
```

Signed Release build চালাতে নতুন স্থায়ী keystore ও তার fingerprint-সহ repository secrets/variables আগে সেট করতে হবে (উপরে দেখুন); তারপর `./gradlew assembleRelease` চালান। Debug build আলাদা Android debug key-তে সাইন হয় এবং Release-signed app-এর ওপর update হিসেবে ইনস্টল হবে না।

## 📄 সোর্স

এই ভার্সনের Android প্রজেক্ট [PDF Library v-08.zip](<PDF Library v-08.zip>) থেকে নেওয়া। অ্যাপে যুক্ত PDF/বইয়ের স্বত্ব তাদের নিজ নিজ প্রকাশক/স্বত্বাধিকারীর।

---

<div align="center">

**© 2026 · PDF Library**

</div>
