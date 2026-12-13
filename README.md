# Floating Inst. (Pally build)

A fast floating browser for Android. A link opens in a small overlay window above whatever app you are
in, with its own tabs, drag and resize, maximize and a download manager.

- package: `com.pally.floatinginst`
- minSdk 26, compileSdk/targetSdk 34
- no third-party dependencies (Android framework only)

Built by GitHub Actions: `.github/workflows/build.yml` runs `gradle assembleDebug` on JDK 17 with
Gradle 8.7 and publishes `floating-inst-pally.apk` on the `v1.0.0` release.

This repository is an independent reimplementation for side-by-side installation; it does not
touch the older `floating-inst` repository.
