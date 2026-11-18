# Stellidex – regler för gränssnittet

Stellidex följer Googles Material Design 3 och Material 3 Expressive (https://m3.material.io, https://developer.android.com/develop/ui/compose/designsystems/material3). Är något oklart: läs den officiella dokumentationen, gissa inte. Hitta inte på API:er; kontrollera mot material3-versionen i `gradle/libs.versions.toml`.

## Regler

- **Komponenter:** bara `androidx.compose.material3`, aldrig Material 2 (`androidx.compose.material`). Officiella komponenter och deras inbyggda beteende, utseende och animationer går före egna lösningar.
- **Tema:** allt kommer från `MaterialTheme` (`ui/Theme.kt`, `StellidexTheme`):
  - färger från `colorScheme`
  - text från `typography`, aldrig egna `fontSize`, `lineHeight` eller `fontWeight`
  - former från `shapes`
  - avstånd från `ui/Spacing.kt`, i ett rutnät på 4 dp
- **Färgroller i par:** primary/onPrimary och container/onContainer. Behållarfärger är aldrig text. surface är bakgrund och surfaceContainer… är ytor. outlineVariant används för avdelare.
- **Scheman:** bara mörka. Varje tema har ett mörkt schema (Skymning grafit och guld), eftersom appen används ute i mörker; inget ljust läge. Dynamisk färg finns som val (Android 12+), också den mörk. Nattläget tvingar fram grafit och guld.
- **Rörelse:** `MaterialExpressiveTheme` med `MotionScheme.expressive()` gäller hela appen. Egna animationer använder `MaterialTheme.motionScheme`: spatial fast, default eller slow för läge, storlek och form, och effects för färg och opacitet.
- **Tillgänglighet:**
  - tryckytor minst 48 × 48 dp
  - `contentDescription` på ikoner som står ensamma
  - `heightIn(min)` i stället för fast höjd där det står text
  - semantik på interaktiva och informativa ritytor
  - text som tål förstorad text
- **Skärmstorlek:** brytpunkter via `currentWindowAdaptiveInfo().windowSizeClass`, aldrig egna dp-gränser. Navigeringsrad på compact och navigeringsräls från medium. Bottenark har maxbredd.
- **Nattläget:** varje pixel färgas röd exakt en gång.
  - Filtret (`nightRenderEffect`) gäller lager med vanliga färger.
  - `ColorScheme.toNight()` gäller bara ytor som ritas utanför filtrerade lager, som arkfönster.
  - Blanda aldrig de två på samma yta.
- **Inget försämras:** ingen funktion eller information tas bort för att följa Material.
- **Projektet:**
  - svenska kommentarer
  - ingen sidscrollning någonstans
  - svar till användaren på svenska

## Arbetsflöde (git)

Koden ligger i det privata repot `fragge1337/stellidex`. `main` ska alltid gå att bygga och vara provad.

1. Varje ändring görs på en egen gren från `main`, med ett kort svenskt namn (till exempel `tonad-mark`). Aldrig direkt på `main`.
2. Provas i emulatorn och installeras sedan på användarens telefon och platta, så att användaren kan prova innan något slås ihop.
3. Inga commits utan att användaren säger "Committa". Då committar jag på grenen, pushar den och öppnar en pull request mot `main`.
4. GitHub Actions (`.github/workflows/test.yml`) kör enhetstesterna och bygget på varje PR. De ska vara gröna.
5. PR:en slås ihop först när användaren godkänner den. Därefter tas grenen bort.
6. Aldrig push direkt till `main`, aldrig force-push till `main`.

## Undantag (motiverade avvikelser)

Specialiserade delar får avvika när Material inte har någon motsvarighet. De ska ändå använda temats roller där det går och ha semantik. Lägg till nya undantag här, med skäl.

- **Himlen:** GL-renderaren, etiketterna, siktringen och pilen. Det är unikt innehåll, och himlens färger kommer från himmelstemat (`SkyColors`, `ui/Palettes.kt`).
- **Visualiseringar:** klotet, satelliternas siluetter, nattlinjen, Kp-diagrammet, höjdkurvorna, månfaserna och kartan över himmelstemana.
- **Nattlägets färgfilter:** ett krav för mörkerseendet. Ingen Material-motsvarighet finns.
- **Faktapanelen vid sidan** (`sky/ObjectSidePanel.kt`): Compose Material 3 har ingen sidopanel.
- **Egen fysik och timing:** kamerans rörelse och utjämning på himlen, sensorernas utjämning, pilens gungning och glöd och glimt i bilderna på faktakortet. Även:
  - kalibreringens åtta, som visar rörelsen i jämn takt;
  - ledtrådens gungning i faktaarket;
  - faktapanelens väg ut, som accelererar förbi kanten i stället för att krypa sista biten med en fjäder.

  Övriga animationer använder `MaterialTheme.motionScheme`, de vanliga via `ui/Motion.kt`.
- **Rubrikraden byter inte färg vid rullning** (inställningar, fotoläget): navigeringsrälsen bredvid behåller sidans färg, och en ljusare rad såg ut som en lös panel.
- **Sökningens osynliga sökrad** (`SkySearchAnchor`): Materials sökvy växer ut från en hopfälld sökrad, men himlen har en sökknapp. Raden ligger osynlig över knappraden, så att sökvyn får rätt bredd och fältet står still.
