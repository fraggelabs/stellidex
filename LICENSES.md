# Datakällor och licenser

Den här filen är underlaget för appens Om-skärm (`settings/AboutSheet.kt`, licenstexterna i `app/src/main/assets/licenses/`) och för integritetspolicyn. Uppdatera båda varje
gång en ny datakälla eller ett nytt bibliotek läggs till.

**Status** anger om villkoren är lästa i original (hos källan själv) eller bara via andrahandskällor.

## Används i appen nu

| Vad | Källa | Licens / villkor | Krav på oss | Status |
|---|---|---|---|---|
| Stjärnor (position, ljusstyrka, färg, avstånd) | ESA: *The Hipparcos and Tycho Catalogues* (ESA SP-1200, 1997), hämtad via VizieR (CDS, Strasbourg), katalog I/239 | **CC BY-NC 3.0 IGO** (ESA:s katalogsida). ESA:s villkor kräver skriftligt tillstånd *före* kommersiell användning – även indirekt vinst räknas – via data.licences@esa.int. Appen får inte antyda att ESA står bakom den. CDS: källan ska anges, minst "CDS/VizieR"; CDS logotyper får inte användas kommersiellt. | **Hindrar lansering av betalappen** tills ESA gett tillstånd eller katalogen bytts. Källhänvisning: "Credit: ESA", ESA 1997, *The Hipparcos and Tycho Catalogues*, ESA SP-1200, samt CDS/VizieR. | Läst i original 2026-11-13 (cosmos.esa.int/web/hipparcos/catalogues, cosmos.esa.int/web/esdc/terms-and-conditions, cds.unistra.fr/legals). VizieR-sidan för I/239 gick inte att nå (CDS har en IT-incident). |
| Stjärnbildslinjer | Stellarium, sky culture "western" (`index.json`), Stellarium's team | CC BY-SA ("Text and data: CC BY-SA", versionsnummer anges inte) | Ange upphov + licens. Vår bearbetade fil `constellations.bin` är ett härlett verk och delas under samma licens (koden som läser den berörs inte). | Läst i original (description.md) |
| Stjärnnamn (engelska/internationella) | IAU Catalog of Star Names (IAU-CSN), IAU Working Group on Star Names | Namnen är fria att använda (vetenskaplig standard, ingen upphovsrätt). IAU:s texter och bilder: Creative Commons Attribution. | Ange IAU som källa | Läst 2026-11-13. IAU:s officiella sida gav 404. Vår fil (2022-04-04) är samma som Rochester-spegeln. IAU har antagit fler namn sedan dess (till 2026-10-15 enligt exopla.net), mest för svaga stjärnor. Uppdatera när en officiell fil finns. |
| Svenska namn | Egen sammanställning i `tools-catalogbuilder/data/names.csv` | Egen | – | Granskad mot källor (commit 95f566c): alla rader "ok", belagda i sv.wikipedia, Wikidata och Stellarium |
| Astronomiberäkningar | Astronomy Engine, Don Cross | MIT | Ta med copyright-raden + MIT-texten på Om-skärmen | Läst i original (LICENSE) |
| AndroidX, Compose, Material 3, Navigation 3, Kotlin, kotlinx, OkHttp | Google / JetBrains / Square | Apache 2.0 | Licenslista på Om-skärmen | Standard |
| Ortnamn för manuellt platsval (36 629 orter: alla med minst 15 000 invånare, i Norden från 1 000) | GeoNames (`cities15000`, `cities1000`, `admin1CodesASCII`) | CC BY 4.0 | Ange GeoNames där namnen visas (görs i platsvalet) och på Om-skärmen | Läst i original (readme.txt) |
| Planettexturer för 3D-kloten (sol, måne, åtta planeter, Saturnus ringar) | Solar System Scope (solarsystemscope.com/textures), nedskalade till 1024 px | CC BY 4.0 | Ange Solar System Scope på Om-skärmen | Läst på källans sida |
| Typsnitt: Nunito | Google Fonts (The Nunito Project Authors) | SIL Open Font License 1.1 | Licenstexten följer med (`licenses/`) och visas på Om-skärmen | Läst i original (OFL.txt) |
| Stjärntyper (spektralklass) | ESA Hipparcos, via VizieR, kolumnen SpType | Som Hipparcos ovan | – | Som Hipparcos ovan |
| Fakta om sol, måne och planeter | NASA Planetary Fact Sheet | Amerikansk myndighetsdata (fakta) | Ange NASA som källa | Värden från allmänt kända uppgifter; kontrollera mot faktabladet före lansering |
| Satellitbanor (ISS, Starlink) | CelesTrak (celestrak.org), GP-data i CSV (OMM-fälten), `gp.php?CATNR=25544` och `gp.php?GROUP=starlink` | Ingen licens- eller villkorssida finns, bara en *Usage Policy* om hur ofta man får hämta. Datan beskrivs som fritt tillgänglig för alla. Kommersiellt bruk varken tillåts eller förbjuds uttryckligen, och källhänvisning krävs inte. Regler: hämta bara när datan behövs, högst en gång per uppdatering (varannan timme). Sedan 2026-03-26 ger en upprepad hämtning HTTP 403. Fler än 50 svar med 301/403/404 från en IP på 2 h ger spärr i brandväggen. Sluta vid svar som inte är 200. | Appen hämtar bara när lagret visas och filen är äldre än 12 h (ISS) eller 8 h (Starlink), och väntar 1 h efter ett fel. Källan anges ändå på Om-skärmen. Risk: många telefoner bakom samma operatörs-IP. Om det blir problem: en liten cacheserver så att telefonerna delar en hämtning. Fråga gärna webmastern skriftligt om bruk i en betalapp. | Läst i original 2026-11-13 (celestrak.org/usage-policy.php, celestrak.org/NORAD/documentation/gp-data-formats.php) |
| Messier-katalogen (fotolägets mål: läge, typ, ljusstyrka, storlek) | NASA HEASARC, tabellen `messier` (W3Browse), byggd till `app/src/main/assets/messier.tsv` (107 objekt; M40 och M73 utelämnade, M102 saknas i tabellen) | Amerikanskt myndighetsverk (HEASARC anger usa.gov/government-works), fritt | Ange NASA HEASARC på Om-skärmen | Hämtad 2026-11-15. Svenska och engelska namn för kända objekt är egna (`names_*.tsv`, nycklar `dso:mNN`) |
| Avstånd till Messier-objekten | Wikipedia, artikeln "Messier object" (tabellens kolumn Distance, kly; mittvärdet när ett intervall anges), hämtad 2026-11-15 som wikitext | Själva siffrorna är mätvärden (fakta). Wikipedias text är CC BY-SA 4.0, och vi tar bara siffror, inte text. | Ange Wikipedia som källa på Om-skärmen | Stickprov mot kända värden (M31 2,5 Mly, M42 1 344 ly, M106 23,7 Mly) stämmer |
| Vintergatan på himlen | NASA Goddard SVS, *Deep Star Maps 2020* (svs.gsfc.nasa.gov/4851), filen milkyway_2020_4k.exr (Vintergatan utan de ljusa stjärnorna, himmelskoordinater), omgjord till `textures/milkyway.jpg` (2048×1024) | NASA: får användas med källhänvisning, utan att antyda att NASA står bakom. **Men bilden bygger på ESA:s Gaia DR2**, och Gaia-data är **CC BY-NC 3.0 IGO**: kommersiellt bruk kräver ESA:s skriftliga tillstånd före (samma villkor som Hipparcos, data.licences@esa.int). NASA:s sida säger att NASA inte ger rättigheter till tredje parts material. | Credit: "NASA/Goddard Space Flight Center Scientific Visualization Studio" och "ESA, Gaia DPAC" på Om-skärmen. **Hindrar lansering av betalappen** tills ESA svarat (ta med Gaia i samma fråga som Hipparcos) eller bilden bytts mot en fri källa. | Läst i original 2026-11-15 (svs.gsfc.nasa.gov/4851, cosmos.esa.int/web/gaia-users/license, cosmos.esa.int/web/esdc/terms-and-conditions, nasa.gov/nasa-brand-center/images-and-media) |
| Molnprognos (Norden) | SMHI öppna data, `snow1g/version/1`, punktprognos per timme: `cloud_area_fraction` och låga/mellanhöga/höga moln i åttondelar (oktas) | CC BY 4.0 | Ange SMHI som källa: "enligt SMHI" vid prognosen och på Om-skärmen | Provat mot API:et 2026-11-15. Det gamla API:et (pmp3g) stängdes 2026-03-31. Utanför Norden svarar API:et med fel; appen säger då att prognos saknas |
| Satellitberäkningar (SGP4) | Egen Kotlin-port av Vallados referenskod ("Revisiting Spacetrack Report #3", 2006) | Referenskoden är fri att använda | Ange Vallado m.fl. på Om-skärmen | Verifierad mot de officiella testfallen (Sgp4Test) |
| Norrsken (Kp-index) | NOAA Space Weather Prediction Center, `products/noaa-planetary-k-index-forecast.json`: uppmätt och tre dygn prognos i tretimmarsperioder | Amerikansk myndighetsdata (US Government work), fri att använda | Ange NOAA SWPC som källa vid diagrammet och på Om-skärmen | Provat 2026-11-16. Kp som behövs räknas i appen från geomagnetisk latitud (IGRF-dipol), anpassad efter vanliga tumregler för Sverige |
| Meteorsvärmar | International Meteor Organization, meteorsvärmskalendern: aktiv period, toppens solens longitud, radiant, ZHR | Faktauppgifter (inte upphovsrättsligt skyddade); egen tabell i koden | Ange IMO som källa på Om-skärmen | 13 svärmar. Toppdatumet räknas varje år från solens longitud |
| Google Play services (plats/riktning), Play Billing | Google | Googles villkor för Play-SDK:er | Deklareras i Play Data safety | Läses i etapp 2–3 |

