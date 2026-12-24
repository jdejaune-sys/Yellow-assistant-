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
  # Textes visibles, pour comprendre l'écran affiché.
  adb shell cat /sdcard/jour.xml | tr '>' '\n' | grep -oE '(text|content-desc)="[^"]+"' | head -60 || true
  adb logcat -d -s AndroidRuntime:E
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
# Onglet Chrono, minuteur ouvert par sa notification.
adb shell am start -W -n fr.jour.assistant/.Main --es quick timer
wait_for 'Secondes'

# Vérifie la présence de Yellow dans le partage Android pour PDF et sélections multiples.
for action in SEND SEND_MULTIPLE; do
  matches=$(adb shell cmd package query-activities --brief -a "android.intent.action.$action" -t application/pdf)
  grep -q 'fr.jour.assistant/.Main' <<<"$matches"
done

# Réveil Yellow : sonnerie lancée comme par l'alarme, écran du réveil sur l'écran verrouillé, puis
# « Arrêter ». Le service n'est pas exporté : il faut adb root (images d'émulateur sans Play Store).
# Sorties lues en entier avant d'y chercher un texte (pipefail et grep -q ne font pas bon ménage).
screen() {
  adb shell uiautomator dump /sdcard/jour.xml >/dev/null || true
  adb shell cat /sdcard/jour.xml || true
}
running() {
  local s
  s=$(adb shell dumpsys activity services fr.jour.assistant || true)
  [[ "$s" == *Player* ]]
}
tap_text() {
  local xml node
  xml=$(screen)
  node=$(printf '%s' "$xml" | tr '>' '\n' | grep -m1 "text=\"$1\"" || true)
  [[ "$node" =~ bounds=\"\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]\" ]] || { echo "Bouton introuvable : $1"; return 1; }
  adb shell input tap $(( (BASH_REMATCH[1] + BASH_REMATCH[3]) / 2 )) $(( (BASH_REMATCH[2] + BASH_REMATCH[4]) / 2 ))
}
if adb root >/dev/null 2>&1 && adb wait-for-device && sleep 3 && [ "$(adb shell id -u | tr -d '\r')" = "0" ]; then
  adb logcat -c
  adb shell pm grant fr.jour.assistant android.permission.POST_NOTIFICATIONS || true
  adb shell appops set fr.jour.assistant USE_FULL_SCREEN_INTENT allow || true
  # Position au réveil : météo réglée sur la position, à Paris, Yellow fermé ; le téléphone est
  # « déplacé » à Lyon (position d'essai). La météo doit y passer pendant que l'écran du réveil est
  # affiché, sans position en arrière-plan.
  adb shell am force-stop fr.jour.assistant
  prefs=/data/data/fr.jour.assistant/shared_prefs
  printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" '<map>' \
    '<string name="mode">gps</string>' '<string name="name">Paris</string>' \
    '<string name="lat">48.85</string>' '<string name="lon">2.35</string>' '</map>' \
    | adb shell "cat > $prefs/weather.xml"
  adb shell "chown \$(stat -c %u:%g $prefs) $prefs/weather.xml; chmod 660 $prefs/weather.xml; restorecon $prefs/weather.xml" || true
  adb shell appops set 2000 android:mock_location allow || true
  for command in 'add-test-provider network' 'set-test-provider-enabled network true' \
    'set-test-provider-location network --location 45.7640,4.8357'; do
    adb shell su 2000 cmd location providers $command || true
  done
  weather_pref() {
    adb shell cat /data/data/fr.jour.assistant/shared_prefs/weather.xml 2>/dev/null \
      | grep -oE "name=\"$1\"( value=\"[^\"]*\"|>[^<]*)" | sed -E 's/.*(>|value=")//; s/"$//' || true
  }
  echo "Météo avant le réveil : $(weather_pref mode) $(weather_pref lat),$(weather_pref lon)"
  adb shell input keyevent KEYCODE_SLEEP
  sleep 2
  adb shell am start-foreground-service -n fr.jour.assistant/.Player -a fr.jour.assistant.RING --ez test true
  wait_for 'Répéter dans 9 min'
  running || { echo "Service du réveil absent"; exit 1; }
  # Position approximative : décalée de 2 ou 3 km au plus par Android.
  here=0
  for attempt in $(seq 1 20); do
    if [[ "$(weather_pref lat)" =~ ^45\.[78] && "$(weather_pref lon)" =~ ^4\.[789] ]]; then here=1; break; fi
    sleep 2
  done
  echo "Météo après le réveil : $(weather_pref mode) $(weather_pref lat),$(weather_pref lon)"
  if [ "$here" != 1 ]; then
    adb shell dumpsys location | grep -iE 'last location|mock|fr.jour' | head -20 || true
    echo "Réveil : position non mise à jour"
    exit 1
  fi
  echo "Réveil : position du moment prise pour la météo, vérifiée"
  tap_text 'Arrêter'
  stopped=0
  for attempt in $(seq 1 15); do
    sleep 2
    xml=$(screen)
    if [[ "$xml" != *'Répéter dans 9 min'* ]] && ! running; then
      stopped=1
      break
    fi
  done
  [ "$stopped" = 1 ] || { echo "Le réveil ne s'est pas arrêté"; adb logcat -d -s AndroidRuntime:E; exit 1; }
  log=$(adb logcat -d || true)
  if [[ "$log" == *'FATAL EXCEPTION'* ]]; then
    adb logcat -d -s AndroidRuntime:E
    exit 1
  fi
  echo "Réveil Yellow : sonnerie, écran du réveil et arrêt vérifiés"
  # Minuteur : sonnerie lancée comme par son alarme, écran « Minuteur terminé » sans Répéter, arrêt.
  adb logcat -c
  adb shell input keyevent KEYCODE_SLEEP
  sleep 2
  adb shell am start-foreground-service -n fr.jour.assistant/.Player -a fr.jour.assistant.RING --ez timer true --ez test true
  wait_for 'Minuteur terminé'
  running || { echo "Service du minuteur absent"; exit 1; }
  xml=$(screen)
  [[ "$xml" != *'Répéter dans'* ]] || { echo "Minuteur : Répéter ne doit pas s'afficher"; exit 1; }
  tap_text 'Arrêter'
  stopped=0
  for attempt in $(seq 1 15); do
    sleep 2
    xml=$(screen)
    if [[ "$xml" != *'Minuteur terminé'* ]] && ! running; then
      stopped=1
      break
    fi
  done
  [ "$stopped" = 1 ] || { echo "Le minuteur ne s'est pas arrêté"; adb logcat -d -s AndroidRuntime:E; exit 1; }
  adb shell am broadcast -n fr.jour.assistant/.Countdown -a fr.jour.assistant.TIMER_CANCEL >/dev/null
  sleep 2
  log=$(adb logcat -d || true)
  if [[ "$log" == *'FATAL EXCEPTION'* ]]; then
    adb logcat -d -s AndroidRuntime:E
    exit 1
  fi
  echo "Minuteur : sonnerie, écran et arrêt vérifiés"
  # Annonce du réveil 30 min avant (réveil fictif) : Ignorer et Ignorer et écouter, puis Ignorer.
  adb logcat -c
  adb shell am broadcast -n fr.jour.assistant/.Soon -a fr.jour.assistant.SOON --ez test true >/dev/null
  sleep 3
  notes=$(adb shell dumpsys notification --noredact || true)
  [[ "$notes" == *'Ignorer et écouter'* ]] || { echo "Annonce du réveil absente"; exit 1; }
  adb shell am broadcast -n fr.jour.assistant/.Soon -a fr.jour.assistant.SKIP --ei id 0 --el when 1 >/dev/null
  sleep 3
  notes=$(adb shell dumpsys notification --noredact || true)
  [[ "$notes" != *'Ignorer et écouter'* ]] || { echo "Annonce du réveil non retirée"; exit 1; }
  # « Ignorer et écouter » : actualités lancées (réseau ou message d'erreur), puis arrêtées.
  adb shell am start-foreground-service -n fr.jour.assistant/.Player -a fr.jour.assistant.NEWS --ei skip 0 --el when 1 >/dev/null
  sleep 5
  adb shell am start-foreground-service -n fr.jour.assistant/.Player -a fr.jour.assistant.END >/dev/null
  sleep 2
  log=$(adb logcat -d || true)
  if [[ "$log" == *'FATAL EXCEPTION'* ]]; then
    adb logcat -d -s AndroidRuntime:E
    echo "Annonce du réveil : plantage"
    exit 1
  fi
  echo "Annonce du réveil : notification, Ignorer et écoute vérifiés"
  # Lecture santé du matin déclenchée à la main (Health Connect non relié : rien n'est lu).
  adb logcat -c
  adb shell am broadcast -n fr.jour.assistant/.Morning -a fr.jour.assistant.MORNING >/dev/null
  sleep 3
  log=$(adb logcat -d || true)
  if [[ "$log" == *'FATAL EXCEPTION'* ]]; then
    adb logcat -d -s AndroidRuntime:E
    echo "Lecture du matin : plantage"
    exit 1
  fi
  echo "Lecture du matin : déclenchement vérifié"
else
  echo "adb root indisponible : essai du réveil Yellow sauté"
fi

# Widget : mise à jour (heure, prochaine alarme, bilan MT5) et relève MT5 sans plantage.
adb logcat -c
adb shell am broadcast -a android.appwidget.action.APPWIDGET_UPDATE -n fr.jour.assistant/.QuickAdd --eia appWidgetIds 1 >/dev/null
# Relève MT5 du widget (alarme non réveillante) : sans compte relié, elle se termine sans plantage.
adb shell am broadcast -a fr.jour.assistant.WIDGET_TICK -n fr.jour.assistant/.QuickAdd >/dev/null
# Bouton ⟳ : relève immédiate (sans compte relié : simple message), et son activité transparente
# (non exportée : adb root), qui se ferme d'elle-même sans tableau ni Tailscale.
adb shell am broadcast -a fr.jour.assistant.WIDGET_NOW -n fr.jour.assistant/.QuickAdd --ez vpn false >/dev/null
if [ "$(adb shell id -u | tr -d '\r')" = "0" ]; then
  adb shell am start -W -n fr.jour.assistant/.Reconnect >/dev/null
  sleep 2
  if adb shell dumpsys activity activities | grep -qE "Hist +#[0-9]+: .*fr\.jour\.assistant/\.Reconnect"; then
    echo "Bouton ⟳ : l'activité transparente ne s'est pas fermée"
    exit 1
  fi
  echo "Bouton ⟳ : activité de relance refermée"
fi
sleep 3
log=$(adb logcat -d || true)
if [[ "$log" == *'FATAL EXCEPTION'* ]]; then
  adb logcat -d -s AndroidRuntime:E
  echo "Widget : plantage à la mise à jour"
  exit 1
fi
echo "Widget : mise à jour vérifiée"

# Tâches dans l'agenda : agenda local d'essai (créé comme un adaptateur de synchronisation : adb
# root), autorisations accordées d'avance, choix de l'agenda dans l'onglet Agenda, tâche datée
# créée par l'assistant, rendez-vous lu dans le fournisseur d'agenda, puis retiré quand la tâche est
# terminée.
# Touche le premier élément dont la ligne du dump correspond à $1, une fois immobile (même position
# sur deux relevés, pour ne pas toucher un volet qui glisse encore) et sur l'écran. Avec $2 = page :
# l'élément doit aussi être au-dessus de la barre du bas (repérée par « Outils »). Sinon, la page
# ou le volet défile lentement avant un nouvel essai.
tap_node() {
  local xml lines nav node again navtop x y size w h
  size=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1)
  w=${size%x*}
  h=${size#*x}
  for attempt in $(seq 1 12); do
    xml=$(screen)
    lines=$(printf '%s' "$xml" | tr '>' '\n')
    navtop=$h
    if [ "${2:-}" = page ]; then
      nav=$(grep -m1 -E '(text|content-desc)="Outils"' <<<"$lines" || true)
      [[ "$nav" =~ bounds=\"\[[0-9]+,([0-9]+)\] ]] && navtop=${BASH_REMATCH[1]}
    fi
    node=$(grep -m1 -E "$1" <<<"$lines" || true)
    if [[ "$node" =~ bounds=\"\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]\" ]]; then
      x=$(( (BASH_REMATCH[1] + BASH_REMATCH[3]) / 2 ))
      y=$(( (BASH_REMATCH[2] + BASH_REMATCH[4]) / 2 ))
      if [ "$y" -lt $(( navtop - 8 )) ] && [ "$y" -gt 0 ] && [ "$x" -lt "$w" ]; then
        sleep 1
        again=$(screen | tr '>' '\n' | grep -m1 -E "$1" || true)
        if [ "$again" = "$node" ]; then
          adb shell input tap "$x" "$y"
          return 0
        fi
        continue
      fi
    fi
    # Glissé lent (sans élan), puis pause : les positions lues ensuite sont stables.
    adb shell input swipe $(( w / 2 )) $(( h * 2 / 3 )) $(( w / 2 )) $(( h / 3 )) 1200
    sleep 2
  done
  echo "Élément introuvable : $1"
  printf '%s' "$lines" | grep -oE '(text|content-desc)="[^"]+"' | head -60 || true
  adb logcat -d -s AndroidRuntime:E
  return 1
}
events() {
  adb shell content query --uri content://com.android.calendar/events --projection title:description:deleted || true
}
if [ "$(adb shell id -u | tr -d '\r')" = "0" ]; then
  adb logcat -c
  adb shell "content insert --uri 'content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name=Essai&account_type=LOCAL' --bind account_name:s:Essai --bind account_type:s:LOCAL --bind name:s:Essai --bind calendar_displayName:s:Essai --bind calendar_color:i:-256 --bind calendar_access_level:i:700 --bind ownerAccount:s:Essai --bind visible:i:1 --bind sync_events:i:1"
  adb shell pm grant fr.jour.assistant android.permission.READ_CALENDAR
  adb shell pm grant fr.jour.assistant android.permission.WRITE_CALENDAR
  adb shell wm size
  adb shell input keyevent KEYCODE_WAKEUP
  adb shell wm dismiss-keyguard
  # Redémarrage (-S) : les essais précédents ont laissé Yellow sur le minuteur.
  adb shell am start -S -W -n fr.jour.assistant/.Main >/dev/null
  wait_for 'À traiter'
  tap_node '(text|content-desc)="Agenda"'
  wait_for 'Mes tâches'
  tap_node '(text|content-desc)="Mettre mes tâches datées dans Google Agenda"' page
  wait_for 'Agenda des tâches'
  tap_node '(text|content-desc)="Essai \(téléphone\)"'
  wait_for 'Tâches datées aussi dans'
  # Assistant ouvert par le raccourci « Dicter » (pas de bouton à chercher plus bas dans la page) :
  # sans reconnaissance vocale, il reste ouvert ; avec, retour ferme la dictée.
  adb shell am start -W -n fr.jour.assistant/.Main --es quick voice >/dev/null
  sleep 3
  focus=$(adb shell dumpsys window | grep -m1 mCurrentFocus || true)
  [[ "$focus" == *fr.jour.assistant* ]] || { adb shell input keyevent KEYCODE_BACK; sleep 2; }
  wait_for 'Proposer une action'
  tap_node 'class="android.widget.EditText"'
  sleep 1
  adb shell input text 'Rappelle-moi%sdemain%s9h%sde%stester%sagenda'
  sleep 1
  # Clavier ouvert : retour le ferme sans fermer le volet.
  ime=$(adb shell dumpsys input_method || true)
  if [[ "$ime" == *'mInputShown=true'* || "$ime" == *'isInputShown=true'* ]]; then
    adb shell input keyevent KEYCODE_BACK
    sleep 1
  fi
  tap_node '(text|content-desc)="Proposer une action"'
  wait_for 'Valider'
  tap_node '(text|content-desc)="Valider"'
  sleep 3
  # Volet encore ouvert (touche perdue) : un second essai.
  if screen | grep -q 'Vérifier la proposition'; then
    tap_node '(text|content-desc)="Valider"'
    sleep 3
  fi
  ev=$(events)
  if [[ "$ev" != *'title=tester agenda, description=Tâche Yellow n° '*', deleted=0'* ]]; then
    echo "$ev"
    screen | tr '>' '\n' | grep -oE '(text|content-desc)="[^"]+"' | head -40 || true
    adb logcat -d -s AndroidRuntime:E
    echo "Agenda : rendez-vous de la tâche absent"
    exit 1
  fi
  echo "Agenda : tâche datée écrite dans l'agenda choisi"
  tap_node '(text|content-desc)="Agenda"'
  wait_for 'tester agenda'
  tap_node '(text|content-desc)="Terminer « tester agenda »"' page
  sleep 3
  ev=$(events)
  if [[ "$ev" == *'title=tester agenda, description=Tâche Yellow n° '*', deleted=0'* ]]; then
    echo "$ev"
    echo "Agenda : rendez-vous non retiré après la tâche terminée"
    exit 1
  fi
  log=$(adb logcat -d || true)
  if [[ "$log" == *'FATAL EXCEPTION'* ]]; then
    adb logcat -d -s AndroidRuntime:E
    echo "Agenda : plantage"
    exit 1
  fi
  echo "Agenda : rendez-vous retiré quand la tâche est terminée"
fi

# Relève de fond : tâche unique 4209 (programmée à l'ouverture), lancée de force, sans plantage.
adb logcat -c
out=$(adb shell cmd jobscheduler run -f fr.jour.assistant 4209 2>&1 || true)
if [[ "$out" == *'Could not find job'* ]]; then
  echo "$out"
  echo "Relève de fond : tâche unique absente"
  exit 1
fi
sleep 5
log=$(adb logcat -d || true)
if [[ "$log" == *'FATAL EXCEPTION'* ]]; then
  adb logcat -d -s AndroidRuntime:E
  echo "Relève de fond : plantage"
  exit 1
fi
echo "Relève de fond : tâche unique exécutée"
