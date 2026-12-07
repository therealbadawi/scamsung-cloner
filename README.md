# Scamsung Cloner

Clone any installed Android app into Samsung's **Dual Messenger** profile (e.g. user `95` / `96`) directly on-device using **Shizuku** — no root and no PC required.

Built with **Jetpack Compose**, **Material 3 Expressive**, **Google Sans**, and a **Kotlin + Rust** hybrid native core. Inspired by [Creator54/dual-apps](https://github.com/Creator54/dual-apps).

[العربية](#-العربية-arabic) · [Screenshots](#-screenshots) · [Features](#-features) · [Requirements](#-requirements) · [Build](#-build-from-source)

---

## Screenshots

| App List & Dual Status | App Details & Launch | Settings & Theme Accent |
| :---: | :---: | :---: |
| ![App List](docs/screenshots/home.jpg) | ![App Details](docs/screenshots/detail.jpg) | ![Settings](docs/screenshots/settings.jpg) |

---

## Features

- **Shizuku Powered (No Root / No PC):** Runs `pm path`, staging in `/data/local/tmp`, `pm install-create` / `install-write` / `install-commit`, and `pm uninstall --user <id>` directly through Shizuku.
- **Full Split APK Support:** Automatically resolves and stages `base.apk` and all `split_config.*.apk` files.
- **Direct Dual App Launcher:** Launch any Dual-installed app directly from the detail sheet (`am start --user <id>`).
- **Kotlin + Rust Hybrid Core:** Zero-regex native Rust parser (`dual_apps_core`) for `pm list users`, `pm list packages`, `pm path`, session ID extraction, byte formatting, and POSIX shell quoting.
- **Material 3 Expressive + Google Sans:** Dynamic system palette support, persistent accent presets (`System Dynamic`, `Violet`, `Emerald`, `Amber`, `Rose`), and Android 13+ monochrome themed icon.
- **Live Command Console:** Inspect and copy every shell command and output in real time.

## Requirements

- Android 8.0+ (API 26+)
- [Shizuku](https://shizuku.rikka.app/) installed and running (via Wireless Debugging or ADB)
- Samsung **Dual Messenger** initialized (enable Dual Messenger for at least one supported app in *Settings → Advanced features → Dual Messenger* to create the dual user profile)

## Build from Source

1. Build and test the Rust native core:
   ```bash
   cd rust
   cargo test
   cargo build --release --target aarch64-linux-android
   mkdir -p ../app/src/main/jniLibs/arm64-v8a
   cp target/aarch64-linux-android/release/libdual_apps_core.so ../app/src/main/jniLibs/arm64-v8a/
   ```
2. Build the release APK:
   ```bash
   cd ..
   ./gradlew assembleRelease --no-daemon
   ```
   Output: `app/build/outputs/apk/release/app-release.apk`

---

<div dir="rtl">

## العربية (Arabic)

تطبيق **Scamsung Cloner** يتيح لك استنساخ أي تطبيق مثبت على أجهزة سامسونج داخل ملف **Dual Messenger** (المستخدم `95` أو `96`) مباشرة من الهاتف باستخدام **Shizuku** — بدون روت وبدون كمبيوتر.

مبني بـ **Jetpack Compose** و**Material 3 Expressive** وخط **Google Sans** مع نواة هجينة **Kotlin + Rust**، ومستوحى من [Creator54/dual-apps](https://github.com/Creator54/dual-apps).

### المميزات

- **يعمل عبر Shizuku بدون روت أو كمبيوتر:** ينفذ خطوات `pm path` و`pm install-create` / `install-write` / `install-commit` و`pm uninstall --user <id>` مباشرة على الجهاز.
- **دعم كامل لـ Split APKs:** يتعرف تلقائيًا على `base.apk` وجميع ملفات الـ splits ويثبتها معًا.
- **تشغيل التطبيقات المستنسخة مباشرة:** زر `Launch` داخل تفاصيل أي تطبيق مستنسخ لفتحه فورًا في مستخدم Dual Messenger.
- **نواة هجينة Kotlin + Rust:** تحليل سريع لمخرجات `pm` بدون Regex مع حماية وتنسيق أوامر الـ Shell.
- **تصميم Material 3 Expressive + خط Google Sans:** دعم الألوان الديناميكية، ألوان إضافية محفوظة، وأيقونة متوافقة مع ثيمات أندرويد 13+.
- **سجل أوامر حي:** عرض ونسخ جميع الأوامر والنتائج لحظيًا.

### المتطلبات

- أندرويد 8.0 أو أحدث (API 26+)
- تثبيت وتشغيل تطبيق [Shizuku](https://shizuku.rikka.app/) عبر Wireless Debugging أو ADB
- تفعيل **Dual Messenger** لتطبيق واحد على الأقل من إعدادات سامسونج لإنشاء المستخدم الثانوي

</div>

## License

MIT License — see [LICENSE](LICENSE).
