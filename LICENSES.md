# Datakällor och licenser

Den här filen är underlaget för appens Om-skärm och för integritetspolicyn. Uppdatera den varje
gång en ny datakälla eller ett nytt bibliotek läggs till.

**Status** anger om villkoren är lästa i original (hos källan själv) eller bara via andrahandskällor.

## Används i appen nu

| Vad | Källa | Licens / villkor | Krav på oss | Status |
|---|---|---|---|---|
| Stjärnor (position, ljusstyrka, färg, avstånd) | ESA: *The Hipparcos and Tycho Catalogues* (ESA SP-1200, 1997), hämtad via VizieR (CDS, Strasbourg), katalog I/239 | Fritt att använda med källhänvisning | Ange ESA och CDS/VizieR på Om-skärmen | **Ej läst i original** – CDS webbplats låg nere 2026-11-11. Kontrollera före lansering. |
| Stjärnbildslinjer | Stellarium, sky culture "western" (`index.json`), Stellarium's team | CC BY-SA ("Text and data: CC BY-SA", versionsnummer anges inte) | Ange upphov + licens. Vår bearbetade fil `constellations.bin` är ett härlett verk och delas under samma licens (koden som läser den berörs inte). | Läst i original (description.md) |
| Stjärnnamn (engelska/internationella) | IAU Catalog of Star Names (IAU-CSN), IAU Working Group on Star Names | Creative Commons Attribution | Ange IAU som källa | Läst i original (filhuvudet). Obs: filen är från 2022-04-04 – leta efter nyare utgåva före lansering. |
| Svenska namn | Egen sammanställning i `tools-catalogbuilder/data/names.csv` | Egen | – | 93 av 109 rader väntar på granskning |
| Astronomiberäkningar | Astronomy Engine, Don Cross | MIT | Ta med copyright-raden + MIT-texten på Om-skärmen | Läst i original (LICENSE) |
| AndroidX, Compose, Material 3, Navigation 3, Kotlin, kotlinx, OkHttp | Google / JetBrains / Square | Apache 2.0 | Licenslista på Om-skärmen | Standard |
| Ortnamn för manuellt platsval (36 629 orter: alla med minst 15 000 invånare, i Norden från 1 000) | GeoNames (`cities15000`, `cities1000`, `admin1CodesASCII`) | CC BY 4.0 | Ange GeoNames där namnen visas (görs i platsvalet) och på Om-skärmen | Läst i original (readme.txt) |
| Planettexturer för 3D-kloten (sol, måne, åtta planeter, Saturnus ringar) | Solar System Scope (solarsystemscope.com/textures), nedskalade till 1024 px | CC BY 4.0 | Ange Solar System Scope på Om-skärmen | Läst på källans sida |
| Typsnitt: Nunito | Google Fonts (The Nunito Project Authors) | SIL Open Font License 1.1 | Licenstexten följer med (`licenses/`) och visas på Om-skärmen | Läst i original (OFL.txt) |
| Stjärntyper (spektralklass) | ESA Hipparcos, via VizieR, kolumnen SpType | Som Hipparcos ovan | – | Som Hipparcos ovan |
| Fakta om sol, måne och planeter | NASA Planetary Fact Sheet | Amerikansk myndighetsdata (fakta) | Ange NASA som källa | Värden från allmänt kända uppgifter; kontrollera mot faktabladet före lansering |
| Satellitbanor (ISS, Starlink) | CelesTrak (celestrak.org), GP-data i CSV (OMM-fälten), `gp.php?CATNR=25544` och `gp.php?GROUP=starlink` | Gratis att använda. Uppdateras högst varannan timme; hämta inte oftare (överträdelser kan ge IP-blockering, Starlink-listan bevakas särskilt). | Appen hämtar ISS högst var 12:e h och Starlink högst var 8:e h, bara när lagret visas, och väntar 1 h efter ett fel. Egen User-Agent med appnamn. Ange CelesTrak på Om-skärmen. | **Ej läst i original** – läs CelesTraks användarvillkor före lansering. |
| Satellitberäkningar (SGP4) | Egen Kotlin-port av Vallados referenskod ("Revisiting Spacetrack Report #3", 2006) | Referenskoden är fri att använda | Ange Vallado m.fl. på Om-skärmen | Verifierad mot de officiella testfallen (Sgp4Test) |
| Google Play services (plats/riktning), Play Billing | Google | Googles villkor för Play-SDK:er | Deklareras i Play Data safety | Läses i etapp 2–3 |

## Planerade (inte i bruk än – villkoren ska läsas i original när de tas i bruk)

| Vad | Källa | Vad vi vet hittills | Etapp |
|---|---|---|---|
| Molnprognos, Sverige | SMHI öppna data, `snow1g/version/1` | CC BY 4.0, källhänvisning krävs | 3 |
| Molnprognos, övriga världen | MET Norway, Locationforecast 2.0 | CC BY 4.0, kommersiellt bruk tillåtet. Kräver egen User-Agent med appnamn + kontaktadress. | 3 |
| Norrsken (Kp-index) | NOAA Space Weather Prediction Center | Amerikansk myndighetsdata (i regel public domain) | 3 |
| Vintergatsbild | NASA Scientific Visualization Studio, Deep Star Maps | NASA-material (i regel public domain), källhänvisning önskas | 3 |
| Meteorsvärmar | International Meteor Organization (kalenderdata) | Faktauppgifter; ange källa | 3 |

## Underlag för integritetspolicyn

- **Internet** används bara för satellitbanorna från CelesTrak (sedan etapp 2). Förfrågan innehåller ingen plats och inget id – bara appens namn (User-Agent) och, som alla anslutningar, telefonens IP-adress. Allt annat fungerar utan nät.
- **Plats**: ungefärlig plats (`ACCESS_COARSE_LOCATION`), används bara i telefonen för att räkna ut himlen. Skickas ingenstans. Utan behörighet gissas platsen från tidszonen, offline.
- Inget konto, ingen analys, inga annonser.

## Valdes bort

- **Open-Meteo** – gratis-API:et får bara användas icke-kommersiellt, och appen har ett köp.
- **SMHI pmp3g** – API:et stängdes 31 mars 2026 (ersatt av snow1g).
- **predict4java** (SGP4) – GPL v2, går inte ihop med en stängd app.
