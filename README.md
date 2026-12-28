# متن‌نگار (MatnNegar)

ویرایشگر و پردازشگر هوشمند متن ساختاریافته — کاملاً آفلاین.

## ساخت APK با GitHub Actions

پس از آپلود فایل‌ها به شاخه `main`:

1. به تب **Actions** برو
2. اجرای **Build APK** را ببین (سبز = موفق)
3. روی اجرا کلیک کن → پایین صفحه **Artifacts** → `matnnegar-debug.zip` را دانلود کن
4. استخراج → `app-debug.apk` → نصب روی گوشی

## ساخت محلی

Android Studio (JDK 17) → Build > Build APK(s)

## مشخصات

- پکیج: `com.matnnegar.app`
- حداقل اندروید: 8.0 (API 26)
- AGP: 8.9.2
- Kotlin: 2.0.21
- JDK: 17