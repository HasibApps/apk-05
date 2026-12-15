# Google Drive Backup setup

Package name : com.pdflibrary
Debug SHA-1  : 7C:DA:B7:6B:DE:0D:C5:35:C4:2D:0B:B0:DF:9D:80:1B:B3:4E:72:D8
(এই SHA-1 টি প্রজেক্টের `debug.keystore` ফাইলের। ফাইলটি বদলাবেন না, তাহলে GitHub Actions-এর APK-তেও একই SHA-1 থাকবে।)

Google Cloud Console:
1. APIs & Services -> Library -> "Google Drive API" -> Enable
2. OAuth consent screen -> Testing মোডে থাকলে Test users-এ আপনার Gmail যোগ করুন
3. Credentials -> Create credentials -> OAuth client ID -> Android
   Package name + উপরের SHA-1 দিন
Scope ব্যবহৃত: https://www.googleapis.com/auth/drive.file
