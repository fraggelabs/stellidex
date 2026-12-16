<p align="center">
  <img src="branding/featureGraphic.png" alt="Stellidex – Stargazing &amp; astrophotography planner" width="100%" />
</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.stellidex.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Ffraggelabs%2Fstellidex%22%2C%22author%22%3A%22fraggelabs%22%2C%22name%22%3A%22Stellidex%22%7D">
    <img src="branding/badge-obtainium.svg" alt="Get it on Obtainium" height="58" />
  </a>
  &nbsp;&nbsp;
  <a href="https://github.com/fraggelabs/stellidex/releases/latest">
    <img src="branding/badge-github-apk.svg" alt="Download Android APK" height="58" />
  </a>
</p>

<p align="center">
  <sub>Android 13+ · GPL-3.0 · Offline-first · Ingen spårning eller Google Play-beroenden</sub>
</p>

---

Fri och öppen stjärnkarta för Android – peka telefonen mot natthimlen och se vad som lyser, eller planera nattens astrofotografering.

- **Stjärnhimlen i realtid (OpenGL ES 3.0):** 8 870 stjärnor (Hipparcos), 88 stjärnbilder, Vintergatan, sol, måne, planeter, Messier-objekt samt satelliter (ISS och Starlink).
- **Fotoläge:** nattens bästa mörka fönster, global molnprognos (MET Norway), månfaskalender, mål (Messier), kamerainställningar med NPF-regeln samt händelser (norrsken/Kp, ISS-passager, meteorsvärmar) med valfria notiser.
- **Gjord för mörker:** alltid mörkt Material 3 Expressive-gränssnitt, 16 färgteman, 7 appikoner och ett riktigt rött nattläge som bevarar mörkerseendet.
- **Integritetsvänlig och helt FOSS:** inget konto, ingen spårning, inga annonser och inga Google Play-beroenden. Fungerar offline (nät används bara för satellitbanor, molnprognos och Kp-index).
- **Språk:** svenska och engelska.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Stjärnhimlen i realtid" width="23%" />
  &nbsp;
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" alt="Faktakort med 3D-planet" width="23%" />
  &nbsp;
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" alt="Fotoläge och molnprognos" width="23%" />
  &nbsp;
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" alt="Inställningar och teman" width="23%" />
</p>

## Installation

1. **Obtainium (rekommenderat – automatiska uppdateringar):** Tryck på **Get it on Obtainium**-knappen ovan på din Android-enhet, eller lägg till `https://github.com/fraggelabs/stellidex` manuellt i [Obtainium](https://github.com/ImranR98/Obtainium).
2. **Direkt APK:** Hämta senaste signerade `Stellidex-v*.apk` (och kontrollera valfritt `SHA256SUMS.txt`) under [GitHub Releases](https://github.com/fraggelabs/stellidex/releases/latest).

## Moduler

| Mapp | Innehåll |
|---|---|
| `app` | Själva appen: himmel, fotoläge, tema, inställningar och notiser |
| `core-astro` | Astronomiberäkningar, SGP4, natt- och fotoverktyg (ren Kotlin) |
| `core-catalog` | Läser den binära stjärn-, stjärnbilds- och ortkatalogen |
| `core-sensors` | Telefonens riktning med Androids inbyggda sensorer (`SensorManager`) |
| `core-render` | Ritar himlen med OpenGL ES 3.0 |
| `core-data` | Plats (`LocationManager`), inställningar, MET Norway, CelesTrak och NOAA |
| `baselineprofile` | Generering av Baseline Profile för snabb kallstart |
| `tools-catalogbuilder` | Verktyg som bygger appens datafiler – följer inte med i appen |

## Bygga och testa

Kräver JDK 25 (t.ex. Android Studios JBR eller Temurin 25) och Android SDK 37 (`minSdk = 33`).

```bash
# Enhetstester
./gradlew :core-astro:test :core-catalog:test :core-data:test :core-render:test :core-sensors:test :app:testDebugUnitTest

# Bygg debug- och release-APK
./gradlew :app:assembleDebug :app:assembleRelease
```

För att signera en release-APK lokalt sätts miljövariablerna `RELEASE_KEYSTORE_FILE`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` och `RELEASE_KEY_PASSWORD`.

### Bygga om katalogdatan

Behövs bara om något i `tools-catalogbuilder/data` ändras (t.ex. `names.csv`):

```bash
./gradlew :tools-catalogbuilder:run
```

Verktyget genererar `stars.bin`, `constellations.bin`, `names_sv.tsv` och `names_en.tsv` till `app/src/main/assets`.

## Licens och datakällor

Stellidex källkod är licensierad under **GNU General Public License v3.0** – se [LICENSE](LICENSE).

Samtliga datakällor, källhänvisningar och tredjepartslicenser (inklusive ESA Hipparcos/Gaia under `CC BY-NC 3.0 IGO`, Stellarium under `CC BY-SA`, MET Norway, GeoNames och Solar System Scope under `CC BY 4.0`) dokumenteras i [LICENSES.md](LICENSES.md).
