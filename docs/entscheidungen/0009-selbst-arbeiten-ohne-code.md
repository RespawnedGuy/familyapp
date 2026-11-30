# ADR 0009: Selbst an der App arbeiten, ohne Code zu schreiben

- Status: **Vorgeschlagen** (wartet auf Nils' Entscheidung nach dem Probelauf, siehe unten)
- Datum: 2026-11-30
- Bezug: [ADR 0001](0001-tech-stack.md) (Kotlin Multiplatform), [ADR 0002](0002-local-first-sync.md) (local-first, Familienschlüssel), [ADR 0003](0003-p2p-sync-im-selben-netz.md) (Abgleich ohne Server), [ADR 0005](0005-update-funktion.md) (Update in der App), [ui-werkzeuge.md](../ui-werkzeuge.md) (Penpot, Hot Reload)

## Die Frage

Nils möchte **vollwertig selbst** an der FamilyApp arbeiten, **ohne Code zu schreiben**. Anlass war Dyad, das nur React-/TypeScript-Apps baut, keine Kotlin-Apps. Soll die App deshalb auf ein No-Code- oder Low-Code-Werkzeug umziehen, oder gibt es einen Weg, mit dem heutigen Kotlin-Stand selbst zu arbeiten?

## Kurzfassung

1. **Kein Werkzeug macht diese App vollständig zu No-Code.** Builder wie FlutterFlow, Dyad oder Rork klicken oder chatten vor allem die **Oberfläche** zusammen. In der FamilyApp sind aber rund **zwei Drittel des Codes keine Oberfläche**: Regel-Engine, Datumsparser, Abgleich ohne Server, Verschlüsselung, Händler-Parser, Zutatenparser, Update. Diese Teile müssten in jedem Builder als eigener Code neu geschrieben werden („Custom Code“). Ein Umstieg wäre also kein Schritt weg vom Code, sondern ein Neuschreiben in einer anderen Sprache.
2. **Nils arbeitet heute schon ohne Code**, nur über den Umweg Projekt-Thread → Claude → PR → APK. Was fehlt, ist der **direkte Draht**: selbst einen Wunsch sagen und das Ergebnis sofort sehen, auf dem eigenen PC.
3. **Empfehlung: Pfad A, bei Kotlin bleiben und auf dem eigenen PC in natürlicher Sprache arbeiten.** Die Claude-Desktop-App enthält Claude Code bereits, eine Installation der Kommandozeile ist nicht nötig ([Quickstart](https://code.claude.com/docs/en/desktop-quickstart): „The desktop app includes Claude Code, so you don't need to install Node.js or the CLI to use the Code tab.“). Zusammen mit dem Desktop-Fenster mit Hot Reload (gibt es seit PR #23) sieht Nils jede Änderung sekundenschnell. Aufwand: ein Abend Einrichtung, keine Zeile wird neu geschrieben.
4. **Vor jeder Entscheidung über einen Umzug: eine Probewoche** mit drei echten Aufgaben aus dem Plan (unten beschrieben). Erst wenn Pfad A dort durchfällt, lohnt es, über Pfad B nachzudenken.

## Was dieses Dokument anders macht als eine Werkzeugliste

- Der Aufwand ist **am echten Code gemessen** (Zeilen je Schicht, Tests, plattformspezifische Teile), nicht geschätzt.
- Jeder Pfad wird gegen **dieselben Prämissen** geprüft, die für die App gelten, nicht nur gegen „ist es bequem“.
- Preise, Export- und Lizenzbedingungen stammen aus den **Seiten der Anbieter** (Stand 30.11.2026, Links am Ende). Wo eine Angabe nur von Dritten kommt, steht das dabei.
- Am Ende steht ein **Probelauf mit messbaren Kriterien**, damit nicht das Gefühl, sondern das Ergebnis entscheidet.

## Ausgangslage: was müsste umziehen?

Gezählt am 30.11.2026 auf `main` (Stand nach PR #54), nur Kotlin, ohne Leerzeilen-Bereinigung:

| Teil | Zeilen | Was drin ist | No-Code-fähig in einem Builder? |
| --- | ---: | --- | --- |
| Oberfläche (`ui/`, `App.kt`) | 5.340 | Bildschirme, Karten, Kochmodus, Einstellungen | **ja**, das ist die Stärke der Builder |
| Bildschirm-Logik (`presentation/`) | 1.860 | Was passiert bei welchem Knopf | teilweise (einfache Abläufe ja, Rest Custom Code) |
| Fachlogik (`domain/`) | 3.250 | Regel-Engine, deutscher Datumsparser, Erinnerungen, Zutaten- und Mengenparser, Saisonkalender, Vorschläge, vCard | **nein**, Custom Code |
| Daten und Abruf (`data/`) | 2.820 | Speicher, Händler-Parser (Lidl, Aldi, Penny …), Instagram, Gemini/Claude | **nein**, Custom Code |
| Abgleich (`sync/`) | 1.670 | Kopplung per QR, sicherer Kanal, Zusammenführen, Ordner-Abgleich | **nein**, Custom Code, sicherheitskritisch |
| Update (`update/`) | 300 | Update-Prüfung über `familyapp-releases` | **nein**, Custom Code |
| Android-spezifisch (`androidMain`, `androidApp`) | 3.140 | Spracheingabe, Schnellkachel, Teilen-Ziel, Erinnerungen, TCP-Verbindung, Verschlüsselung (JCA), Sicherung über Ordnerwahl, APK-Selbstupdate, WebView-Rückfall | über Plugins oder nativen Code |
| **Summe App** | **≈ 18.400** | | **≈ 5.300 (29 %) klar no-code-fähig** |
| Tests | 8.520 | rund 600 automatische Tests | müssten neu geschrieben werden |
| Emulator-Prüfungen | 788 | 8 Skripte (Teilen, Kopplung, Update, Schriftgröße, Leistung) | müssten angepasst werden |

Dazu kommt das **Hausgerät** `tools/family-peer`: Es nutzt denselben Abgleich-Code wie die App. Bei einem Wechsel der Sprache gäbe es den Abgleich und die Verschlüsselung **zweimal** (Kotlin auf dem Hausgerät, Dart oder TypeScript in der App), und beide müssten Byte für Byte zueinander passen. Das ist genau die Art Doppelung, vor der ADR 0001 schützen sollte.

## Die Prämissen, gegen die geprüft wird

Aus dem Projektgedächtnis und den ADRs:

| Nr. | Prämisse |
| --- | --- |
| P1 | Local-first: Daten liegen auf den Geräten, die App funktioniert ohne Netz |
| P2 | Kein eigener Server, auch kein erzwungenes Cloud-Backend des Werkzeugs |
| P3 | Abgleich ohne Server (WLAN, Tailscale, Ordner) muss möglich sein |
| P4 | Ende-zu-Ende-verschlüsselt mit Familienschlüssel |
| P5 | Keine nicht vertrauenswürdige Cloud-KI mit Familiendaten (KI zum Entwickeln sieht nur Code, das ist erlaubt) |
| P6 | Funktionen auf dem Gerät: Spracheingabe, Teilen-Ziel, Kachel, Erinnerungen, Update in der App, später On-Device-KI |
| P7 | Bot-Abwehr nie umgehen |
| P8 | Öffentliches Repo: der Code muss als normaler Quelltext in Git liegen |
| P9 | So wenig Aufwand wie möglich, für Nils und für den Betrieb |
| P10 | Android **und** iPhone |

## Die Pfade

### Pfad A: Bei Kotlin bleiben, in natürlicher Sprache am eigenen PC arbeiten

**Was Nils tut:** Er öffnet die Claude-Desktop-App, Reiter „Code“, wählt den Projektordner und sagt auf Deutsch, was er möchte („Die Karte für Termine soll das Datum größer zeigen“, „Füge bei Kontakten ein Feld Geburtstag hinzu“). Claude ändert den Code, startet das Desktop-Fenster mit Hot Reload und Nils sieht die Änderung sofort. Passt sie, legt Claude einen PR an, die Prüfungen in GitHub laufen, nach dem Zusammenführen kommt die neue Version über das Update in der App aufs Handy.

**Was es dafür schon gibt:**

- Claude Code steckt in der Desktop-App, die Kommandozeile ist nicht nötig (Zitat oben). Lokale Sitzungen arbeiten direkt im gewählten Ordner, zeigen Änderungen Datei für Datei als Vergleich und können PRs anlegen ([Desktop-Doku](https://code.claude.com/docs/en/desktop)). Voraussetzung ist ein Pro-, Max-, Team- oder Enterprise-Abo (Quickstart: „Claude Code requires a Pro, Max, Team, or Enterprise subscription.“).
- Desktop-Fenster mit Hot Reload: `./gradlew :shared:hotRunJvm --auto` (PR #23). Änderungen erscheinen in der laufenden App, ohne Neustart.
- Penpot zum Zeichnen per Drag-and-drop, Claude liest und überträgt die Entwürfe (PR #23, `docs/gestaltung/penpot/`).
- Für kleine optische Änderungen direkt in der Vorschau: Android Studio kann laut [Google](https://developer.android.com/studio/gemini/features) „use natural language to update your app UI directly from the Compose preview panel“ und „generate Compose code directly from a design mock“. Dort lassen sich auch lokale Modelle einstellen („Choose an LLM locally installed on your computer“). Das ist eine Ergänzung, kein Muss.
- Sicherheitsnetz: Qualitätstor (`gradle check`, detekt, Abdeckung) und Emulator-Prüfungen laufen bei jedem PR in GitHub. Wenn ein Wunsch etwas kaputt macht, wird der PR rot, bevor etwas auf ein Handy kommt.

**Prämissen:** alle erfüllt, weil sich an der App nichts ändert. Claude sieht beim Entwickeln nur Quelltext, keine Familiendaten (P5).

**Grenzen, ehrlich:**

- Es bleibt Code im Hintergrund. Nils muss ihn nicht lesen, aber Claude schreibt ihn. „No-Code“ heißt hier: Sprache und Zeichnen statt Tippen.
- Kamera, Mikrofon und Teilen gibt es im Desktop-Fenster nicht. Solche Funktionen prüft Nils erst auf dem Handy nach dem Update.
- Nutzungslimits des Claude-Abos. Ein Thread ist schon einmal daran gescheitert. Bei viel Arbeit kann ein höheres Abo nötig werden.
- iPhone braucht weiterhin einen Mac oder einen Build-Dienst, unabhängig vom Pfad (Plan dazu in PR #55).
- Der Projektordner liegt in Synology Drive. Gradle legt beim Bauen zehntausende Dateien in `build/` und `.gradle/` an, Git schreibt ständig in `.git/`. Wenn Synology diese Ordner mitsynchronisiert, kann das langsam werden oder Git beschädigen. **Empfehlung:** für Pfad A einen eigenen Git-Klon außerhalb von Synology (z. B. `C:\dev\familyapp`). Das ist eine Vorsichtsmaßnahme aus Erfahrung mit Sync-Diensten, nicht auf Nils' Rechner geprüft.

**Aufwand:** ein Abend Einrichtung (Desktop-App, Git-Klon, einmal Hot Reload starten). Kein Code wird neu geschrieben.

### Pfad B: Umzug in einen No-Code-/Low-Code-Builder

Geprüft wurden die Builder, die echte Android- **und** iPhone-Apps erzeugen und den Code herausgeben.

#### B1: FlutterFlow (Flutter/Dart, visueller Editor)

- **Arbeitsweise:** Oberfläche per Drag-and-drop im Browser, Abläufe per Klick, eigene KI-Hilfe. Alles, was darüber hinausgeht, als eigener Dart-Code.
- **Kosten und Export** ([Planvergleich](https://docs.flutterflow.io/accounts-billing/plan-comparison), Stand 17.11.2026): Free 0 $ ohne Code-Download und ohne APK-Download. Basic 39 $/Monat (29 $ bei Jahreszahlung) mit Code-Download, APK und eigenen Dart-Paketen. **Push nach GitHub erst ab Pro** mit 80 $/Monat (60 $ jährlich). Für P8 (öffentliches Repo, normaler Git-Ablauf) wäre also Pro nötig: **720 $ im Jahr**.
- **Backend:** Firebase und Supabase sind eingebaut, laut den Planseiten aber nicht Pflicht. Ob eine reine Offline-App vorgesehen ist, sagen die Seiten nicht ausdrücklich. Eigener Speicher auf dem Gerät geht über Dart-Pakete (Custom Code).
- **Abgleich ohne Server, Verschlüsselung:** Flutter kann TCP-Verbindungen und Kryptografie über Dart-Pakete. Im Builder heißt das aber: komplett Custom Code, also das, was Nils vermeiden will.
- **Gegen die Prämissen:** P1/P2 möglich, P3/P4/P6 nur als Custom Code, P8 erst ab Pro, P9 verfehlt (Neuschreiben plus laufende Kosten). Die eingebauten KI-Agenten der Plattform („Create AI agents with OpenAI, Anthropic, and Google“) dürften nicht an Familiendaten (P5).

#### B2: Dyad mit Capacitor (React im WebView)

- **Arbeitsweise:** Chat am eigenen PC wie bei Claude, mit eigenem KI-Schlüssel („Bring your own keys“, [README](https://github.com/dyad-sh/dyad)). Läuft lokal unter Windows und macOS. Lizenz Apache 2.0, außer dem Ordner `src/pro` (Functional Source License). Pro kostet ab 20 $/Monat ([dyad.sh/pro](https://www.dyad.sh/pro)).
- **Mobil:** Laut [Dyad-Doku](https://www.dyad.sh/docs/guides/mobile-app) „experimental support for mobile apps“ über Capacitor; die App „runs in a WebView inside a native app container“ ([Dyad-Blog, 04.02.2026](https://www.dyad.sh/blog/build-mobile-app-with-ai)). Android Studio wird trotzdem gebraucht, für iPhone ein Mac.
- **Abgleich ohne Server:** Der schwächste Punkt. Eine Webseite im WebView kann keine direkten TCP-Verbindungen zu einem anderen Gerät im WLAN öffnen. Dafür bräuchte es ein natives Plugin (Kotlin und Swift) – also wieder nativen Code, den Dyad nicht pflegt. Auch Händlerabrufe aus dem WebView laufen in Browser-Sperren (CORS) und brauchen den nativen HTTP-Weg.
- **Gegen die Prämissen:** P1/P2 ja, P3 nur mit nativen Plugins, P4 neu zu bauen (WebCrypto möglich, aber Kompatibilität mit dem Hausgerät nachweisen), P6 über Plugins, P8 ja, P9 verfehlt. Gegenüber Pfad A gewinnt Nils nichts an „No-Code“: Auch Dyad ist Chat mit einer KI, die Code schreibt, nur in einem schwächeren Stack.

#### B3: Rork (Chat-Builder in der Cloud)

- **Arbeitsweise:** Chat im Browser, App läuft in einem Cloud-Simulator. Laut [Rork-Preisseite](https://docs.rork.com/introduction/subscriptions) (Stand 23.11.2026) erzeugt Rork inzwischen **native Apps**: „iPhone (SwiftUI)“ und „Android (Kotlin + Compose)“. Expo/React Native wird laut Dritten nicht mehr neu angelegt.
- **Kosten und Export:** Free kann nur entwerfen; Bauen ab „Rork Max“ ab 20 $/Monat für 100 Credits, jede Anfrage kostet Credits, der Cloud-Simulator kostet Credits pro Minute. „Paid users own all generated code“, Export über GitHub mit Zwei-Wege-Abgleich ([Code-Export-FAQ](https://docs.rork.com/faq/code-export.md)).
- **Wichtig:** Ein bestehendes Repo wird **nicht weiterbearbeitet**. Rork liest es nur und „writes a fresh native app from what it reads there“ ([Import-Doku](https://docs.rork.com/import/import-from-github.md)). Außerdem entstehen zwei getrennte Apps (Swift für iPhone, Kotlin für Android), also doppelte Logik statt einer geteilten.
- **Gegen die Prämissen:** P1/P2 möglich (eigene Cloud „Rork Cloud“ laut Dritten optional), P3/P4/P6 nativ möglich, aber zweimal neu, P8 ja (bezahlt), P9 deutlich verfehlt. Rork bietet KI-Funktionen in der fertigen App über die eigene Cloud an („Rork AI Cloud in your apps“); die dürften nicht genutzt werden (P5).

#### Weitere geprüfte Werkzeuge, kurz

- **Lovable, Bolt, Appsmith:** Web-Apps, Appsmith braucht dazu einen Server. Für eine local-first Handy-App mit Abgleich ohne Server ungeeignet (siehe auch [ui-werkzeuge.md](../ui-werkzeuge.md)).
- **Figma → Compose (Relay):** von Google eingestellt.
- **Android Studio mit Gemini:** kein Builder, sondern KI in der Entwicklungsumgebung; als Ergänzung in Pfad A aufgenommen.

### Pfad C: Mischform

Sinnvolle Mischformen, alle ohne Neuschreiben:

- **C1 – Builder nur als Skizzenblock.** Nils baut eine Idee in Penpot (kostenlos, schon eingerichtet) oder klickt sie in FlutterFlow Free zusammen, schickt einen Screenshot oder Link, Claude setzt sie in Compose um. Das Ergebnis des Builders wird nie ausgeliefert. Kostenlos, kein Lock-in.
- **C2 – Rork als Ideengeber für Android-Bildschirme.** Weil Rork Kotlin + Compose erzeugt, könnte Claude einzelne Bildschirme von dort übernehmen. Lohnt sich nach heutigem Stand nicht: kostet Credits, und die Übertragung in unser gemeinsames Modul ist Handarbeit.
- **Verworfen – Oberfläche im Builder, Logik in Kotlin.** Flutter-Oberfläche mit Kotlin-Logik über „Platform Channels“ wäre unter Android machbar, unter iPhone aber nur mit einem zusätzlichen Kotlin/Native-Framework. Doppelter Aufbau, doppelte Fehlerquellen, für keinen Gewinn an „No-Code“.

C1 ist praktisch die Ergänzung zu Pfad A, die es mit Penpot schon gibt.

## Bewertung auf einen Blick

✅ erfüllt · ⚠️ nur mit eigenem Code oder mit Einschränkung · ❌ nicht erfüllt

| Kriterium | A: Kotlin + Claude Desktop | B1: FlutterFlow | B2: Dyad + Capacitor | B3: Rork | C1: Skizzen im Builder + A |
| --- | --- | --- | --- | --- | --- |
| Nils arbeitet ohne Code (Oberfläche) | ✅ Sprache, Penpot, Hot Reload | ✅ Drag-and-drop | ✅ Chat | ✅ Chat | ✅ |
| Nils arbeitet ohne Code (Logik, Abgleich) | ✅ Sprache, Claude schreibt | ❌ Custom Dart | ⚠️ Chat, aber native Plugins nötig | ⚠️ Chat, zwei Plattformen | ✅ |
| P1/P2 local-first, kein Server | ✅ besteht | ⚠️ möglich, nicht dokumentiert | ✅ | ⚠️ eigene Cloud optional (Dritte) | ✅ |
| P3 Abgleich ohne Server | ✅ besteht, getestet | ⚠️ neu, Custom Code | ❌ WebView ohne TCP, nur nativ | ⚠️ neu, zweimal | ✅ |
| P4 Familienschlüssel E2E | ✅ besteht, getestet | ⚠️ neu, Kompatibilität nachweisen | ⚠️ neu | ⚠️ neu, zweimal | ✅ |
| P5 keine Cloud-KI mit Familiendaten | ✅ | ⚠️ eingebaute KI meiden | ✅ | ⚠️ „Rork AI Cloud“ meiden | ✅ |
| P6 Funktionen auf dem Gerät | ✅ besteht | ⚠️ Pakete, Custom Code | ⚠️ Plugins | ✅ nativ, neu | ✅ |
| P7 Bot-Abwehr nie umgehen | ✅ | ✅ | ✅ | ✅ | ✅ |
| P8 Code als Git-Repo | ✅ | ⚠️ erst ab Pro (80 $/Monat) | ✅ | ✅ bezahlt | ✅ |
| P10 Android + iPhone aus einer Codebasis | ✅ | ✅ | ✅ | ❌ zwei Apps | ✅ |
| Hausgerät `family-peer` bleibt ohne Doppelung | ✅ | ❌ | ❌ | ❌ | ✅ |
| Laufende Kosten (zusätzlich zum Claude-Abo) | 0 € | 29–80 $/Monat | 0–20 $/Monat + KI-Schlüssel | ab 20 $/Monat, nach Verbrauch | 0 € |
| Umstiegsaufwand | ein Abend | 4–8 Wochen | 5–10 Wochen | 6–12 Wochen | ein Abend |

## Aufwand eines Umzugs, wie er geschätzt ist

Grundlage: 18.400 Zeilen App-Code, 600 Tests, 8 Emulator-Prüfungen, 22 Bedrohungen im Bedrohungsmodell mit zugehörigen Tests. Der heutige Stand ist in zehn Tagen entstanden (176 Commits vom 20. bis 30.11.2026), mit Claude in voller Geschwindigkeit. Ein Neuschreiben ist schneller als das erste Schreiben, weil die Regeln feststehen, aber diese Teile kosten trotzdem Zeit:

1. **Fachlogik und Parser übertragen** (Regel-Engine, Datumsparser, Händler, Zutaten): mechanisch, mit den bestehenden Tests als Vorlage. Etwa 1–2 Wochen.
2. **Abgleich und Verschlüsselung neu bauen**, so dass neue App, alte App und Hausgerät sich weiter verstehen: sicherheitskritisch, braucht Prüfungen mit echten Geräten. Etwa 1–3 Wochen, bei Capacitor mehr (native Plugins).
3. **Gerätefunktionen** (Sprache, Teilen-Ziel, Kachel, Erinnerungen, Selbstupdate, WebView-Rückfall): 1–2 Wochen.
4. **Oberfläche:** im Builder schnell, wenige Tage.
5. **Daten mitnehmen:** Die Familien haben heute schon Daten auf den Handys. Es braucht eine Übernahme aus dem alten Speicherformat. Einige Tage.
6. **Erneut prüfen auf echten Handys** (Kopplung, Abgleich, Update, Teilen): Das kostet vor allem **Nils' Zeit**, wie in den letzten zehn Tagen.

Daraus ergeben sich die Spannen in der Tabelle. Sie sind Schätzungen aus der Codegröße, kein Messwert. In dieser Zeit entstehen keine neuen Funktionen.

## Risiken

| Risiko | Pfad | Wirkung | Gegenmaßnahme |
| --- | --- | --- | --- |
| Nils kommt mit Sprache allein nicht weiter, weil er Ergebnisse nicht beurteilen kann | A | Frust, Abhängigkeit von Claude | Hot Reload zeigt jede Änderung sofort; Qualitätstor in GitHub stoppt Fehler; Probewoche misst genau das |
| Nutzungslimit des Abos | A | Arbeit stockt | kleinere Aufgaben, bei Bedarf höheres Abo |
| Synology synchronisiert Build- und Git-Ordner | A | langsam, Git beschädigt | eigener Klon außerhalb von Synology |
| Builder ändert Preise oder Bedingungen | B | laufende Kosten, Lock-in | nur Werkzeuge mit Git-Export; bei FlutterFlow erst ab Pro |
| Zweite Implementierung von Abgleich und Verschlüsselung | B | Geräte verstehen sich nicht, Sicherheitslücken | Kompatibilitätstests gegen das Hausgerät; besser: vermeiden |
| Wochenlanger Stillstand bei Funktionen | B | Familien warten | – |
| „Experimental“-Status (Dyad mobil) | B2 | Fehler im Werkzeug selbst | – |

## Probelauf vor jeder Entscheidung

Eine Woche, kein Code wird weggeworfen.

**Tag 1, Einrichtung (ein Abend, mit Claude im Thread):**

1. Claude-Desktop-App auf „Brainbug“ öffnen, Reiter „Code“, lokale Sitzung.
2. Repo frisch klonen nach `C:\dev\familyapp` (außerhalb von Synology).
3. Claude startet einmal `gradlew :shared:hotRunJvm --auto`; das Desktop-Fenster mit der Beispielfamilie erscheint.

**Tag 2–6, drei echte Aufgaben, die Nils allein in der Desktop-App erledigt:**

| Aufgabe | Art | Beispiel |
| --- | --- | --- |
| 1 | rein optisch | Abstände, Schriftgröße oder Farbe einer Karte ändern |
| 2 | neues Feld | ein Feld bei Kontakten oder Rezepten ergänzen, das auch abgeglichen wird |
| 3 | kleiner neuer Ablauf | z. B. eine Sortierung oder ein Filter in der Einkaufsliste |

**Woran gemessen wird:**

- Mindestens **2 von 3 Aufgaben** ohne Hilfe aus einem Projekt-Thread bis zum grünen PR.
- Vom Satz bis zur sichtbaren Änderung im Desktop-Fenster **unter 2 Minuten** bei optischen Änderungen.
- Alle Prüfungen in GitHub grün, die neue Version läuft nach dem Update auf dem Handy.
- Nils' eigenes Urteil: „So kann ich arbeiten“ ja/nein.

**Optional parallel, ein Abend:** FlutterFlow Free öffnen und den Bildschirm „Heute“ nachklicken. Nur um zu spüren, ob ein Drag-and-drop-Editor wirklich besser liegt als Sprache. Free kann weder Code noch APK herausgeben; es ist reines Ausprobieren.

**Danach:** Besteht Pfad A, wird diese ADR angenommen und die Arbeitsweise in `docs/` beschrieben. Fällt Pfad A durch, wird genau benannt, woran (Sprache, Tempo, Verständnis), und nur dann ein Builder mit einem kleinen Teil (z. B. nur die Einkaufsliste) als Spike geprüft, bevor über einen Umzug gesprochen wird.

## Entscheidung (vorgeschlagen)

1. Die App bleibt bei Kotlin Multiplatform (ADR 0001 bleibt gültig).
2. Nils arbeitet selbst über Claude Code in der Desktop-App, lokale Sitzung auf einem eigenen Klon, mit Hot Reload zum Ansehen und Penpot zum Zeichnen.
3. Builder werden höchstens als Skizzenblock genutzt; ihr Code wird nicht ausgeliefert.
4. Vor einer Annahme läuft die Probewoche oben.

## Quellen (abgerufen am 30.11.2026)

- Claude Code Desktop: [Quickstart](https://code.claude.com/docs/en/desktop-quickstart), [Doku](https://code.claude.com/docs/en/desktop)
- Android Studio mit Gemini: [Funktionsübersicht](https://developer.android.com/studio/gemini/features) (Stand 05.11.2026), [Transform UI](https://developer.android.com/studio/gemini/transform-ui)
- FlutterFlow: [Planvergleich](https://docs.flutterflow.io/accounts-billing/plan-comparison) (Stand 17.11.2026), [Preise](https://docs.flutterflow.io/accounts-billing/plan-pricing) (Stand 18.11.2026), [Preisseite](https://www.flutterflow.io/pricing)
- Dyad: [README und Lizenz](https://github.com/dyad-sh/dyad), [Mobile App](https://www.dyad.sh/docs/guides/mobile-app), [Blog „Build a Mobile App with AI“](https://www.dyad.sh/blog/build-mobile-app-with-ai), [Dyad Pro](https://www.dyad.sh/pro)
- Rork: [Pläne](https://docs.rork.com/introduction/subscriptions) (Stand 23.11.2026), [Code-Export](https://docs.rork.com/faq/code-export.md), [Import aus GitHub](https://docs.rork.com/import/import-from-github.md); Dritte: [Tailkits](https://tailkits.com/tools/rork/) (21.10.2026)
- Codegröße: gezählt mit `wc -l` auf `main` nach PR #54
