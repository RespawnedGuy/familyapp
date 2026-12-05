#!/usr/bin/env bash
# Installs the APK on a running emulator, starts it, checks the screen, then installs
# an update over it. Usage:
#   emulator-smoke.sh <apk> <update-probe-apk> <out-dir> [previous-release-apk]
set -uo pipefail

APK="$1"; PROBE="$2"; OUT="$3"; PREV="${4:-}"
PKG="io.github.respawnedguy.familyapp"
mkdir -p "$OUT"
API="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
FAILED=0
pass() { echo "OK    $1"; }
fail() { echo "FEHLER $1"; FAILED=1; }
vc() { adb shell dumpsys package "$PKG" | grep -m1 -o 'versionCode=[0-9]*' | cut -d= -f2; }
HERE="$(cd "$(dirname "$0")" && pwd)"
dump() { # writes $OUT/ui.xml
  for _ in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1 && return 0
    sleep 1
  done
  return 1
}
wait_text() { # <regex> <seconds>
  local end=$((SECONDS + $2))
  while [ $SECONDS -lt $end ]; do
    dump && python3 "$HERE/ui-tap.py" "$OUT/ui.xml" "$1" "$PKG" >/dev/null && return 0
    sleep 2
  done
  echo "nicht gefunden: '$1' – sichtbare Texte:"
  grep -o 'text="[^"]\+"' "$OUT/ui.xml" 2>/dev/null | sort -u | head -25 | sed 's/^/    /'
  return 1
}
tap_text() { # <regex> <seconds>
  wait_text "$1" "$2" || return 1
  local xy; xy="$(python3 "$HERE/ui-tap.py" "$OUT/ui.xml" "$1" "$PKG")" || return 1
  adb shell input tap $xy
}

# Heute is a scrolling list: on small screens part of a card can sit below the fold.
# Looks for the text and scrolls the list up a little at a time until it appears.
seek_text() { # <regex> <seconds>
  local size w h
  size="$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1)"; w="${size%x*}"; h="${size#*x}"
  for _ in 1 2 3; do
    dump && python3 "$HERE/ui-tap.py" "$OUT/ui.xml" "$1" "$PKG" >/dev/null && return 0
    adb shell input swipe $((w / 2)) $((h * 3 / 5)) $((w / 2)) $((h * 2 / 5)) 400; sleep 1
  done
  wait_text "$1" "$2"
}

# A pull-request build can have a lower versionCode than the newest public release; the app then
# shows its update banner over the top of the screen. Hide it so the checks see the app itself.
hide_update_banner() {
  if dump && python3 "$HERE/ui-tap.py" "$OUT/ui.xml" "Ausblenden" "$PKG" >/dev/null; then
    tap_text "Ausblenden" 3 && echo "Hinweis: Update-Banner ausgeblendet"
    sleep 1
  fi
}

echo "== Emulator API $API ($(adb shell getprop ro.build.version.release | tr -d '\r'))"
adb shell input keyevent 82 >/dev/null 2>&1 || true   # unlock screen

if [ -n "$PREV" ] && [ -f "$PREV" ]; then
  echo "-- Vorherige Release-Version installieren"
  R="$(adb install "$PREV" 2>&1)"; echo "$R"
  echo "$R" | grep -q Success && pass "vorherige Version installiert (versionCode $(vc))" || fail "vorherige Version ließ sich nicht installieren"
  echo "-- Neue Version darüber installieren (Update)"
  R="$(adb install -r "$APK" 2>&1)"; echo "$R"
  echo "$R" | grep -q Success && pass "Update von vorheriger Release-Version" || fail "Update von vorheriger Release-Version abgelehnt"
else
  R="$(adb install "$APK" 2>&1)"; echo "$R"
  echo "$R" | grep -q Success && pass "Erstinstallation" || fail "Erstinstallation abgelehnt"
fi
NEW_VC="$(vc)"; echo "installiert: versionCode $NEW_VC"

adb logcat -c
START="$(adb shell am start -W -n "$PKG/.MainActivity" 2>&1)"; echo "$START"
echo "$START" | grep -q "Status: ok" && pass "Activity gestartet" || fail "Activity-Start fehlgeschlagen"
sleep 8
adb shell pidof "$PKG" >/dev/null 2>&1 && pass "App läuft nach 8 s noch" || fail "App-Prozess beendet"
adb logcat -d > "$OUT/logcat-api$API.txt"
grep -qE "FATAL EXCEPTION|ANR in $PKG" "$OUT/logcat-api$API.txt" && fail "Absturz/ANR im Logcat" || pass "kein Absturz im Logcat"

