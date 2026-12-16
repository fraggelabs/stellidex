<p align="center">
  <img src="branding/featureGraphic.png" alt="Stellidex – Stargazing &amp; astrophotography planner" width="100%" />
</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.stellidex.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Ffraggelabs%2Fstellidex%22%2C%22author%22%3A%22fraggelabs%22%2C%22name%22%3A%22Stellidex%22%7D"><img src="branding/badge-obtainium.svg" alt="Get it on Obtainium" width="232" height="66" /></a>
  <a href="https://github.com/fraggelabs/stellidex/releases/latest"><img src="branding/badge-github-apk.svg" alt="Download Android APK" width="232" height="66" /></a>
</p>

<p align="center">
  <sub>Android 13+ · GPL-3.0 · Offline-first · No tracking or Google Play dependencies</sub>
</p>

---

Free and open-source star map for Android — point your phone at the night sky to identify what is shining above, or plan tonight's astrophotography session.

- **Real-time sky map (OpenGL ES 3.0):** 8,870 stars (Hipparcos), 88 constellations, the Milky Way, Sun, Moon, planets, Messier deep-sky objects, and satellites (ISS and Starlink).
- **Photo planner:** tonight's best dark window, global cloud forecast (MET Norway), Moon phase calendar, Messier targets, NPF rule camera settings, and upcoming events (aurora/Kp index, ISS passes, meteor showers) with optional notifications.
- **Built for darkness:** always-dark Material 3 Expressive interface, 16 color themes, 7 app icons, and a true red night vision mode that preserves dark adaptation.
- **Privacy-friendly & 100% FOSS:** no account, no tracking, no ads, and no Google Play dependencies. Works offline (network is only used for satellite orbits, cloud forecasts, and Kp index).
- **Languages:** English and Swedish.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Real-time night sky map" width="24%" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" alt="Planet fact sheet with 3D globe" width="24%" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" alt="Astrophotography planner and cloud forecast" width="24%" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" alt="Settings and color themes" width="24%" />
</p>

## Installation

1. **Obtainium (recommended — automatic updates):** Tap the **Get it on Obtainium** button above on your Android device, or add `https://github.com/fraggelabs/stellidex` manually in [Obtainium](https://github.com/ImranR98/Obtainium).
2. **Direct APK:** Download the latest signed `Stellidex-v*.apk` (and optionally verify `SHA256SUMS.txt`) from [GitHub Releases](https://github.com/fraggelabs/stellidex/releases/latest).

## Modules

| Directory | Contents |
|---|---|
| `app` | Main Android application: sky view, photo planner, themes, settings, and notifications |
| `core-astro` | Astronomy calculations, SGP4 propagation, night and photo planning tools (pure Kotlin) |
| `core-catalog` | Reader for the binary star, constellation, and location catalogs |
| `core-sensors` | Device orientation using Android's built-in sensors (`SensorManager`) |
| `core-render` | Real-time sky rendering with OpenGL ES 3.0 |
| `core-data` | Location (`LocationManager`), preferences, MET Norway, CelesTrak, and NOAA |
| `baselineprofile` | Baseline Profile generation for fast cold starts |
| `tools-catalogbuilder` | Offline build tool that generates catalog data files — not bundled in the app |

## Building and testing

Requires JDK 25 (e.g. Android Studio's JBR or Temurin 25) and Android SDK 37 (`minSdk = 33`).

```bash
# Unit tests
./gradlew :core-astro:test :core-catalog:test :core-data:test :core-render:test :core-sensors:test :app:testDebugUnitTest

# Build debug and release APKs
./gradlew :app:assembleDebug :app:assembleRelease
```

To sign a release APK locally, set the environment variables `RELEASE_KEYSTORE_FILE`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD`.

### Rebuilding the catalog data

Only needed if files under `tools-catalogbuilder/data` are modified (for example `names.csv`):

```bash
./gradlew :tools-catalogbuilder:run
```

This generates `stars.bin`, `constellations.bin`, `names_sv.tsv`, and `names_en.tsv` into `app/src/main/assets`.

## License and data sources

Stellidex's source code is licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE).

All data sources, attributions, and third-party licenses (including ESA Hipparcos/Gaia under `CC BY-NC 3.0 IGO`, Stellarium under `CC BY-SA`, MET Norway, GeoNames, and Solar System Scope under `CC BY 4.0`) are documented in [LICENSES.md](LICENSES.md).
