# Stellidex

Fri och öppen stjärnkarta för Android – peka telefonen mot natthimlen och se vad som lyser, eller planera nattens astrofotografering.

- **Stjärnhimlen i realtid (OpenGL ES 3.0):** 8 870 stjärnor (Hipparcos), 88 stjärnbilder, Vintergatan, sol, måne, planeter, Messier-objekt samt satelliter (ISS och Starlink).
- **Fotoläge:** nattens bästa mörka fönster, global molnprognos (MET Norway), månfaskalender, mål (Messier), kamerainställningar med NPF-regeln samt händelser (norrsken/Kp, ISS-passager, meteorsvärmar) med valfria notiser.
- **Gjord för mörker:** alltid mörkt Material 3 Expressive-gränssnitt, 16 färgteman, 7 appikoner och ett riktigt rött nattläge som bevarar mörkerseendet.
- **Integritetsvänlig och helt FOSS:** inget konto, ingen spårning, inga annonser och inga Google Play-beroenden. Fungerar offline (nät används bara för satellitbanor, molnprognos och Kp-index).
- **Språk:** svenska och engelska.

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

### Bygga om katalogdatan

Behövs bara om något i `tools-catalogbuilder/data` ändras (t.ex. `names.csv`):

```bash
./gradlew :tools-catalogbuilder:run
```

Verktyget genererar `stars.bin`, `constellations.bin`, `names_sv.tsv` och `names_en.tsv` till `app/src/main/assets`.

## Licens och datakällor

Stellidex källkod är licensierad under **GNU General Public License v3.0** – se [LICENSE](LICENSE).

Samtliga datakällor, källhänvisningar och tredjepartslicenser (inklusive ESA Hipparcos/Gaia under `CC BY-NC 3.0 IGO`, Stellarium under `CC BY-SA`, MET Norway, GeoNames och Solar System Scope under `CC BY 4.0`) dokumenteras i [LICENSES.md](LICENSES.md).
