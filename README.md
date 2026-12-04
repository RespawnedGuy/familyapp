<h1 align="center">FamilyApp</h1>

<p align="center">
  <strong>Schnell erfassen, gemeinsam tragen.</strong><br>
  Eine Familien-App gegen Mental Load: Sie nimmt das Vorausdenken und Nachhalten ab, nicht das Entscheiden.
</p>

<p align="center">
  <a href="https://github.com/RespawnedGuy/familyapp-releases/releases/latest"><img alt="Neueste Android-Version" src="https://img.shields.io/github/v/release/RespawnedGuy/familyapp-releases?label=Android&amp;color=0f6b66"></a>
  <a href="https://github.com/RespawnedGuy/familyapp/actions/workflows/android-apk.yml"><img alt="Android-Build mit Emulator-Tests" src="https://github.com/RespawnedGuy/familyapp/actions/workflows/android-apk.yml/badge.svg?branch=main"></a>
  <a href="https://github.com/RespawnedGuy/familyapp/actions/workflows/quality.yml"><img alt="Qualitätstor" src="https://github.com/RespawnedGuy/familyapp/actions/workflows/quality.yml/badge.svg?branch=main"></a>
  <img alt="Ohne Server, ohne Konto" src="https://img.shields.io/badge/ohne%20Server-ohne%20Konto-555">
  <img alt="Status: in Entwicklung" src="https://img.shields.io/badge/Status-in%20Entwicklung-d97706">
</p>

> [!IMPORTANT]
> **FamilyApp ist in der Entwicklungsphase.** Die App wird in kleinem Rahmen getestet, Funktionen und Optik ändern sich laufend. Was hier steht und zu sehen ist, zeigt den aktuellen Zwischenstand.

<table align="center">
  <tr>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/heute-dunkel.png"><img src="docs/bilder/readme/heute-hell.png" width="200" alt="Heute: eine Kachel je Person mit offenen und überfälligen Dingen, darunter die Termine aller"></picture></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/erfassen-dunkel.png"><img src="docs/bilder/readme/erfassen-hell.png" width="200" alt="Erfassen: ein Tap, sprechen, wird von selbst gespeichert"></picture></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/eingang-dunkel.png"><img src="docs/bilder/readme/eingang-hell.png" width="200" alt="Eingang: Regeln haben Person und Datum erkannt, wer sich kümmert, bleibt offen"></picture></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/einkaufsliste-dunkel.png"><img src="docs/bilder/readme/einkaufsliste-hell.png" width="200" alt="Einkaufsliste nach Markt sortiert"></picture></td>
  </tr>
  <tr>
    <td align="center"><b>Heute</b><br>wer hat wie viel offen</td>
    <td align="center"><b>Erfassen</b><br>ein Tap, sprechen, fertig</td>
    <td align="center"><b>Eingang</b><br>Regeln schlagen vor, du entscheidest</td>
    <td align="center"><b>Einkauf</b><br>Liste nach Markt</td>
  </tr>
</table>

<p align="center"><em>Echte Bildschirme aus dem automatischen Emulator-Test (Android 16, Version 0.2.166) mit erfundenen Beispielpersonen. Im Dark Mode zeigt GitHub die dunkle Fassung.</em></p>

## Warum

