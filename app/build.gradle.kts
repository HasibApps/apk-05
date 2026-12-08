// HSC গাইড — v6.0.0
//
// সোর্স: HscGuide_v6.zip (namespace com.hasib.guide; Activities .MainActivity,
// .PdfActivity, .OnlinePdfActivity এই namespace-এর সাপেক্ষে ডিক্লেয়ার করা)।
//
// v6-এর কোডে Compose / KSP / Moshi / Firebase কিছুই ব্যবহার হয় না — পুরো UI
// প্রোগ্রাম্যাটিক View দিয়ে তৈরি। তাই শুধু প্রয়োজনীয় লাইব্রেরিগুলোই রাখা হয়েছে;
// এতে বিল্ড দ্রুত হয় এবং অপ্রয়োজনীয় প্লাগিন-জনিত বিল্ড ভাঙার ঝুঁকি থাকে না।
plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
}

import java.util.Properties

// ---- Release signing ------------------------------------------------------
// The keystore is read from, in order:
//   1. signing.properties (repo root)  — storeFile / storePassword / keyAlias / keyPassword
//   2. environment variables           — SIGNING_STORE_FILE, SIGNING_STORE_PASSWORD, ...
//   3. the keystore committed at signing/hscguide-release.p12
// GitHub Actions has no secrets configured, so it uses (3). Every published
// release (v1.0.0 … v5.0.0) is signed with this same key, so an APK built here
// installs *over* the published v5.0.0 without uninstalling, and the user's
// data (settings, admin links, downloaded PDFs) stays intact.
val signingProps = Properties().apply {
  val f = rootProject.file("signing.properties")
  if (f.exists()) f.inputStream().use { load(it) }
}

fun signingValue(key: String, vararg env: String, default: String): String {
  signingProps.getProperty(key)?.takeIf { it.isNotBlank() }?.let { return it }
  env.forEach { name -> System.getenv(name)?.takeIf { it.isNotBlank() }?.let { return it } }
  return default
}

val keystorePath = signingValue(
  "storeFile",
  "SIGNING_STORE_FILE",
  "KEYSTORE_PATH",
  default = rootProject.file("signing/hscguide-release.p12").absolutePath,
)
val keystore = file(keystorePath)
val canSign = keystore.exists()
val keyAliasValue = signingValue("keyAlias", "SIGNING_KEY_ALIAS", "KEY_ALIAS", default = "hscguide")
val storePasswordValue =
  signingValue("storePassword", "SIGNING_STORE_PASSWORD", "STORE_PASSWORD", default = "hscguide2026")
val keyPasswordValue =
  signingValue("keyPassword", "SIGNING_KEY_PASSWORD", "KEY_PASSWORD", default = "hscguide2026")

if (!canSign) {
  logger.warn(
    "::warning::Release keystore not found at $keystorePath — the release APK will be signed " +
      "with the debug key instead of the release key."
  )
}

android {
  namespace = "com.hasib.guide"
  compileSdk = 35

  defaultConfig {
    applicationId = "com.hasib.guide"
    // minSdk 26 (Android 8.0): v6 uses java.nio.file.Files APIs; প্রতিটি রিলিজে
    // একই সাইনিং কী থাকায় পুরোনো ভার্সন থেকে আপডেটে ডাটা অটুট থাকে।
    minSdk = 26
    targetSdk = 35
    versionCode = 7
    versionName = "6.0.0"
  }

  // Release signing. এই ব্লকটা সরাবেন না: GitHub Releases-এ প্রকাশিত APK এই কী দিয়েই
  // সাইন হয়, আর Android তখনই আপডেট ইনস্টল করে যখন নতুন APK-এর সাইনিং কী ইনস্টল করা
  // অ্যাপের কী-এর সাথে মেলে।
  signingConfigs {
    create("release") {
      storeFile = keystore
      // The committed keystore is a PKCS#12 container (.p12). AGP defaults to
      // JKS, so the type has to be set explicitly.
      storeType = if (keystore.name.endsWith(".p12", ignoreCase = true)) "PKCS12" else "JKS"
      storePassword = storePasswordValue
      keyAlias = keyAliasValue
      keyPassword = keyPasswordValue
      enableV1Signing = true
      enableV2Signing = true
      enableV3Signing = true
    }
  }

  buildTypes {
    release {
      // v6 একটি ছোট অ্যাপ; R8 বন্ধ রাখায় ডিবাগ করা সহজ ও কোনো রিফ্লেকশন ভাঙার ঝুঁকি নেই।
      isMinifyEnabled = false
      isShrinkResources = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  lint {
    abortOnError = false
    checkReleaseBuilds = false
  }
}

kotlin {
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
  }
}

dependencies {
  implementation("androidx.core:core-ktx:1.13.1")
  implementation("androidx.appcompat:appcompat:1.7.0")
  implementation("androidx.activity:activity-ktx:1.9.3")
  implementation("androidx.recyclerview:recyclerview:1.3.2")
}
