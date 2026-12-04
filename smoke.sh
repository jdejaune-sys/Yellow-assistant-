#!/usr/bin/env bash
# Essai sur émulateur : installe la distribution signée, ouvre l'accueil puis une action rapide.
set -euo pipefail
version=$(grep -o 'android:versionName="[^"]*"' AndroidManifest.xml | cut -d'"' -f2)
adb install "releases/Yellow-Assistant-v$version.apk"
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

wait_for() {
  for attempt in $(seq 1 25); do
    adb shell uiautomator dump /sdcard/jour.xml >/dev/null || true
    if adb shell cat /sdcard/jour.xml | grep -q "$1"; then return 0; fi
    sleep 2
  done
  echo "Texte introuvable : $1"
  adb logcat -d -s AndroidRuntime:E chromium:E
  return 1
}

# Position approximative (météo) accordée d'avance : pas de fenêtre d'autorisation pendant l'essai.
adb shell pm grant fr.jour.assistant android.permission.ACCESS_COARSE_LOCATION || true
adb shell am start -W -n fr.jour.assistant/.Main
wait_for 'À traiter'
# Même intention que le widget et le raccourci « Nouvelle tâche ».
adb shell am start -W -n fr.jour.assistant/.Main --es quick task
wait_for 'Nouvelle tâche'
# Page des comptes connectés.
adb shell am start -W -n fr.jour.assistant/.Main --es quick accounts
wait_for 'Boîtes mail'
# Courses rangées par rayon.
adb shell am start -W -n fr.jour.assistant/.Main --es quick buy
wait_for 'Rayons'

# Vérifie la présence de Yellow dans le partage Android pour PDF et sélections multiples.
for action in SEND SEND_MULTIPLE; do
  matches=$(adb shell cmd package query-activities --brief -a "android.intent.action.$action" -t application/pdf)
  grep -q 'fr.jour.assistant/.Main' <<<"$matches"
done
