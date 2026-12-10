#!/usr/bin/env bash
set -euo pipefail
source dist/apk-info.env
REPO_URL="${GITHUB_SERVER_URL:-https://github.com}/${GITHUB_REPOSITORY}"
DL="$REPO_URL/releases/download/$TAG"
WHATS_NEW=$(awk -v tag="## $TAG" '$0 ~ tag { on=1; next } /^## / { if (on) exit } on' CHANGELOG.md)
{
  echo "## 📚 PDF Library — $TAG"
  echo
  echo "HSC শিক্ষার্থীদের জন্য বিষয়ভিত্তিক বই ও গাইড, অনলাইন/অফলাইন PDF এবং নোটস অ্যাপ।"
  echo
  echo "### 🆕 এই রিলিজে"
  echo
  if [ -n "$WHATS_NEW" ]; then echo "$WHATS_NEW"; else echo "PDF Library v-08.zip থেকে v8.0.0 হিসেবে তৈরি করা হয়েছে।"; fi
  echo
  echo "### ⬇️ ডাউনলোড"
  echo
  echo "- [**Signed release APK — সাধারণ ব্যবহারের জন্য**]($DL/$REL_NAME) · $SIZE"
  echo "- [Debug APK — টেস্টিংয়ের জন্য]($DL/$DBG_NAME) · $DBG_SIZE"
  echo
  echo "### 🔐 APK তথ্য"
  echo
  echo "| | |"
  echo "| --- | --- |"
  echo "| Version | $VERSION_NAME (versionCode $VERSION_CODE) |"
  echo "| Package | \`$APP_ID\` |"
  echo "| Android | Android 7.0+ (API $MIN_SDK), target API $TARGET_SDK |"
  echo "| SHA-256 | \`$SHA256\` |"
  echo "| Signing certificate SHA-256 | \`$CERT\` |"
  echo "| Build | GitHub Actions · commit [\`${GITHUB_SHA:0:7}\`]($REPO_URL/commit/$GITHUB_SHA) |"
  echo
  echo "> ⚠️ v8.0.0 একটি নতুন PDF Library signing key দিয়ে সাইন করা। v7.0.0 পুরোনো key-তে সাইন করা থাকলে Android সরাসরি update হতে দেবে না—পুরোনো অ্যাপ uninstall করে v8.0.0 install করুন। আগে ডাটা backup নিন। ভবিষ্যৎ v8+ update একই নতুন key দিয়ে sign হবে।"
  echo
  echo "### ✨ প্রধান ফিচার"
  echo
  cat <<'FEATURES'
- **HSC ও গাইড লাইব্রেরি** — HSC QB, ACS Compact, বিজ্ঞান বিভাগের বই, পাঞ্জেরী, রয়েল, Parallel Text, লেকচার ও ACS Cycle-এর মতো বিভাগ/ক্যাটাগরি।
- **বিষয়ভিত্তিক কনটেন্ট** — বাংলা, ইংরেজি, ICT, পদার্থবিজ্ঞান, রসায়ন, জীববিজ্ঞান ও উচ্চতর গণিত; প্রথম ও দ্বিতীয় পত্র আলাদা করে সাজানো।
- **PDF ডাউনলোড ও অফলাইনে পড়া** — ব্যাকগ্রাউন্ড ডাউনলোড, অগ্রগতি/নোটিফিকেশন, ডাউনলোড বাতিল এবং অফলাইন লাইব্রেরি।
- **অনলাইন ও অফলাইন PDF রিডার** — ডাউনলোডের আগে অনলাইন প্রিভিউ, অফলাইনে পড়া এবং জুম কন্ট্রোল।
- **বুকমার্ক ও পড়ার অবস্থা** — গুরুত্বপূর্ণ PDF পিন/বুকমার্ক, সম্পন্ন বা বাকি হিসেবে চিহ্নিত করা।
- **ব্যক্তিগত নোটস** — বিষয়ভিত্তিক নোট সংরক্ষণ।
- **অ্যাডমিন টুলস** — PDF যোগ/এডিট/মুছুন, লিংক ও শিরোনাম ম্যাপিং এবং কনটেন্ট ব্যবস্থাপনা।
- **থিম ও বড় স্ক্রিন** — লাইট/ডার্ক/সিস্টেম থিম এবং ট্যাবলেটের জন্য অভিযোজিত লেআউট।
FEATURES
  echo
  echo "### 📲 ইনস্টল"
  echo
  echo "Release APK ডাউনলোড করে Android-এ ইনস্টল করুন। Unknown apps অনুমতি চাইলে ইনস্টলারের জন্য Allow দিন।"
} > dist/release-notes.md
