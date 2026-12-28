# FilterTrack

**Mobile web reachability for Android · رابط فارسی · by Firstham**

FilterTrack checks whether three websites respond over mobile data. It compares IPv4 and IPv6, keeps a local history and explains where a request stopped. A failed request alone does not establish censorship. FilterTrack does not create a VPN. Only the explicitly confirmed airplane-mode feature changes radio state.

[فارسی](../README.md) · [Download v1.3.0](https://github.com/hamvex/FilterTrack/releases/tag/v1.3.0) · [Privacy and methodology](privacy.md)

<p align="center">
<img src="home.png" width="31%" alt="Test results and interactive history chart">
<img src="analytics.png" width="31%" alt="Comparison of distinct connections">
<img src="guide.png" width="31%" alt="In-app Persian guide">
</p>

Screenshots use simulated measurements. No user reports are included in this repository.

## Get started

1. On Android 10 or later, use mobile data with Wi-Fi and VPN off. The basic test works without granting location or phone access.
2. Open the app and tap «شروع تست». Read the destination disclosure before starting. Keep the app visible until the test finishes.
3. Tap a website for a plain-language explanation, or select IPv4 or IPv6 and tap a chart point to inspect a previous result.
4. «پایش خودکار» enables optional foreground checks on network changes or after a selected interval. Repeated tests consume mobile data.

## What's new in 1.3.0

The globe is dim when no current result is available, blue during a test, muted red for zero successes and amber for partial reachability. Only 3 of 3 successful targets and a successful reference on the selected IP family light it up. Reopening the app or changing connections requires a new measurement.

Tap «پایش خودکار» to choose a foreground session. One option lets you change networks yourself from Quick Settings. The other uses [Shizuku 13+](https://shizuku.rikka.app/guide/setup/) with explicit user approval and phone access for checking call state. Both test the current connection before anything else. The automatic option waits eight seconds after a valid incomplete result, briefly enables airplane mode and waits for a different, stable mobile connection. It stops on success, cancellation, loss of foreground, unavailable controls, errors, timeout or ten cycles. It does not disable a working data connection on success.

**Experimental device feature.** Airplane mode affects all SIMs and may interrupt calls, messages, hotspots or other network use. Check the system tile manually after an interruption. Some Android builds restrict the shell command. Shizuku access is powerful. Grant it only to builds you trust and revoke it from Shizuku when finished. A new public IP is never guaranteed.

## Build

The Java app uses SDK 35. The Shizuku API client is bundled. The Shizuku service is optional. Its application ID remains `dev.netlens.mobile` for continuity with the NetLens test builds. A matching signing certificate is also required to update an existing installation. The private signing key and local reports are intentionally excluded.

### Android Studio or Gradle

Install a full JDK 17, Android SDK platform 35, and Android build tools. Open the repository root in Android Studio or use the included Gradle 8.9 wrapper. The initial build needs access to Google Maven and Maven Central.

```powershell
.\gradlew.bat :app:assembleDebug
```

On Linux and macOS use `./gradlew :app:assembleDebug`. The debug APK goes to `app/build/outputs/apk/debug/`. Locally signed debug builds do not share the distributed test certificate.

### Standalone SDK build on Linux

With JDK 17 or 21, zip, SDK platform 35 and Build Tools 35.0.0 installed, set ANDROID_HOME and run

```bash
bash tools/build-apk.sh
```

This produces `build/standalone/FilterTrack-unsigned.apk`. Sign with your own key before installation. Keep signing credentials outside the repository. The test APK was built via this route.

### Tests

Use JDK 17 or later and a local copy of org.json 20240303. The loopback TLS test creates a temporary local certificate. The Android test double lives outside the app source set.

```bash
bash tests/run.sh /absolute/path/to/json-20240303.jar
```

## Credits

Vazirmatn by the Vazirmatn Project Authors, distributed under the [SIL Open Font License](../app/src/main/assets/OFL.txt). The globe uses [Natural Earth 1:110m land](https://www.naturalearthdata.com/downloads/110m-physical-vectors/110m-land/). Regenerate the point asset with `python3 tools/project_land.py ne_110m_land.geojson app/src/main/assets/globe.dat`. Site identifiers refer to their respective services. There is no affiliation with the tested sites.


The included libraries in `libs/` are the original classes.jar entries from the Maven Central artifacts `dev.rikka.shizuku:{api,aidl,provider,shared}:13.1.5`. The provider and permission declarations are included in AndroidManifest.xml. See [Shizuku API](https://github.com/RikkaApps/Shizuku-API), [MIT license](../app/src/main/assets/Shizuku-LICENSE.txt) and [checksums](../libs/SHA256SUMS). RadioCycleTest exercises simulated state changes only. Check device compatibility before relying on automatic operation.
