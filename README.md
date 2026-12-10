<div align="center">

<img src="docs/banner.svg" alt="PDF Library — HSC শিক্ষার্থীদের জন্য PDF লাইব্রেরি" width="100%">

# 📚 PDF Library · v8.0.0

**HSC শিক্ষার্থীদের বই, গাইড ও PDF—অনলাইন এবং অফলাইনে পড়ার সহজ লাইব্রেরি।**

[![Build & Release](https://github.com/HasibApps/apk-05/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/HasibApps/apk-05/actions/workflows/build.yml)
[![PDF Library v8.0.0](https://img.shields.io/badge/v8.0.0-Release%20setup%20pending-orange)](https://github.com/HasibApps/apk-05/actions/workflows/build.yml)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Signing](https://img.shields.io/badge/APK-signed-10B981)](#-apk-তথ্য)

### [⬇️ PDF Library v8.0.0 ডাউনলোড](https://github.com/HasibApps/apk-05/releases/download/v8.0.0/PDFLibrary-v8.0.0-release.apk)

[📋 **APK ডাউনলোড লিংক কপি করুন**](https://hasibapps.github.io/apk-05/download/)

⏳ **Signed Release এখনো প্রকাশিত হয়নি।** Keystore ছাড়াও GitHub Actions এখন installable debug APK build করে Artifact হিসেবে দেবে—Actions run খুলে `PDFLibrary-v8.0.0-debug-apk` নামের artifact ডাউনলোড করুন। এটি debug key-তে সাইন করা; v7 Release-এর ওপর update হবে না। Signed Release link সক্রিয় করতে signing setup লাগবে। Copy পেজ চালাতে repository Settings → Pages-এ **GitHub Actions** source নির্বাচন করে `Publish APK link copy page` workflow চালান।

<sub>Signed Release APK · Android 7.0+ · GitHub Actions build · Package: `com.pdflibrary`</sub>

</div>

---

## ⬇️ ডাউনলোড

| ধরন | APK | ব্যবহার |
| :-- | :-- | :-- |
| 🟢 **Release (সাইন করা)** | [PDFLibrary-v8.0.0-release.apk](https://github.com/HasibApps/apk-05/releases/download/v8.0.0/PDFLibrary-v8.0.0-release.apk) | সাধারণ ব্যবহারের জন্য — **এটাই ইনস্টল করুন** |
| 🟡 **Debug** | [PDFLibrary-v8.0.0-debug.apk](https://github.com/HasibApps/apk-05/releases/download/v8.0.0/PDFLibrary-v8.0.0-debug.apk) | টেস্টিং/ডেভেলপমেন্টের জন্য |
| 🔁 **সর্বশেষ Release** | [সর্বশেষ Release APK](https://github.com/HasibApps/apk-05/releases/latest/download/PDFLibrary-release.apk) | সবসময় সর্বশেষ সাইন করা ভার্সন |
| 📦 **সব ভার্সন** | [GitHub Releases](https://github.com/HasibApps/apk-05/releases) | আগের রিলিজ ও নোট |

> **ডাউনলোড লিংক কপি:** GitHub README নিরাপত্তার কারণে নিজের মধ্যে JavaScript চালাতে দেয় না। উপরের কপি বাটনে চাপলে ছোট একটি পেজ খুলবে; সেখানে **লিংক কপি করুন** চাপলে APK-র সরাসরি URL clipboard-এ কপি হবে।

## 🔐 APK তথ্য

| | |
| :-- | :-- |
| **অ্যাপের নাম** | PDF Library |
| **Version** | `8.0.0` · versionCode `8` |
| **Package / Application ID** | `com.pdflibrary` |
| **Release ফাইল** | `PDFLibrary-v8.0.0-release.apk` |
| **Android** | Android 7.0+ (minSdk 24) · target API 36 |
| **সাইনিং** | PDF Library-এর জন্য নতুন, স্থায়ী GitHub Actions signing key; `apksigner` দিয়ে যাচাই |
| **সার্টিফিকেট SHA-256** | GitHub Actions variable `PDF_LIBRARY_CERT_SHA256` দিয়ে যাচাই হবে |
| **APK SHA-256** | Release তৈরি হলে এখানে যোগ হবে |
| **Release** | [v8.0.0](https://github.com/HasibApps/apk-05/releases/tag/v8.0.0) |

### ⚠️ v7.0.0 থেকে আপডেট

v7.0.0-এর PDF Library APK/keystore এই রিপোজিটরিতে নেই। আপনার সম্মতিতে v8.0.0-এর জন্য **নতুন key** ব্যবহার করা হবে। v7 APK যদি আলাদা key-তে সাইন করা থাকে (স্বাভাবিকত সেটাই হবে), Android সরাসরি update হতে দেবে না—v7 uninstall করে v8 install করতে হবে; uninstall-এর আগে অ্যাপের ডাটা backup নিন। v8 থেকে পরের আপডেটগুলো একই নতুন key-তে সাইন হবে।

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

Workflow ঐ fingerprint-এর সাথে signed APK তুলনা করে; key/variable অনুপস্থিত থাকলে build/release চালায় না। **Private keystore বা password চ্যাটে পাঠাবেন না**—শুধু GitHub Actions Secrets-এ যোগ করুন।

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

1. উপরের **Release APK** ডাউনলোড করুন।
2. APK ফাইল খুলুন। Android অজানা উৎস থেকে ইনস্টল করার অনুমতি চাইলে ইনস্টলারের জন্য **Allow** দিন।
3. **Install** চাপুন, তারপর অ্যাপ খুলুন।

## 🧪 APK যাচাই

Release-এর SHA-256 GitHub Actions job summary এবং Release notes-এ দেখানো হয়। ডাউনলোডের পর Android SDK Build Tools থাকলে:

```bash
sha256sum PDFLibrary-v8.0.0-release.apk
apksigner verify --verbose --print-certs PDFLibrary-v8.0.0-release.apk
```

প্রকাশিত SHA-256-এর সঙ্গে প্রথম কমান্ডের ফল মিলিয়ে নিন; `apksigner`-এর `Verified` ফলাফল true হওয়া উচিত।

## ⚙️ বিল্ড ও Release

`.github/workflows/build.yml` GitHub Actions-এ APK build করে, Release APK-তে signing ও identity যাচাই চালায়, Artifact আপলোড করে এবং manual dispatch / `main` push-এ GitHub Release প্রকাশ করে। `arena/**` branch push-এও বিল্ড workflow চালু হয়।

লোকালি বিল্ড করতে JDK 17 ও Android SDK লাগবে:

```bash
./gradlew assembleDebug assembleRelease
```

Release build চালাতে v7-এর keystore ও তার পরিচয় যাচাইয়ের repository secrets/variables আগে সেট করতে হবে (উপরে দেখুন)। Workflow certificate fingerprint v7-এর সঙ্গে না মিললে Release তৈরি করবে না। Debug build আলাদা debug key-এ সাইন হয় এবং পুরনো Release-এর ওপর update হিসেবে ইনস্টল হবে না।

## 📄 সোর্স

এই ভার্সনের Android প্রজেক্ট [PDF Library v-08.zip]("PDF%20Library%20v-08.zip") থেকে নেওয়া। অ্যাপে যুক্ত PDF/বইয়ের স্বত্ব তাদের নিজ নিজ প্রকাশক/স্বত্বাধিকারীর।

---

<div align="center">

**© 2026 · PDF Library**

</div>
