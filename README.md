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
</p>

<table align="center">
  <tr>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/heute-dunkel.png"><img src="docs/bilder/readme/heute-hell.png" width="200" alt="Heute: die eine wichtige Sache des Tages und das Essen der Woche"></picture></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/erfassen-sprechen-dunkel.png"><img src="docs/bilder/readme/erfassen-sprechen-hell.png" width="200" alt="Erfassen: ein Tap, sprechen, wird von selbst gespeichert"></picture></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/familie-dunkel.png"><img src="docs/bilder/readme/familie-hell.png" width="200" alt="Familie: Lastkarte zeigt, wer welche Fristen trägt"></picture></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/bilder/readme/familie-einkauf-dunkel.png"><img src="docs/bilder/readme/familie-einkauf-hell.png" width="200" alt="Einkauf: Rezeptvorschläge passend zu den Angeboten der Woche"></picture></td>
  </tr>
  <tr>
    <td align="center"><b>Heute</b><br>nur, was heute zählt</td>
    <td align="center"><b>Erfassen</b><br>ein Tap, sprechen, fertig</td>
    <td align="center"><b>Lastkarte</b><br>wer trägt welche Fristen</td>
    <td align="center"><b>Einkauf</b><br>Rezepte nach Angebot</td>
  </tr>
</table>

<p align="center"><em>Echte Bildschirme aus dem automatischen Emulator-Test (Android 16, Version 0.2.117) mit erfundenen Beispielpersonen. Die Optik wird gerade überarbeitet.</em></p>

## Warum

Mental Load ist nicht die Menge der Aufgaben, sondern die alleinige Verantwortung dafür: Bedürfnisse vorausahnen, Optionen suchen, entscheiden, nachhalten. Das Vorausahnen und das Nachhalten landen laut Forschung überproportional bei einer Person, und beides ist unsichtbar ([Daminger 2019](https://inequality.hks.harvard.edu/publications/cognitive-dimension-household-labor), [Ciciolla & Luthar 2019](https://asu.elsevierpure.com/en/publications/invisible-household-labor-and-ramifications-for-adjustment-mother/)).

Viele Familien-Apps verschieben die Last nur: Wer die App pflegt, wird zur Haushaltsmanagerin. FamilyApp setzt deshalb an drei Stellen an:

- **Erfassen kostet fast nichts.** Sprache, Foto oder Teilen aus jeder App. Kein Pflichtfeld, keine Kategorie. Ziel: Die Aufnahme läuft spätestens 2 Sekunden nach dem Entsperren.
- **Vorschläge kommen von festen Regeln, die Entscheidung bleibt beim Menschen.** Die App schlägt vor, wen es betrifft und bis wann. Wer sich kümmert, entscheidet die Familie. Was nicht eindeutig ist, bleibt offen, bis jemand bestätigt oder löscht (Human in the Loop).
- **Verantwortung wird sichtbar.** Alle sehen die Stapel aller. Die Lastkarte zeigt, wer welche festen Fristen trägt. Verpasste Fristen gehen erst an die zuständige Person, einen Tag später an alle.

Jede Funktion hängt an einer Phase des Mental Load und hat eine Messgröße. Details und Quellen: [Konzept](docs/KONZEPT.md).

## Was die App kann

| Bereich | Stand | Was drin ist |
| --- | --- | --- |
| **Heute · Demnächst · Suchen** | in der App | Die wichtigste Frist des Tages, Eingang für Unzugeordnetes, Zeitleiste der nächsten Wochen, Suche auch im Erledigten |
| **Erfassen** | in der App | Sprechen, tippen, Foto, Teilen aus anderen Apps; Regeln schlagen Person und Frist vor |
| **Familie und Lastkarte** | in der App | Personen werden in der App angelegt, nie im Code; Stapel je Person für alle sichtbar |
| **Kochbibliothek** | in der App | Rezepte, Portionen umrechnen, Kochmodus, gemeinsame Einkaufsliste; Import aus Instagram ([Kochbibliothek](docs/kochbibliothek.md)) |
| **Angebote und Essensvorschläge** | in der App | Wochenangebote von Aldi Süd, Aldi Nord, Lidl, Kaufland, Penny, Norma, Netto und denn's; Rezepte passend dazu ([Prüfung von 50 Märkten](docs/angebote-maerkte.md)) |
| **Kontakte und Portfolio** | Stufe 1 in der App | Gemeinsame Kontakte ohne Adressbuch-Berechtigung, Portfolio je Person, damit der andere Elternteil ohne Übergabe einspringen kann ([Konzept](docs/kontakte-und-portfolio.md)) |
| **Kopplung und Abgleich** | in der App | Familienmitglieder per QR-Code koppeln, Abgleich direkt oder über einen Ordner (siehe unten) |
| **iPhone** | geplant | Der gemeinsame Code ist Kotlin Multiplatform; die iOS-App ist vorbereitet, aber noch nicht gebaut |

## Grundsätze

- **Ohne Server, ohne Konto.** Daten liegen auf den Handys der Familie. Kein Login mit Mail und Passwort, sondern ein lokales Profil mit Wiederherstellungscode.
- **Ende-zu-Ende-verschlüsselt.** Was das Handy verlässt, ist mit dem Familienschlüssel verschlüsselt. Ein Ordnerdienst wie Google Drive sieht nur Chiffretext.
- **KI ist immer optional.** Grundlage sind deterministische Regeln (Absender, Schlüsselwörter, Daten). Lokale KI auf dem Gerät ist erlaubt. Cloud-KI gibt es nur dort, wo nichts Privates drinsteckt: beim Rezeptimport, mit eigenem Schlüssel und abschaltbar ([ADR 0008](docs/entscheidungen/0008-waehlbare-ki-gemini-video.md)).
- **Botabwehr wird nie umgangen.** Händler, die automatisches Auslesen technisch oder per Nutzungsbedingungen ausschließen, fehlen in der App.
- **Ruhe statt Rauschen.** So wenige Benachrichtigungen wie möglich, zusammengefasst statt einzeln. Wichtiges zeigt die App beim Öffnen.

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

- **Kopplung per QR-Code:** Beide Geräte zeigen eine sechsstellige Prüfzahl. Erst wenn beide Personen „Stimmt“ tippen, wandert der Familienschlüssel. Wer den QR-Code nur abfotografiert, bekommt eine andere Prüfzahl.
- **Krypto nur mit Bordmitteln** (javax.crypto, ab Android 8): P-256-ECDH, AES-256-GCM, HKDF nach RFC 5869, Handshake nach dem Muster von Noise NNpsk0.
- **Neuester Stand gewinnt** je Datensatz. Drei Geräte kommen zum selben Ergebnis, auch wenn sich zwei davon nie treffen.
- **Hausgerät:** [`tools/family-peer`](tools/family-peer/) ist dasselbe Abgleichsprogramm als Kommandozeile, für ein Gerät, das immer an ist.

Entscheidung und bewusste Grenzen: [ADR 0006](docs/entscheidungen/0006-kopplung-und-abgleich-umsetzung.md).

## Installieren (Android)

Android 8.0 oder neuer. Die signierte APK liegt im öffentlichen Repo [familyapp-releases](https://github.com/RespawnedGuy/familyapp-releases/releases/latest). Danach aktualisiert sich die App selbst und prüft vorher Prüfsumme und Signatur. Schritt für Schritt: [Android-Anleitung](docs/android-installieren.md).

FamilyApp ist ein früher Prototyp und wird gerade in der eigenen Familie erprobt. Geplant ist der Einsatz in ausgewählten Familien.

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
