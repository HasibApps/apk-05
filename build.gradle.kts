// HSC গাইড — build script (v6.0.0)
//
// AGP 8.7.3 + Gradle 8.9 + Kotlin 2.0.21: একটি স্থির, বহুল-ব্যবহৃত কম্বিনেশন।
// Gradle 8.9 JDK 17-এ চলে (GitHub Actions-এ setup-java দিয়ে JDK 17 দেওয়া হয়),
// আর AGP 8.7.3 সর্বোচ্চ compileSdk 35 সাপোর্ট করে।
plugins {
  id("com.android.application") version "8.7.3" apply false
  id("org.jetbrains.kotlin.android") version "2.0.21" apply false
}
