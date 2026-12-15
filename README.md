<div align="center">

# 📚 HSC গাইড · v8.0.0

**HSC শিক্ষার্থীদের জন্য বিষয়ভিত্তিক PDF, অফলাইন লাইব্রেরি ও পড়াশোনার সহায়ক টুল**

[⬇️ APK ডাউনলোড](https://github.com/HasibApps/apk-05/releases/download/v8.0.0/HscGuide-v8.0.0-release.apk) · [সব Release](https://github.com/HasibApps/apk-05/releases) · [Build workflow](.github/workflows/build.yml)

</div>

---

## ডাউনলোড

| তথ্য | বিবরণ |
|---|---|
| সংস্করণ | **8.0.0** (versionCode 8) |
| Release APK | [HscGuide-v8.0.0-release.apk](https://github.com/HasibApps/apk-05/releases/download/v8.0.0/HscGuide-v8.0.0-release.apk) |
| লিংক কপি | নিচের Copy বাটনে ক্লিক করুন |
| Package ID | `com.hasib.guide` (v7 আপডেটের package ID বজায় রাখা হয়েছে) |
| Android | Android 7.0+ (minSdk 24) |
| Signing | v7.0.0-এর একই repository release keystore ব্যবহার করা হয় |
| SHA-1 সার্টিফিকেট fingerprint | `F7:81:31:79:B7:B7:4E:33:B7:08:14:8F:EB:BF:C6:BB:C5:C8:61:36` (alias `hscguide`) |
| SHA-256 APK | Release-এর [`app-release.sha256`](https://github.com/HasibApps/apk-05/releases/download/v8.0.0/app-release.sha256) asset-এ দেখুন |

<a href="https://github.com/HasibApps/apk-05/releases/download/v8.0.0/HscGuide-v8.0.0-release.apk"><img src="https://img.shields.io/badge/⬇_ডাউনলোড-HSC_Guide_v8.0.0-16a34a?style=for-the-badge&logo=android" alt="ডাউনলোড"></a>

<button type="button" onclick="navigator.clipboard.writeText('https://github.com/HasibApps/apk-05/releases/download/v8.0.0/HscGuide-v8.0.0-release.apk').then(()=>this.innerText='কপি হয়েছে!')">📋 APK লিংক কপি করুন</button>

> GitHub README-র HTML rendering-এ `<button>`/JavaScript নিরাপত্তার কারণে নিষ্ক্রিয় থাকতে পারে। সে ক্ষেত্রে APK লিংকটি খুলে address bar থেকে কপি করুন; GitHub Release download লিংকটি সরাসরি ব্যবহারযোগ্য।

## প্রধান ফিচার

- **বিষয় ও অধ্যায়ভিত্তিক সাজানো কনটেন্ট** — HSC পড়াশোনার উপকরণ একটি পরিচ্ছন্ন লাইব্রেরিতে।
- **PDF পড়া ও ডাউনলোড** — সমর্থিত PDF অ্যাপের মধ্যেই খোলা এবং অফলাইনে রাখার সুবিধা।
- **অফলাইন লাইব্রেরি** — ডাউনলোড করা ফাইল পরে ইন্টারনেট ছাড়াই দেখা।
- **সার্চ ও নেভিগেশন** — বিষয়/ক্যাটাগরি ধরে প্রয়োজনীয় কনটেন্ট খুঁজে নেওয়া।
- **নোট ও ব্যক্তিগত সেটিংস** — পড়াশোনার তথ্য ও অ্যাপ ব্যবহারের সুবিধা।
- **সহজ, হালকা Android অ্যাপ** — শিক্ষার্থীদের দৈনন্দিন ব্যবহারের জন্য সাজানো।

## আপডেট / সাইনিং নোট

v8.0.0-তে package ID `com.hasib.guide`, versionCode 8 এবং `signing/hscguide-release.p12`-এর `hscguide` alias ব্যবহার করা হয়েছে। একই package ID, একই signing certificate এবং ঊর্ধ্বমুখী versionCode থাকলে Android-এ v7.0.0-এর উপর সরাসরি আপডেট হওয়া সম্ভব—আনইনস্টল সাধারণত প্রয়োজন হয় না। ইনস্টল করার আগে Release-এর SHA-1/সার্টিফিকেট fingerprint v7.0.0-এর সঙ্গে মিলিয়ে নিন।

**সতর্কতা:** source ZIP-এ নিজস্ব `applicationId` ছিল `com.pdflibrary`; এখানে v7 আপডেট পরিচয় বজায় রাখার জন্য `com.hasib.guide` নির্ধারণ করা হয়েছে। বাস্তবে ইনস্টল-ওভার আপডেট নিশ্চিত করতে হবে পূর্ববর্তী v7 APK-তে একই package ID এবং একই signing certificate ব্যবহৃত হয়েছে কিনা যাচাই করে।

## যাচাই

GitHub Actions `assembleRelease` চালিয়ে signed APK তৈরি করে, `apksigner verify --print-certs` দিয়ে পরীক্ষা করে, এবং `keytool -list -v -keystore signing/hscguide-release.p12 -alias hscguide`-এর ফল workflow Summary-তে সংরক্ষণ করে। SHA-1 হলো **সার্টিফিকেটের fingerprint**; APK-কে SHA-1 দিয়ে আলাদা করে sign করা হয় না—APK-টি release keystore দিয়ে sign হয় এবং তার certificate fingerprint SHA-1 হিসেবে রিপোর্ট হয়।

## লোকালি বিল্ড

```bash
./gradlew assembleRelease
```

আউটপুট: `app/build/outputs/apk/release/app-release.apk`। প্রকাশিত APK এবং certificate details: [v8.0.0 GitHub Release](https://github.com/HasibApps/apk-05/releases/tag/v8.0.0)। APK signature verification সফল হয়েছে; Actions run [#49610846540](https://github.com/HasibApps/apk-05/actions/runs/49610846540)-এ build ও upload সম্পন্ন হয়েছে।
