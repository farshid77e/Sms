# یادداشت‌های بیلد SMS Nova

این پروژه با Kotlin و Jetpack Compose ساخته شده است. پکیج `com.smsnova.messenger`، نسخه پایهٔ آپلودشده `2.0.64`، `versionCode 98`؛ تغییرات این بسته `2.0.65`، `versionCode 99`، `compileSdk 35`، `targetSdk 35`، `minSdk 24`.

## ابزارهای نصب‌شده در این محیط

| ابزار | مسیر |
|---|---|
| JDK 17 (Eclipse Temurin 17.0.21.1+2) | `/workspace/homes/6afecb41e0bc5fc3b8864ca0/tools/jdk17` |
| Android SDK | `/workspace/homes/6afecb41e0bc5fc3b8864ca0/android-sdk` |
| commandline-tools (نسخه 12.0) | `<SDK>/cmdline-tools/latest` |
| platform-tools | `<SDK>/platform-tools` |
| platforms;android-35 | `<SDK>/platforms/android-35` |
| build-tools;35.0.0 | `<SDK>/build-tools/35.0.0` |

`local.properties` در ریشه به همین SDK اشاره می‌کند (`sdk.dir=.../android-sdk`). این فایل در گیت نیست.

## فرمان بیلد

در ریشهٔ پروژه، با `JAVA_HOME` و `ANDROID_HOME` زیر:

```bash
export JAVA_HOME=/workspace/homes/6afecb41e0bc5fc3b8864ca0/tools/jdk17
export ANDROID_HOME=/workspace/homes/6afecb41e0bc5fc3b8864ca0/android-sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew testDebugUnitTest assembleDebug assembleRelease verifyReleaseApk
```

- Gradle از wrapper خود پروژه استفاده می‌کند (نسخه 9.7.0). AGP نسخه 8.7.0، Kotlin نسخه 1.9.24.
- امضای release از `app/nova-release.jks` و مقدارهای `NOVA_STORE_PASSWORD`، `NOVA_KEY_ALIAS` و `NOVA_KEY_PASSWORD` در `gradle.properties` می‌آید. این دو فایل در گیت نیستند.
- `verifyReleaseApk` باید بعد از `assembleRelease` اجرا شود و APK را در `app/build/outputs/apk/release/` می‌جوید.
- برای بررسی تنظیم Gradle: `./gradlew help` (با همان `JAVA_HOME`).

## اگر محیط از نو ساخته شد

پوشه‌های `tools/` و `android-sdk/` بیرون از پروژه هستند. اگر پاک شدند، دوباره نصب کن:

```bash
# JDK 17
mkdir -p "$HOME/tools/jdk17"
curl -sL -o /tmp/jdk17.tar.gz "https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.21.1%2B2/OpenJDK17U-jdk_x64_linux_hotspot_17.0.21.1_2.tar.gz"
tar -xzf /tmp/jdk17.tar.gz --strip-components=1 -C "$HOME/tools/jdk17"

# Android commandline-tools
mkdir -p "$HOME/android-sdk/cmdline-tools/latest"
curl -sL -o /tmp/cmdtools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip -q /tmp/cmdtools.zip -d /tmp/cmdtools-x
mv /tmp/cmdtools-x/cmdline-tools/* "$HOME/android-sdk/cmdline-tools/latest/"

# بسته‌های SDK
export JAVA_HOME="$HOME/tools/jdk17"
yes | "$HOME/android-sdk/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$HOME/android-sdk" --licenses
"$HOME/android-sdk/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$HOME/android-sdk" \
  "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

بعد `local.properties` را با مسیر درست SDK به‌روز کن.


## تغییرات بستهٔ 2.0.65
- Room schema از 11 به 12 ارتقا یافت؛ `MIGRATION_11_12` فقط جدول رویدادهای تشخیص اسپم و ایندکس‌ها را می‌سازد.
- نسخهٔ برنامه 2.0.65 / versionCode 99 است.
- پیش از Build باید `testDebugUnitTest` و سپس `assembleDebug` و `assembleRelease` اجرا شوند.
- فایل keystore و رمزهای امضای release در ZIP سورس موجود نیستند؛ Build امضاشده فقط در محیط دارای secrets قابل انجام است.