## Planerade (inte i bruk än – villkoren ska läsas i original när de tas i bruk)

| Vad | Källa | Vad vi vet hittills | Etapp |
|---|---|---|---|
| Molnprognos, övriga världen | MET Norway, Locationforecast 2.0 | CC BY 4.0, kommersiellt bruk tillåtet. Kräver egen User-Agent med appnamn + kontaktadress. | 3 |

## Underlag för integritetspolicyn

- **Internet** används för satellitbanorna från CelesTrak (sedan etapp 2) och för molnprognosen från SMHI i fotoläget (etapp 3). Förfrågan till CelesTrak innehåller ingen plats och inget id. Förfrågan till SMHI innehåller platsen avrundad till två decimaler (ungefär en kilometer), men inget id. Båda innehåller appens namn (User-Agent) och, som alla anslutningar, telefonens IP-adress. Molnen hämtas när fotoläget öppnas och sparas en timme. Med notiser om klara nätter påslagna (av från början) hämtas de också i bakgrunden, högst var tredje timme mellan 14 och 21. Kp-prognosen från NOAA hämtas när fliken Händelser visas och sparas en timme; förfrågan innehåller ingen plats och inget id. Med händelsenotiser påslagna (av från början) hämtas Kp, ISS-banan och vid behov molnen i bakgrunden, högst var tredje timme. Allt annat fungerar utan nät.
- **Plats**: ungefärlig plats (`ACCESS_COARSE_LOCATION`), används bara i telefonen för att räkna ut himlen. Skickas ingenstans. Utan behörighet gissas platsen från tidszonen, offline.
- Inget konto, ingen analys, inga annonser.

## Valdes bort

- **Open-Meteo** – gratis-API:et får bara användas icke-kommersiellt, och appen har ett köp.
- **SMHI pmp3g** – API:et stängdes 31 mars 2026 (ersatt av snow1g).
- **predict4java** (SGP4) – GPL v2, går inte ihop med en stängd app.