Mental Load ist nicht die Menge der Aufgaben, sondern die alleinige Verantwortung dafür: Bedürfnisse vorausahnen, Optionen suchen, entscheiden, nachhalten. Das Vorausahnen und das Nachhalten landen laut Forschung überproportional bei einer Person, und beides ist unsichtbar ([Daminger 2019](https://inequality.hks.harvard.edu/publications/cognitive-dimension-household-labor), [Ciciolla & Luthar 2019](https://asu.elsevierpure.com/en/publications/invisible-household-labor-and-ramifications-for-adjustment-mother/)).

Viele Familien-Apps verschieben die Last nur: Wer die App pflegt, wird zur Haushaltsmanagerin. FamilyApp setzt deshalb an drei Stellen an:

- **Erfassen kostet fast nichts.** Sprache, Foto oder Teilen aus jeder App. Kein Pflichtfeld, keine Kategorie. Ziel: Die Aufnahme läuft spätestens 2 Sekunden nach dem Entsperren.
- **Vorschläge kommen von festen Regeln, die Entscheidung bleibt beim Menschen.** Die App schlägt vor, wen es betrifft und bis wann. Wer sich kümmert, entscheidet die Familie. Was nicht eindeutig ist, bleibt offen, bis jemand bestätigt oder löscht (Human in the Loop).
- **Verantwortung wird sichtbar.** Alle sehen die Stapel aller. Die Lastkarte zeigt, wer welche festen Fristen trägt. Verpasste Fristen gehen erst an die zuständige Person, einen Tag später an alle.

Jede Funktion hängt an einer Phase des Mental Load und hat eine Messgröße. Details und Quellen: [Konzept](docs/KONZEPT.md).

## Rundgang

### Heute: alles Wichtige auf einen Blick

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/wochenleiste-dunkel.png"><img src="docs/bilder/readme/wochenleiste-hell.png" width="220" align="right" alt="Heute: Essen diese Woche mit Wochenleiste und Einkaufszeile"></picture>

Oben steht der Wochentag, darunter eine Kachel je Person in ihrer Farbe: wie viel offen ist und was überfällig ist. Ein Tipp öffnet die Person. Es folgen die Termine aller, der Eingang mit allem, was noch niemandem gehört, und „Zu tun für dich“.

Die Karte „Essen diese Woche“ zeigt eine Wochenleiste mit freien und geplanten Tagen und eine Zeile wie „2 Dinge auf der Liste · 2 bei Aldi Nord“. Ein Tipp darauf öffnet die Einkaufsliste.

<br clear="right">

### Erfassen und Eingang: schnell rein, komplett später

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/eingang-dunkel.png"><img src="docs/bilder/readme/eingang-hell.png" width="220" align="right" alt="Eingangskarte mit erkannter Person und erkanntem Datum"></picture>

Der mittlere Knopf startet sofort die Spracheingabe. Was man sagt, wird gespeichert, sobald man aufhört zu sprechen. Tippen, Foto und Teilen aus anderen Apps gehen genauso.

Feste Regeln lesen den Text: Ein Name schlägt vor, wen es betrifft, ein Datum schlägt vor, bis wann. Die Karte sagt, warum („Datum erkannt: Donnerstag · Name erkannt: Mia“). Wer sich kümmert, rät die App nie. „Mach ich“ übernimmt die Aufgabe, „Löschen“ entfernt sie und lässt sich rückgängig machen.

Einkäufe erkennt das Erfassen selbst: „Milch, Eier und Backpapier“ wird zu drei Einträgen auf der Einkaufsliste, ohne weiteren Tipp.

Jede Aufgabe kann später Fotos, Sprachnotizen, Links, einen Ort und eine Notiz bekommen. Beim Erfassen fragt die App nichts davon.

<br clear="right">

### Familie: Verantwortung wird sichtbar

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/lastkarte-dunkel.png"><img src="docs/bilder/readme/lastkarte-hell.png" width="220" align="right" alt="Lastkarte: Fristen und Überfälliges je Person"></picture>

Die Lastkarte zeigt für feste Fristen und Termine, wer wie viel trägt und was überfällig ist. Darunter liegen die Stapel aller Personen, für alle sichtbar.

Verpasst jemand eine Frist, erinnert die App erst die zuständige Person und einen Tag später alle.

Unter „Personen“ steht, was man über jemanden wissen muss, um einzuspringen. Unter „Kontakte“ liegen die gemeinsamen Kontakte der Familie, ohne Zugriff aufs ganze Telefonbuch.

<br clear="right">

### Demnächst: ein Kalender für Fristen und Termine

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/demnaechst-dunkel.png"><img src="docs/bilder/readme/demnaechst-hell.png" width="220" align="right" alt="Demnächst: Überfälliges, heute, morgen, nach Tagen sortiert"></picture>

Alles mit Datum steht in einer Liste nach Tagen, Überfälliges ganz oben. Die Farben zeigen, wen es betrifft. Wahlweise gibt es eine Ansicht als Kacheln.

<br clear="right">

### Küche: planen, einkaufen, kochen

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/angebote-dunkel.png"><img src="docs/bilder/readme/angebote-hell.png" width="220" align="right" alt="Angebote der Woche nach Markt mit „Auf die Liste“"></picture>

- **Einkaufsliste nach Markt.** Jeder Eintrag bekommt einen Markt: das günstigste Angebot der Woche, sonst der zuletzt gewählte Markt, sonst der Stammmarkt. „Woanders kaufen“ ändert ihn.
- **Essen planen in zwei Tipps.** Freien Tag in der Wochenleiste antippen, Gericht wählen. Die Zutaten landen mit Markt auf der Liste, und die App springt zum nächsten freien Tag.
- **Vorschläge nach Angebot und Saison** aus den eigenen Rezepten.
- **Wochenangebote** von Aldi Süd, Aldi Nord, Lidl, Kaufland, Penny, Norma, Netto und denn's. Händler, die automatisches Auslesen verbieten oder technisch abwehren, bleiben draußen ([Prüfung von 50 Märkten](docs/angebote-maerkte.md)).
- **Rezepte** mit Portionsrechner und Kochmodus (ein Schritt pro Seite, große Schrift). Import per Teilen aus Instagram, auf Wunsch mit Cloud-KI und eigenem Schlüssel ([Kochbibliothek](docs/kochbibliothek.md)).

<br clear="right">

### Mehr Bildschirme

<table align="center">
  <tr>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/essensvorschlaege-dunkel.png"><img src="docs/bilder/readme/essensvorschlaege-hell.png" width="180" alt="Vorgeschlagene Rezepte passend zu den Angeboten"></picture></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/personen-dunkel.png"><img src="docs/bilder/readme/personen-hell.png" width="180" alt="Personen der Familie mit offenen Aufgaben"></picture></td>
  </tr>
  <tr>
    <td align="center"><b>Essensvorschläge</b></td>
    <td align="center"><b>Personen</b></td>
  </tr>
</table>

### Stand

Auf Android ist alles oben in der App. Gemeinsame Kontakte und das Portfolio je Person haben Stufe 1 erreicht, weitere Stufen sind geplant ([Konzept](docs/kontakte-und-portfolio.md)). Das iPhone ist vorbereitet, aber noch nicht gebaut: Der gemeinsame Code ist Kotlin Multiplatform.

## Grundsätze

- **Ohne Server, ohne Konto.** Daten liegen auf den Handys der Familie. Kein Login mit Mail und Passwort, sondern ein lokales Profil mit Wiederherstellungscode.
- **Ende-zu-Ende-verschlüsselt.** Was das Handy verlässt, ist mit dem Familienschlüssel verschlüsselt. Ein Ordnerdienst wie Google Drive sieht nur Chiffretext.
- **KI ist immer optional.** Grundlage sind deterministische Regeln (Absender, Schlüsselwörter, Daten). Lokale KI auf dem Gerät ist erlaubt. Cloud-KI gibt es nur dort, wo nichts Privates drinsteckt: beim Rezeptimport, mit eigenem Schlüssel und abschaltbar.
- **Ruhe statt Rauschen.** So wenige Benachrichtigungen wie möglich, zusammengefasst statt einzeln. Wichtiges zeigt die App beim Öffnen.
- **Kopplung per QR-Code:** Beide Geräte zeigen eine Prüfzahl. Erst wenn beide Personen „Stimmt“ tippen, wandert der Familienschlüssel. Wer den QR-Code nur abfotografiert, bekommt eine andere Prüfzahl.

## So gleichen die Geräte ab

```mermaid
flowchart TB
    subgraph Familie["Handys der Familie"]
        direction LR
        A["Handy A"] <-->|"direkt: WLAN oder Tailscale"| B["Handy B"]
    end
    Familie <-->|"verschlüsselt, nur Chiffretext"| F[("Geteilter Ordner (optional)<br>Syncthing, Synology Drive, Google Drive")]
    Familie <-->|"direkt"| H["Hausgerät (optional)<br>Mini-PC, NAS, Raspberry Pi"]
```


## Installieren (Android)

Android 8.0 oder neuer. Die signierte APK liegt im öffentlichen Repo [familyapp-releases](https://github.com/RespawnedGuy/familyapp-releases/releases/latest). Danach aktualisiert sich die App selbst und prüft vorher Prüfsumme und Signatur. Schritt für Schritt: [Android-Anleitung](docs/android-installieren.md).

FamilyApp ist ein früher Prototyp, entwickelt sich schnell weiter und wird in kleinem Rahmen getestet.

## Qualität und Sicherheit

Jeder Build auf `main` läuft durch GitHub Actions und ist nachprüfbar:

- **Emulator-Tests auf Android 8 und Android 16:** Start, Kopplung mit dem Hausgerät, Kaltstartzeit, Teilen aus feindlichen Apps, In-App-Update mit falscher Prüfsumme und fremder Signatur, jeder Bildschirm bei 100 % und 200 % Schriftgröße in hell und dunkel.
- **Qualitätstor ohne Android SDK:** Unit-Tests, Untergrenze für die Testabdeckung, statische Analyse mit detekt ([`tools/quality-check`](tools/quality-check/)).
- **Prüfberichte und Screenshots** hängen an jedem Release.
- **Bewertung nach ISO/IEC 25010** mit Plan nach Risiko ([Bewertung](docs/qualitaet/iso-25010-bewertung.md)) und ein **Bedrohungsmodell**, in dem jede Bedrohung eine ID und ihren Test hat ([Bedrohungsmodell](docs/qualitaet/bedrohungsmodell.md)).

## Technik

- **Kotlin Multiplatform** und **Compose Multiplatform**: ein gemeinsamer Code für Android und später iOS, dazu ein Desktop-Fenster mit Hot Reload für die Arbeit an der Oberfläche ([UI bearbeiten](docs/ui-bearbeiten.md)).
- **Gestaltung** mit Design-Tokens aus Penpot, die ein Test gegen das App-Theme prüft ([Penpot](docs/gestaltung/penpot/)).
- **Entscheidungen** als Architecture Decision Records in [`docs/entscheidungen/`](docs/entscheidungen/).

## Aufbau des Repos

| Ordner | Inhalt |
| --- | --- |
| [`app/`](app/) | Die App: `shared/` (gemeinsamer Code), `androidApp/`, `iosApp/` (vorbereitet), `scripts/` (APK-Prüfung, Emulator-Tests) |
| [`tools/family-peer/`](tools/family-peer/) | Hausgerät als Kommandozeilenprogramm |
| [`tools/quality-check/`](tools/quality-check/) | Qualitätstor und Messungen |
| [`docs/`](docs/) | Konzept, Entscheidungen, Gestaltung, Qualität |
| [`spikes/`](spikes/) | Wegwerf-Experimente: Regel-Engine, Abgleich, Rezeptimport |
| [`ops/test-vps/`](ops/test-vps/) | Test-Server (ruht, die App braucht keinen) |

## Selbst bauen

| Zweck | Befehl |
| --- | --- |
| Android-APK (in `app/`, Android SDK nötig) | `./gradlew :androidApp:assembleRelease` |
| Desktop-Fenster mit Hot Reload (in `app/`) | `./gradlew :shared:hotRunJvm --auto` |
| Tests ohne Android SDK (in `tools/quality-check/`) | `gradle check` |
| Hausgerät (in `tools/family-peer/`) | `gradle installDist` |

Signierte Releases baut nur GitHub Actions ([ADR 0004](docs/entscheidungen/0004-android-build-und-verteilung.md)).

## Lizenz

Noch keine Lizenz festgelegt. Der Code ist öffentlich einsehbar, alle Rechte bleiben vorbehalten.
