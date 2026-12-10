import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.Properties

// PDF Library (HSC গাইড) — v7.0.0
//
// সোর্স: "PDF Library v-08.zip" (AI Studio প্রজেক্ট)। namespace/applicationId
// রাখা হয়েছে পুরনো `com.hasib.guide` — একই প্যাকেজ + একই সাইনিং কী + বড়
// versionCode থাকায় ব্যবহারকারী v6.0.0 আনইনস্টল না করেই v7.0.0 আপডেট করতে পারবেন।
plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

// ---- Release signing ------------------------------------------------------
// The keystore is read from, in order:
//   1. signing.properties (repo root)  — storeFile / storePassword / keyAlias / keyPassword
//   2. environment variables           — SIGNING_STORE_FILE, SIGNING_STORE_PASSWORD, ...
//   3. the keystore committed at signing/hscguide-release.p12
// v1.0.0 থেকে v6.0.0 পর্যন্ত প্রতিটি রিলিজ এই কী দিয়ে সাইন করা; v7.0.0-ও একই কী।
// GitHub Actions-এ কোনো secret নেই, তাই (3) ব্যবহার হয়।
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
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    // পুরনো HSC গাইড (v1.0.0 … v6.0.0)-এর প্যাকেজই থাকছে, তাই আপডেট ইনস্টল হবে।
    applicationId = "com.hasib.guide"
    // minSdk 24 (Android 7.0): সোর্স অনুযায়ী; v6 (minSdk 26) চালানো ডিভাইসেও আপডেট হবে।
    minSdk = 24
    targetSdk = 36
    // v6.0.0-এ versionCode 7 — তাই v7.0.0-এ ৮, আপডেট ইনস্টল হবে।
    versionCode = 8
    versionName = "7.0.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    // ডিবাগের জন্য AGP-এর ডিফল্ট debug keystore ব্যবহার হয় (repo-তে
    // debug.keystore কমিট করা নেই; AI Studio-এর debugConfig এখানে লাগে না)।
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    viewBinding = true
    buildConfig = true
  }

  testOptions { unitTests { isIncludeAndroidResources = true } }

  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }

  // CI-তে lint বিল্ড আটকাবে না (v6 থেকে যে আচরণ ছিল সেটাই)।
  lint {
    abortOnError = false
    checkReleaseBuilds = false
  }
}

secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

dependencies {
  implementation(libs.androidx.appcompat)
  implementation(libs.google.material)
  implementation(libs.androidx.constraintlayout)
  implementation(libs.androidx.recyclerview)
  implementation(libs.androidx.fragment.ktx)
  implementation(libs.androidx.activity.ktx)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.ktx)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)

  // Unused template dependencies are commented out to reduce APK size and build time:
  // implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.compose.material.icons.core)
  // implementation(libs.androidx.compose.material.icons.extended)
  // implementation(libs.androidx.compose.material3)
  // implementation(libs.androidx.compose.ui)
  // implementation(libs.androidx.compose.ui.graphics)
  // implementation(libs.androidx.compose.ui.tooling.preview)
  // implementation(libs.androidx.lifecycle.runtime.compose)
  // implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.retrofit)

  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
}
