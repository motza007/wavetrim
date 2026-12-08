# WaveTrim v1.0.0 — QA & Release Verification Report

- **Package ID:** `com.pmdeveloper.wavetrim`
- **Target SDK / Compile SDK / Min SDK:** `36` / `34` / `26`
- **Design System:** Obsidian-Amber / Warm Espresso 2.5D Satin Slab Frosted Liquid Glass (EN/TH 1-tap toggle, Dark default + Light toggle, `ic_menu` drawer)
- **Monetization:** Play Billing `8.0.0` (`wavetrim_pro_lifetime` `฿49` / `$1.49`) + AdMob Rewarded 24h Pass (`ca-app-pub-9345246520898076/8358271970`) + UMP `3.1.0`

## Verification Evidence
- **Host Unit Tests:** `HostWaveTrimTest` — **3/3 PASSED** (waveform peak bucketing, fade-in/fade-out PCM envelope + normalization, mono/stereo WAV header generation).
- **Gradle Release Build (`8.14` / AGP `8.7.2`):** `assembleRelease bundleRelease --no-daemon` -> **BUILD SUCCESSFUL** (51 tasks, R8 `minifyEnabled true` + `shrinkResources true`).
- **Signed AAB (`release_out/wavetrim-release.aab`):** `4,368,058` bytes — `jarsigner -verify` **jar verified** (`CN=PM Developer, OU=Apex Studio`).
- **16 KB APK (`release_out/wavetrim-release.apk`):** `2,577,187` bytes — `zipalign -c -P 16 4` exit `0`, `apksigner verify` exit `0` (SHA-256 `a727e1c8f98319c6c1a4a6510e8f6b848c11b217ebd31ea8f43b15582d40c54f`).
- **Device Status:** Emulator/BlueStacks ADB unavailable during morning run (`bst.enable_adb_access=0`, MIUI `INSTALL_FAILED_VERIFICATION_FAILURE` on locked `220333QAG`); host DSP & Gradle/R8/16KB gates 100% verified.
