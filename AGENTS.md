# Command-line Android build (macOS / Apple Silicon)

This project can be built without Android Studio. Use the checked-in Gradle wrapper; do not install or invoke a global `gradle` command.

## Required versions

- JDK 21
- Android SDK Platform 36
- Android SDK Build-Tools 36.0.0
- Android SDK Platform-Tools
- Gradle Wrapper 9.4.1 (included in the repository)

No NDK or CMake installation is required.

## One-time setup

```zsh
brew install openjdk@21
brew install --cask android-commandlinetools

export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="/opt/homebrew/share/android-commandlinetools"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

yes | sdkmanager --sdk_root="$ANDROID_HOME" --licenses
sdkmanager --sdk_root="$ANDROID_HOME" --install \
  "platform-tools" \
  "platforms;android-36" \
  "build-tools;36.0.0"
```

Create the ignored local SDK mapping once:

```properties
# local.properties
sdk.dir=/opt/homebrew/share/android-commandlinetools
```

## Build and test

```zsh
env \
  JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
  ANDROID_HOME="/opt/homebrew/share/android-commandlinetools" \
  ./gradlew --no-daemon --console=plain :app:testDebugUnitTest :app:assembleDebug
```

The Debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Network proxy note

Gradle does not automatically inherit the macOS system proxy. If dependency downloads fail with a TLS handshake error, check the active proxy with `scutil --proxy` and pass its host and port to every JVM in the build. For example, this Mac used `127.0.0.1:7890`:

```zsh
env \
  JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
  ANDROID_HOME="/opt/homebrew/share/android-commandlinetools" \
  JAVA_TOOL_OPTIONS="-Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=7890 -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=7890" \
  ./gradlew --no-daemon --console=plain :app:testDebugUnitTest :app:assembleDebug
```

Do not weaken TLS verification or replace the official Maven repositories with an untrusted public mirror.

## Verified result

The setup and proxy-aware build above completed successfully on 2026-08-01. The generated Debug APK passed `apksigner verify --verbose` with APK Signature Scheme v2.
