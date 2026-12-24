---
name: yellow-assistant
description: Travailler sur l'application Android Yellow Assistant (fr.jour.assistant) - architecture WebView + pont Java, contraintes Play Protect, tests, compilation sans Gradle, publication et signature d'une version. À utiliser pour toute modification du code, des ressources, du manifeste ou des workflows de ce dépôt, et pour publier une nouvelle version.
---

# Yellow Assistant

Assistant personnel Android en français. L'interface est une page web locale (`assets/`) affichée
dans une WebView ; `src/fr/jour/assistant/` contient le pont Java (`Device`) et les composants
Android.

## Règles à ne jamais enfreindre

- **Aucune permission sensible à la fraude** dans `AndroidManifest.xml` : pas de `READ_SMS`,
  `RECEIVE_SMS`, ni de service `BIND_NOTIFICATION_LISTENER_SERVICE` ou
  `BIND_ACCESSIBILITY_SERVICE`. Play Protect bloque alors l'installation depuis le navigateur
  (c'est arrivé à la v0.1.0). Toute nouvelle permission doit être justifiée.
- **Aucune dépendance** : la compilation (`build.sh`) n'utilise que `aapt`, `javac`, `d8` et
  `android.jar`. Pas de Gradle, pas de bibliothèque Java ou JavaScript. Les appels HTTP passent par
  `HttpURLConnection` (`Ai.java`, `Relay.java`, `OAuth.java`) ; IMAP est implémenté dans `Imap.java`
  (TLS implicite, nom d'hôte vérifié) et le décodage des mails dans `Mime.java`.
- **Ouvrir une autre application** : seulement par `Device.openApp(id)`, avec une liste fermée
  (`apps` dans `Main.java`) et le paquet déclaré dans `<queries>` du manifeste (sans quoi
  Android 11+ le dit absent). Pas de `QUERY_ALL_PACKAGES`. Exception : les podcasts de la routine
  du matin s'ouvrent par `Device.openMedia(url)` (`ACTION_VIEW`), réservé aux liens https sans
  identifiants (`Routine.httpsLink`, même règle que `validLink` en JavaScript).
- **HTTP en clair seulement vers le réseau privé** : `usesCleartextTraffic="true"` existe pour le
  tableau ClaudeV10, servi en HTTP sur Tailscale. `V10.normalize` refuse le HTTP vers toute adresse
  publique (seuls 100.64.0.0/10, `*.ts.net`, 10/8, 172.16/12, 192.168/16) ; tout autre appel
  réseau doit rester en HTTPS.
  Exception : les actualités du réveil (flux RSS, épisode, radio en direct) acceptent http, car
  beaucoup de flux et de radios l'utilisent ; contenu public, sans identifiants (`News.webLink`),
  seuls l'adresse audio et le titre en sont tirés.
- **Page web fermée** : CSP stricte dans `index.html`, navigation bloquée, seules les ressources
  listées dans `Main.ASSETS` sont servies. Un nouveau fichier dans `assets/` doit y être ajouté.
  Jamais d'`innerHTML` : construire le DOM avec `put()`, `btn()`, `field()` (texte via
  `textContent`).
- **Secrets hors de la page** : les clés API Claude (`claude`) et Meta (`muse`), les mots de passe IMAP
  (`mail:<id>`), les jetons Outlook (`oauth:<id>`), le code MT5 (`relay`), le mot de passe et le
  cookie du tableau ClaudeV10 (`v10`, `v10c`) sont chiffrés par
  `Secrets.java` (Android Keystore) et ne remontent jamais en JavaScript. Ils n'entrent pas dans
  `localStorage`, donc pas dans les sauvegardes.
- **Lecture seule** : la relève IMAP n'utilise que `EXAMINE` et `BODY.PEEK` ; seule la suppression
  demandée (`Mail.trash`) fait `SELECT` puis `UID MOVE` vers la corbeille (`\Trash`, sinon nom
  usuel ; à défaut COPY + `\Deleted` + EXPUNGE). Health Connect uniquement des permissions
  `READ_*` ; l'Expert Advisor MT5 ne passe aucun ordre.
- **Réveil Yellow** : `USE_EXACT_ALARM` (et `SCHEDULE_EXACT_ALARM` jusqu'à Android 12L) pour
  `setAlarmClock`, `USE_FULL_SCREEN_INTENT` pour l'écran du réveil, `FOREGROUND_SERVICE` +
  `FOREGROUND_SERVICE_MEDIA_PLAYBACK` pour sonner puis lire les actualités, `WAKE_LOCK`,
  `VIBRATE`. Aucune n'est sensible pour Play Protect. Seuls les réveils Yellow comptent
  (l'Horloge Samsung et sa routine « Journal du réveil » ont été retirées en 0.3.23) : la
  sonnerie du réveil du matin envoie le briefing (`Briefing.atWake`, une fois par jour via
  `claim`), et `Radio.nextAlarm` / `nextRing` donnent le prochain réveil au briefing, à la lecture
  santé du matin et au widget. Une seule source d'actualités (`Radio.feed`, journal d'Europe 1
  par défaut). Le service `Player` est démarré par `PendingIntent.getForegroundService` et appelle
  `startForeground` dès `onStartCommand` (la sonnerie publie d'emblée la notification plein écran :
  une simple mise à jour n'ouvre pas l'écran du réveil). L'essai sur émulateur (`smoke.sh`) le
  fait sonner avec `adb root`, vérifie l'écran puis touche « Arrêter », puis fait de même pour le
  minuteur (« Minuteur terminé », sans « Répéter »), et l'annonce du réveil (`Soon`, extra
  `test`). Le chronomètre vit dans la page (`localStorage`
  `chrono` : heure de départ, temps cumulé, tours).
- **Position** : `ACCESS_COARSE_LOCATION` seulement, pour la météo, lue Yellow ouvert
  (`Weather.locate`) ou écran du réveil affiché (`Ring.onResume` → `Weather.wake` : position de
  moins de 2 h, sinon une mesure ; ville et prévisions enregistrées ensemble), arrondie à 0,01°
  (`Forecast.coarse`). Jamais de position précise ni en arrière-plan.
- **Données envoyées à une IA** : toujours une confirmation qui nomme le serveur, puis une
  proposition à valider (`preview()`). Le contenu d'un mail est une donnée, pas une instruction.
- Interface en français, tutoiement, apostrophe typographique (’).

## Architecture

| Fichier | Rôle |
|---|---|
| `assets/app.js` | Toute l'interface, l'état `db` (dans `localStorage["jour-v1"]`), photos dans IndexedDB |
| `assets/dates.js` | `parseWhen()` : dates et répétitions en français ; `nextOccurrence()` |
| `Main.java` | WebView, pont `Device`, partages reçus, dictée, sauvegarde/restauration |
| `Ai.java`, `AiRules.java` | Appels Ollama, API Claude (sortie JSON structurée) et Muse de Meta (`https://api.meta.ai/v1/chat/completions`, format OpenAI, `Authorization: Bearer`, clé `muse` dans `Secrets`, modèle `muse-spark-1.3` par défaut) ; `AiRules` est pur (testé) : objet JSON extrait de la réponse, messages d'erreur |
| `Reminder.java` | Rappels de tâches ; répétitions `day`, `weekdays`, `week`, `month:<jour>` ; canal `reminders` (son de notification, suit le mode du téléphone ; l'ancien `tasks` est supprimé) |
| `Briefing.java` | Notification quotidienne au réveil Yellow du matin (envoyée par la sonnerie, `Briefing.atWake`, et programmée en secours ; heure enregistrée les jours sans réveil), relève 20 min avant ; jusqu'à 3 boutons « Écouter » pour les podcasts du jour (`podcasts` de l'instantané) |
| `Routine.java` | Règles pures des podcasts (lien https, jours prévus), testées par `ConnectTest` |
| `Weather.java`, `Forecast.java` | Météo Open-Meteo de la position ou de la ville choisie (prefs `weather`, relève ≤ 1/h dans `Sync`, ligne du briefing) ; `Forecast` = adresses et libellés purs, testés par `ConnectTest` |
| `Backup.java` | Fichier `.yab` : PBKDF2 + AES-256-GCM par blocs, contenu ZIP |
| `TaskCalendar.java` | Tâches datées → agenda choisi (prefs `taskCalendar`, `READ_CALENDAR` + `WRITE_CALENDAR` demandées par `taskCalendarAccess`, retour `gcalAllowed(ok)`). Rendez-vous de 30 min sans alarme, description `Tâche Yellow n° <id>` : `put`/`remove` ne touchent qu'à un rendez-vous qui porte cette description. Côté page : `syncTaskEvents()` dans `save()`, champs `gcal` (id du rendez-vous) et `gcalSig` (agenda, titre, début) |
| `QuickAdd.java`, `res/layout/widget.xml` | Widget transparent : heure, prochaine alarme, météo du jour (`glance_weather` : `Weather.widgetLine` → `Glance.weatherLine`, ville en dernier, prévisions déjà relevées, cachée sans prévision du jour ou si `Glance.weatherFits` est faux ; l'heure laisse sa place via `Glance.clockSize(w, h, true)` ; `Weather.refresh` redessine le widget), solde MT5 + PNL total, scores sommeil / énergie, ajout rapide ; raccourcis dans `res/xml/shortcuts.xml`. Bouton ⟳ (`quick_sync`, caché sans compte MT5) → activité transparente non exportée `Reconnect` (`Tailscale.restart` avec rappel, 2,5 s à l'écran pour reconnecter par `AutomationActivity`) → diffusion `QuickAdd.NOW` (extra `vpn`) : `QuickAdd.now` (préférences `busy`/`busyText` → « Tailscale… »/« Relève… », `SyncRules.VPN_SETTLE_MS` puis `Tailscale.awaitVpn`, `Sync.mt5(c, 5000, 30000, 0)`, message `SyncRules.tapMessage`, moins de 60 s) |
| `Glance.java` | Pur (testé) : textes du widget, PNL total du compte (règle de `mt5Totals()` dans `app.js`), taille de l'heure |
| `Vault.java` | Coffre d'identifiants (Keystore avec authentification), non sauvegardé |
| `Mail.java`, `Imap.java`, `Mime.java` | Comptes mail (prefs `mail`), relève IMAP, boîte `files/mailbox.json` (300 derniers) |
| `OAuth.java` | Connexion Outlook : code d'autorisation + PKCE, redirection `fr.jour.assistant://oauth` |
| `Relay.java`, `RelayCrypto.java`, `mt5/YellowBrief.mq5` | Bilan MT5 chiffré via ntfy.sh (format `YB2`, voir ci-dessous) |
| `Health.java`, `Scores.java`, `Privacy.java` | Lecture Health Connect (API 34+), scores Yellow, page de confidentialité exigée |
| `News.java` | Pur (testé) : lecture d'un flux RSS (dernier épisode audio), lien Apple Podcasts, prochaine heure du réveil |
| `Radio.java` | Réveils Yellow : liste `alarms` (préférences `wake`, l'ancien réveil unique migré en réveil 1), seul le plus proche est programmé par `setAlarmClock` (extra `id`), répétition par réveil (`snoozeMin`), recherche Apple Podcasts, relève du flux |
| `Alarms.java` | Pur (testé) : prochain réveil d'une liste, durée de répétition (1 à 60 min, 9 par défaut), durée lisible du minuteur |
| `Countdown.java` | Minuteur (préférences `timer`) : `setExactAndAllowWhileIdle` vers `Player.RING` (extra `timer`), pas `setAlarmClock` pour ne pas devenir la prochaine alarme ; notification du décompte avec Pause, Reprendre, Annuler (récepteur non exporté) |
| `Player.java` | Service de premier plan `mediaPlayback` : sonnerie (`RING`, extras `id` du réveil ou `timer`), `STOP` → actualités du réveil, `SNOOZE` (durée du réveil), `NEWS`, `TOGGLE`, `END`. Verrou de veille `yellow:wake` (non compté) seulement pendant la sonnerie (`RING_LIMIT` + 1 min) et le chargement (`LOADING_LOCK`, 3 min) ; en lecture, `MediaPlayer.setWakeMode` suffit (relâché en pause) ; en pause plus de `PAUSE_LIMIT` (15 min) : `end()` |
| `Ring.java` | Écran du réveil ou du minuteur (par-dessus le verrouillage, ouvert par la notification plein écran, ou directement par `Player` quand Yellow est à l'écran (`Main.shown`) ; « Répéter dans N min » pour un réveil seulement) |
| `Soon.java` | Annonce silencieuse 30 min avant la sonnerie (`Alarms.SOON`, programmée par `Radio.schedule`) : « Ignorer » (`Radio.skip` : réveil unique désactivé, réveil répété → champ `skip`) et « Ignorer et écouter » (`Player.NEWS` avec extras `skip`, `when`) ; préférence `soon` = sonnerie déjà annoncée |
| `Turbo.java`, `TurboRules.java`, `assets/turbo-scores.gs` | Scores Samsung Health du matin vers le Sheet TurboTracker : script Apps Script autonome (`%SHEET_ID%`, `%TOKEN%` remplacés par `Turbo.script`), déployé en application Web par l'utilisateur ; POST `samsung_scores` (jeton `turbo_token` chiffré par `Secrets`), redirection 302 suivie en GET ; préférences `turbo` (`url`, `sheet`, `pending` 14 jours au plus, `sent`, `error`) ; renvoi par `Sync.run`. `TurboRules` est pur (testé) ; le script est testé par `tests/turbo-scores.test.js` (Sheet simulé). Ne jamais mettre l'identifiant réel du Sheet dans le dépôt (public) |
| `V10.java` | Bilan MT5 lu sur la page « Trades » du tableau ClaudeV10 (connexion `/connexion`, cookie de session, lecture seule) ; à chaque relève, `/reel.json` (même session, `pollReal`) : bloc `compte` (sinon `RealRules.closedTrades` : solde de fin de `depuis_debut`, `partial`) gardé sous `real` (404 ou illisible : effacé, erreur sous `realError`, widget « Démo » via `Glance.accountLabel`), renvoyé à la page par `V10.status` (`accts.v10.real`) |
| `RealRules.java` | Pur (testé) : lecteur JSON minimal et bloc `compte` de `/reel.json` (solde, equite, positions, latent, jour, semaine, alerte ou `alerte_arret`, t, devise, serveur) → bilan `src: "reel"` ; ligne du briefing. Le compte réel passe en premier : widget (`QuickAdd.realLines`, « Réel »), tuile et carte MT5 (`realAccount`, `realSection` dans app.js), briefing (`V10.briefingLine`) |
| `Sync.java`, `SyncRules.java` | JobService unique `JOB` 4209 (15 min, réseau, `setRequiresBatteryNotLow`) ; les anciennes tâches 4207 (complète) et 4208 (MT5) sont annulées par `Sync.schedule` (et au démarrage d'une ancienne tâche). `Sync.background` : rien si `Sync.saving` (économie d'énergie ou < 15 %, hors charge) ; `Sync.mt5` si le marché est ouvert (`SyncRules.marketClosed` : samedi 00:30 → lundi 00:00 heure serveur MT5, via `Glance.serverOffset`) et sans relève depuis 10 min (`SyncRules.fresh`, préférence `sync.mt5`) ; `others` (mails, météo, `Turbo.send`) si `SyncRules.fullDue` (25 min, préférence `sync.full`). `Sync.run(c, health)` (page, briefing) : tout, MT5 pas refait avant 15 s. Widget : `QuickAdd.tick` à `SyncRules.tickAt` (15 min après `Sync.lastMt5`, réouverture si marché fermé), rien en économie d'énergie. La page appelle `Device.mt5Sync` à l'ouverture puis chaque minute (`mt5Tick`, sauf `Device.marketClosed()`), et `Device.healthRefresh("")` à l'ouverture si la lecture a plus de 20 min (`healthNow`) ; relève automatique silencieuse, redessin seulement si l'affichage change. `SyncRules` est pur (testé dans ConnectTest) |
| `Morning.java` | Lecture santé du matin (alarme `MORNING`) : réveil du jour entre 3 h et 9 h, sinon 9 h (`Scores.morningRead`, testé) ; relectures +15/+30/+60 min si la nuit manque ; reprogrammée au changement d'alarme, au démarrage et à l'ouverture. Arrière-plan : `READ_HEALTH_DATA_IN_BACKGROUND` (Android 15+) |

La règle de répétition existe en double (`nextOccurrence` en JS, `Reminder.next` en Java) : toute
modification doit être faite des deux côtés. Le PNL total du compte (`mt5Totals` en JS ; le widget
affiche, lui, les positions en cours : `Glance.live`, même choix de bilan que `Glance.balance`) : d'abord `acctDay`/`acctWeek` et
`basketDay`/`basketWeek`, lus par `V10.parse` dans les tuiles « Compte du jour » et « Hors V10 du
jour » du tableau ClaudeV10 (solde du compte relevé par le tableau dans le heartbeat V10 :
solde − solde à minuit serveur, aucun EA de plus ; `acctTracked`/`acctNote` quand la tuile vaut
« — »), sinon, sans tableau, le bilan YellowBrief reçu par ntfy. Plus de PNL du panier saisi à la main ;
la page n'envoie au widget que `separate` et les scores manuels (`Device.widgetSet`). Scores du widget
(`QuickAdd.scores`) : vrais scores Samsung saisis le jour même (`Glance.sameDay`), sinon scores
calculés Health Connect, sinon scores saisis il y a moins de 36 h. L'heure du
widget est dimensionnée en code (`Glance.clockSize`, options du widget) pour que les deux
colonnes se centrent l'une sur l'autre. Thèmes de couleur : classes `theme-wake`, `theme-mt5`,
`theme-health`, `theme-mail` (cartes, tuiles, outils) et `html.wake-tab` / `html.mail-tab`
(pages), valeurs dans `THEME_BG` (app.js) et `--wake-bg`… (style.css). Relance de Tailscale :
`Tailscale.java` (activité `AutomationActivity`, sinon récepteur `IPNReceiver`, paquet
`com.tailscale.ipn` déclaré dans `<queries>`). Les actions rapides passent par l'extra `quick`
(`task`, `voice`, `buy`, `note`, `accounts`, `home`) reçu par `quick()` dans `app.js`.

Côté page, `pull()` importe les mails relevés (`Device.mails(db.mailSeq)`, dédoublonnés par
`mailId`), le dernier bilan MT5 (`db.metrics.MT5.auto`, `src: "v10"` s'il vient du tableau
ClaudeV10) et les données de santé. Les rappels asynchrones du pont sont `mailAdded`, `v10Ready`,
`synced`, `healthReady`, `turboReady` et `turboSent` (jeton + erreur). Les assistants de connexion (mail, ClaudeV10, Sheet TurboTracker) passent
par `wizard(titre, données, plan)` : une étape par écran, `plan(données)` recalculé à chaque
écran, étape « result » pour la réussite ou l'erreur avec son remède. Courses : rayons dans
`db.cats` (créés, renommés, réordonnés dans l'appli), rayon retenu par article (`good.cat`),
deviné par `guessCat()`. Interface :
thème clair type One UI (`style.css`), icônes SVG au trait dans `ICONS`, aides `icon()`,
`ibtn()`, `round()`, `badge()`, `tile()`, `ring()`, `stat()`. Feuilles : `openBox()` / `closeBox()`
sur `#dialog`, fermées aussi en glissant vers le bas (`sheetSwipe`, évènements tactiles non
passifs, seulement si la feuille et l'élément touché ne sont pas défilés). Mails : sélection
multiple dans `picked` (Set d'`id`, remis à `null` par `go()` et `back()`), `deletePicked()`
envoie les `mailId` à `trashMails()` et retire les autres de Yellow. Tuile MT5 : `mt5Tile()`.

**Relais MT5** : message `YB2:<nonce hex>:<chiffré hex>:<mac hex>`, AES-256-CTR (compteur sur les
4 derniers octets du nonce), HMAC-SHA256 sur `"YB2" || nonce || chiffré`. Clés
`SHA256("yellow-enc" || secret)` et `SHA256("yellow-mac" || secret)`, sujet ntfy
`"yellow-" + 32 premiers hex de SHA256("yellow-topic" || secret)`, secret de 20 octets affiché en
base32 (8 groupes de 4). Toute modification doit rester identique dans `RelayCrypto.java` et
`YellowBrief.mq5` ; `ConnectTest` contient un vecteur de référence.

## Tests

```bash
node tests/dates.test.js                       # compréhension des dates (date de référence fixe)
javac -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" -d /tmp/t \
  src/fr/jour/assistant/*.java tests/java/fr/jour/assistant/*.java
java -cp /tmp/t fr.jour.assistant.BackupTest   # chiffrement des sauvegardes
java -cp /tmp/t fr.jour.assistant.ConnectTest  # MIME, IMAP simulé, relais MT5, scores santé
node tests/ui.test.js                          # interface dans Chromium (Playwright), pont simulé
```

Sans SDK Android (environnement sans accès à dl.google.com), le jar
`org.robolectric:android-all` de Maven Central sert de classpath, mais il ne contient pas
`android.health.connect` : pour compiler `Health.java`, utiliser le `android.jar` de l'API 35
(par exemple via un clone partiel de `github.com/Sable/android-platforms`).
La CI exécute les tests Node et Java avant `build.sh`, **avec seulement les classes compilées
sur le classpath** (`android.jar` ne sert qu'à compiler) : le code testé ne doit utiliser ni
`org.json` ni aucune classe Android à l'exécution (d'où `V10.parse` qui renvoie une `Map`)). Une classe
qui *attrape* `JSONException` ne se charge même pas (le vérificateur charge les types des blocs
`catch`) : les règles testées vont dans une classe pure à part (`Routine`, `Forecast`).
Lancer les tests Java localement de la même façon, sans `android-all` au classpath, sinon ils
passent en local et échouent en CI (arrivé à la v0.3.0). Formater le JavaScript et le CSS avec
`npx prettier@3 --print-width 100 --write assets/*.js assets/*.css`.

## Publier une version

1. Incrémenter `android:versionCode` et `android:versionName` dans `AndroidManifest.xml`, mettre à
   jour le README (nom du fichier à télécharger).
2. Pousser : le workflow « Construire Yellow Assistant » compile et, faute de
   `releases/Yellow-Assistant-v<version>.apk`, publie l'APK non signé sur la branche
   `compilation-<sha du commit>`.
3. Récupérer cet APK et le signer **avec la clé de distribution** (sinon Android refuse la mise à
   jour et il faut désinstaller, ce qui efface les données), sans rien modifier d'autre :
   `verify_payload.py` exige un contenu identique à la compilation. La clé est conservée hors du
   dépôt, dans le Google Drive du propriétaire (dossier privé « Yellow Assistant – clé de signature
   (privé) ») : `yellow-assistant-release.p12`, alias `yellow`, mot de passe dans le LISEZ-MOI du
   même dossier. Certificat SHA-256 :
   `ec137338f49ef7050c7156ec7c42553352b5e158f172818785aed5a633840473` (vérifié par la CI).
   `apksigner sign --ks yellow-assistant-release.p12 --ks-key-alias yellow --v1-signing-enabled false`
   (minSdk 28 : la signature v2 suffit). Ne copier la clé que dans le scratchpad, jamais dans le dépôt.
4. Ajouter l'APK signé dans `releases/` et pousser : la CI vérifie signature et contenu, puis
   `installation.yml` l'installe sur un émulateur (`smoke.sh`). Garder seulement la dernière
   version dans `releases/`. Attendre le succès de l'essai sur émulateur : il a détecté un plantage
   au lancement de la v0.2.0 (JobScheduler exige `ACCESS_NETWORK_STATE` pour une contrainte réseau).
   Si l'essai échoue, retirer l'APK, corriger et publier une version supérieure.
5. **Envoyer à l'utilisateur le lien direct de l'APK après chaque mise à jour**, une fois l'essai
   sur émulateur réussi :
   `https://github.com/jdejaune-sys/Yellow-assistant-/raw/<branche>/releases/Yellow-Assistant-v<version>.apk`
   (sur `main` une fois la branche fusionnée).

Ne jamais committer de keystore (`*.jks`, `*.keystore`, `*.p12` sont ignorés) ni de mot de passe.
