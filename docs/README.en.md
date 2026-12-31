# Build FilterTrack 1.5.2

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