hide_update_banner
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
adb pull /sdcard/ui.xml "$OUT/ui-api$API.xml" >/dev/null 2>&1
grep -q 'text="FamilyApp"' "$OUT/ui-api$API.xml" && pass "Startbildschirm zeigt \"FamilyApp\"" || fail "Text \"FamilyApp\" nicht auf dem Bildschirm"
adb exec-out screencap -p > "$OUT/screen-api$API.png" || true

echo "-- Kernweg: Familie anlegen, per Text erfassen, Karte mit einem Tap bestätigen, Neustart"
adb shell pm grant "$PKG" android.permission.RECORD_AUDIO >/dev/null 2>&1 || true
# Android 13+: the app asks once when the first deadline is confirmed; granted here so no system dialog covers the screen.
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
if tap_text "@EditText" 20; then
  sleep 1; adb shell input text "Nils"; sleep 1
  # Enter = "Fertig" on the keyboard. On small screens the open keyboard can cover the button.
  adb shell input keyevent 66; sleep 2
  dump && python3 "$HERE/ui-tap.py" "$OUT/ui.xml" "Los geht.s" "$PKG" >/dev/null && tap_text "Los geht.s" 5
  # First-start setup follows the name; it must move on with "Weiter" and end at once with "Später".
  wait_text "Schritt 1 von [0-9]+" 10 && pass "Ersteinrichtung startet nach dem Namen" || fail "Ersteinrichtung fehlt nach dem Namen"
  tap_text "Weiter" 5 && wait_text "Schritt 2 von [0-9]+" 5 && pass "Ersteinrichtung: Weiter führt zum nächsten Schritt" \
    || fail "Ersteinrichtung: Weiter führt nicht weiter"
  tap_text "Später" 5 && pass "Ersteinrichtung mit \"Später\" beendet" || fail "\"Später\" fehlt in der Ersteinrichtung"
  wait_text "Heute" 10 && pass "Familie angelegt (Onboarding)" || fail "Onboarding abgeschlossen, aber \"Heute\" fehlt"
else
  fail "Onboarding-Feld fehlt"
fi
hide_update_banner
# Nils, 04.12.2026: empty sections are hidden, heading included; a day with nothing open shows nothing.
inbox_gone() {
  for _ in 1 2 3 4 5; do
    if dump && ! python3 "$HERE/ui-tap.py" "$OUT/ui.xml" "Eingang|Mach ich|Alles sortiert.*|Heute hat niemand.*" "$PKG" >/dev/null; then return 0; fi
    sleep 2
  done
  return 1
}
inbox_gone && pass "leeres Heute zeigt keine leeren Abschnitte" || fail "leeres Heute zeigt noch leere Abschnitte"
tap_text "Erfassen" 10 && pass "Erfassen geöffnet" || fail "Erfassen-Knopf fehlt"
tap_text "Tippen" 15 && pass "Wechsel zu Tippen im Erfassen-Blatt" || fail "\"Tippen\" im Erfassen-Blatt fehlt"
# The Android 8 keyboard autocorrects "bis" to "bus" after the space; the title check allows that.
# On API 36 the first key events can get lost while the keyboard is still opening (seen 27.11.2026:
# only "Rstag" arrived). The field is checked before saving; a cut-off text is cleared and typed once more.
for attempt in 1 2; do
  sleep 2; adb shell input text "Hausschuhe%sbis%sDonnerstag"; sleep 1
  if dump && grep -qE 'text="Hausschuhe b.s Donnerstag' "$OUT/ui.xml"; then break; fi
  [ $attempt -eq 1 ] || break
  echo "Hinweis: getippter Text kam unvollständig an, Feld wird geleert und neu getippt"
  adb shell input keyevent KEYCODE_MOVE_END
  adb shell input keyevent $(for _ in $(seq 40); do printf 'KEYCODE_DEL '; done)
