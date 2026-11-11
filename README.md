# Stellidex

Native Android-app: peka telefonen mot något som lyser på himlen och se vad det är.

Hela planen (arkitektur, etapper, risker) finns i `C:\Users\andre\.claude\plans\pasted-content-id-9cfd-jag-vill-lexical-dusk.md`.
Nuläge: **etapp 0 klar** – projektet bygger, katalogdatan är genererad, appen visar en kontrollskärm.

## Öppna projektet i Android Studio

1. Starta Android Studio → **Open** → välj mappen `stjärnhimmel-claude`.
2. Vänta tills raden "Gradle sync" längst ner är klar (första gången tar det några minuter).
3. Välj enhet i listan högst upp och tryck på den gröna **Run**-pilen.

## Köra på Galaxy S25 och Tab S9+ (görs en gång per enhet)

1. På enheten: **Inställningar → Om telefonen/surfplattan → Programvaruinformation** → tryck sju gånger på **Versionsnummer**. Nu finns menyn *Utvecklaralternativ*.
2. **Inställningar → Utvecklaralternativ** → slå på **USB-felsökning**.
3. Koppla in enheten med USB-kabel och svara **Tillåt** på frågan om felsökning.
4. Enheten dyker upp i enhetslistan i Android Studio. Tryck **Run**.

Trådlöst går också: *Utvecklaralternativ → Trådlös felsökning*, och i Android Studio *enhetslistan → Pair Devices Using Wi-Fi*.

**Vad du ska se i etapp 0:** svart skärm med texten "Stellidex", "Stjärnor i den inbyggda katalogen: 8870", "Stjärnbilder: 88" och solens höjd i Stockholm just nu. Byt systemspråk till engelska så ska texterna bli engelska.

## Mappar

| Mapp | Innehåll |
|---|---|
| `app` | Själva appen: skärmar, tema, navigation |
| `core-astro` | Astronomiberäkningar (ren Kotlin, testas på datorn) |
| `core-catalog` | Läser den inbakade stjärnkatalogen |
| `core-sensors` | Telefonens riktning (etapp 1) |
| `core-render` | Ritar himlen med OpenGL (etapp 1) |
| `core-data` | Nätdata, plats, inställningar (etapp 1–2) |
| `feature-photo` | Fotografläget och betalväggen (etapp 3) |
| `tools-catalogbuilder` | Verktyg som bygger appens datafiler – följer inte med i appen |

## Köra testerna

I Android Studio: högerklicka på en modul (t.ex. `core-astro`) → **Run 'Tests in …'**.
Eller alla på en gång i Gradle-panelen (elefantikonen till höger): `Stellidex → Tasks → verification → test`.

## Bygga om katalogdatan

Behövs bara om något i `tools-catalogbuilder/data` ändras, t.ex. när du rättar ett namn i `names.csv`:

Gradle-panelen → `tools-catalogbuilder → Tasks → application → run`.

Verktyget skriver `stars.bin`, `constellations.bin`, `names_sv.tsv` och `names_en.tsv` till `app/src/main/assets`.

### Granska namnlistan

`tools-catalogbuilder/data/names.csv` innehåller alla svenska namn. Sista kolumnen är status:
`ok`, `granska` (troligen rätt, inte dubbelkollad) eller `osäker` (flera varianter förekommer – titta särskilt på dem).
Ändra statusen till `ok` när du kontrollerat en rad, och bygg om katalogdatan.

## Bra att veta

- **Mappnamnet innehåller "ä".** Android-verktygen stödjer egentligen inte det. Två rader i `gradle.properties` kringgår problemet (förklarat där). Om du får konstiga byggfel: flytta projektet till en mapp utan å/ä/ö.
- **`applicationId`** i `app/build.gradle.kts` är `com.stellidex.app`. Det går inte att ändra efter första publiceringen i Google Play.
- Licenser och datakällor: se `LICENSES.md`.
