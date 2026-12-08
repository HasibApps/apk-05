// HSC गाइड / HSC Guide — v6.0.0
//
// Release বিল্ডে minify বন্ধ (app/build.gradle.kts), তাই এই ফাইলটি এখন শুধু
// ভবিষ্যতে R8 চালু করলে রেফ্লেকশন-নির্ভর ক্লাস বাঁচানোর জন্য রাখা হয়েছে।
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.hasib.guide.** { *; }
