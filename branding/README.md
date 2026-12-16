# Ikonpaket & designsystem – Lins

Det här är designsystemet **Lins** i mörkblå och svart, anpassat för Android, iPhone, PWA och webbläsarens favicon.

## Innehåll

| Fil | Storlek | Användning |
|---|---|---|
| `icon.svg` | Vektor (512×512) | Huvudikon för Stellidex |
| `template-lins.svg` | Vektor (512×512) | **Återanvändbar mall** för framtida appar |
| `favicon.svg` | Vektor (64×64) | Modern webbläsar-favicon (optimerad för 16–32 px) |
| `favicon.ico` | 16, 32, 48 px | Klassisk multi-size favicon för alla webbläsare |
| `favicon-16x16.png` | 16×16 | PNG-fallback för små flikar |
| `favicon-32x32.png` | 32×32 | PNG-fallback för vanliga flikar |
| `apple-touch-icon.png` | 180×180 | iPhone / iPad hemskärmsikon (hel kvadrat utan transparens) |
| `pwa-192x192.png` | 192×192 | Android PWA standardikon |
| `pwa-512x512.png` | 512×512 | Android PWA högupplöst / startskärm |
| `pwa-maskable-512x512.png` | 512×512 | Android PWA `maskable` med extra säkerhetsmarginal |
| `site.webmanifest` | JSON | Färdigt PWA-manifest |

## Färdig HTML-snutt för PWA, iPhone & Favicon

Lägg bildfilerna + `site.webmanifest` i din webbapps `public/`-mapp och klistra in detta i `<head>`:

```html
<!-- Favicon -->
<link rel="icon" href="/favicon.ico" sizes="48x48" />
<link rel="icon" href="/favicon.svg" type="image/svg+xml" />
<link rel="icon" type="image/png" sizes="32x32" href="/favicon-32x32.png" />
<link rel="icon" type="image/png" sizes="16x16" href="/favicon-16x16.png" />

<!-- iPhone / iPad (Lägg till på hemskärmen) -->
<link rel="apple-touch-icon" sizes="180x180" href="/apple-touch-icon.png" />
<meta name="apple-mobile-web-app-capable" content="yes" />
<meta name="apple-mobile-web-app-status-bar-style" content="black-translucent" />
<meta name="apple-mobile-web-app-title" content="Stellidex" />

<!-- Android PWA -->
<link rel="manifest" href="/site.webmanifest" />
<meta name="theme-color" content="#030509" />
```

## Återanvänd till en ny app

1. Kopiera `template-lins.svg`.
2. Behåll bakgrunden, den brutna ytterringen och markören i öppningen orörda.
3. Byt bara ut innehållet i `<g id="app-symbol">` (inom ca `x: 184..328`, `y: 184..328`).

### Färgpalett (Lins)

- **Bakgrund centrum:** `#0F244F` → `#071024` → **kant:** `#030509`
- **Ytterring:** `#60A5FA` → `#2563EB` → `#1E3A8A`
- **Inre mätcirkel:** `#1E3A8A` (78 % opacitet)
- **Markör i öppningen:** `#93C5FD`
- **Mittsymbol:** `#3B82F6` → `#EFF6FF`
