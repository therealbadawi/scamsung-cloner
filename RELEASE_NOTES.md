# Scamsung Cloner v2.0.0

**Package:** `com.badawi.clone`  
**Version:** `2.0.0` (`versionCode: 200`)  
**Min SDK:** Android 8.0 (API 26) | **Target SDK:** Android 15 (API 35)  
**ABI:** `arm64-v8a` (includes native Rust core `libdual_apps_core.so`)

## What's New (English)
- **Kotlin + Rust Hybrid Core**: Zero-regex native parsing (`pm list users`, `pm list packages`, `pm path`, session IDs) and POSIX shell quoting compiled with LTO.
- **Direct Shizuku Execution**: Instant connection via Shizuku without root or PC ADB.
- **Launch Dual Apps**: Launch any launchable Dual-installed app directly from the app detail sheet (`am start --user <id>`).
- **Material 3 Expressive + Google Sans**: Live System Dynamic palette support, persistent accent presets (`Violet`, `Emerald`, `Amber`, `Rose`), and Android 13+ themed monochrome icon.
- **Split APK Support**: Automatically stages `base.apk` and all split APKs with a live command console.

## ما الجديد (العربية)
- **نواة هجينة Kotlin + Rust**: تحليل سريع لمخرجات `pm` بدون Regex مع تنسيق آمن لأوامر الـ Shell.
- **تشغيل مباشر عبر Shizuku**: اتصال فوري بدون روت أو كمبيوتر.
- **تشغيل التطبيقات المستنسخة مباشرة**: زر `Launch` لفتح أي تطبيق مستنسخ في مستخدم Dual Messenger.
- **تصميم Material 3 Expressive + خط Google Sans**: دعم الألوان الديناميكية للنظام، حفظ اللون المختار، وأيقونة متوافقة مع ثيمات أندرويد 13+.
- **دعم Split APKs**: نسخ وتثبيت جميع ملفات الـ APK تلقائيًا مع سجل أوامر حي.