done
adb shell input keyevent 66; sleep 2
if dump && python3 "$HERE/ui-tap.py" "$OUT/ui.xml" "Speichern" "$PKG" >/dev/null; then tap_text "Speichern" 5; fi
wait_text "Hausschuhe b.s Donnerstag.*" 10 && pass "Eintrag liegt im Eingang" || fail "Eintrag nicht im Eingang"
seek_text ".*bis (Morgen|Do [0-9]{2}\.[0-9]{2}\.).*" 5 && pass "Regel hat das Datum vorgeschlagen" || fail "Datumsvorschlag fehlt"
adb exec-out screencap -p > "$OUT/screen-inbox-api$API.png" || true
seek_text "Mach ich" 10 && tap_text "Mach ich" 5 && pass "Karte mit einem Tap bestätigt" || fail "\"Mach ich\" fehlt"
# The empty inbox is not shown at all, heading included; the entry now stands under "Zu tun für dich".
inbox_gone && pass "leerer Eingang ausgeblendet" || fail "Eingang nach dem Bestätigen noch sichtbar"
# Quality plan P1-1: a confirmed deadline plans a reminder alarm (after a 2 s debounce).
sleep 4
adb shell dumpsys alarm | grep -q "$PKG" && pass "Erinnerung für die Frist geplant" || fail "kein Erinnerungs-Wecker geplant"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null 2>&1
sleep 2; hide_update_banner
wait_text "Hausschuhe b.s Donnerstag.*" 20 && pass "Eintrag übersteht Neustart (unter \"Meins\")" || fail "Eintrag nach Neustart weg"
adb exec-out screencap -p > "$OUT/screen-today-api$API.png" || true
# Klickwege Küche K1 (acceptance criterion 1): three groceries spoken or typed go onto the shopping
# list as three lines, without a further tap and without an inbox card. Words that are English too:
# the Android 8 keyboard autocorrects German ones ("Milch, Eier und" became "Mulch, Wire understand").
tap_text "Erfassen" 10 || fail "Erfassen für die Einkaufsliste nicht geöffnet"
# Speech starts at once; on API 36 Google may now offer its offline speech model in a system dialog.
sleep 2
if dump && grep -q 'text="Download.*update' "$OUT/ui.xml"; then
  xy="$(python3 "$HERE/ui-tap.py" "$OUT/ui.xml" "Cancel|Abbrechen")" && adb shell input tap $xy
  sleep 1; echo "Hinweis: Download-Dialog der Spracherkennung geschlossen"
fi
tap_text "Tippen" 15 || fail "\"Tippen\" für die Einkaufsliste fehlt"
sleep 2; adb shell input text "Butter,%sPizza,%sSalami"; sleep 1
adb shell input keyevent 66; sleep 1
if dump && python3 "$HERE/ui-tap.py" "$OUT/ui.xml" "Speichern" "$PKG" >/dev/null; then tap_text "Speichern" 5; fi
wait_text "Auf der Einkaufsliste: Butter.*" 10 && pass "Erfassen erkennt Einkauf (3 Dinge)" || fail "Einkauf nicht erkannt"
tap_text "Familie" 10 && tap_text "Einkauf" 10 && seek_text "Pizza" 10 \
  && pass "Pizza steht auf der Einkaufsliste" || fail "Einkaufsliste ohne Pizza"
adb exec-out screencap -p > "$OUT/screen-shopping-api$API.png" || true
tap_text "Heute" 10 || true
adb logcat -d > "$OUT/logcat-core-api$API.txt"
grep -qE "FATAL EXCEPTION|ANR in $PKG" "$OUT/logcat-core-api$API.txt" && fail "Absturz/ANR im Kernweg" || pass "kein Absturz im Kernweg"

echo "-- Update-Probe (versionCode +1, gleicher Schlüssel) darüber installieren"
R="$(adb install -r "$PROBE" 2>&1)"; echo "$R"
PROBE_VC="$(vc)"
if echo "$R" | grep -q Success && [ "$PROBE_VC" -gt "$NEW_VC" ]; then pass "Update auf versionCode $PROBE_VC"; else fail "Update-Probe abgelehnt"; fi
# Quality plan P0-7: data written before an update must still be there afterwards.
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null 2>&1
sleep 2; hide_update_banner
wait_text "Hausschuhe b.s Donnerstag.*" 20 && pass "Eintrag übersteht das Update" || fail "Eintrag nach Update weg"

echo
[ $FAILED -eq 0 ] && echo "ERGEBNIS API $API: alle Prüfungen bestanden" || echo "ERGEBNIS API $API: mindestens eine Prüfung fehlgeschlagen"
exit $FAILED
