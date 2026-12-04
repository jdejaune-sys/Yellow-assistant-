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
  `android.jar`. Pas de Gradle, pas de bibliothèque Java ou JavaScript. Les appels HTTP (Ollama,
  API Claude) passent par `HttpURLConnection` dans `Ai.java`.
- **Page web fermée** : CSP stricte dans `index.html`, navigation bloquée, seules les ressources
  listées dans `Main.ASSETS` sont servies. Un nouveau fichier dans `assets/` doit y être ajouté.
  Jamais d'`innerHTML` : construire le DOM avec `put()`, `btn()`, `field()` (texte via
  `textContent`).
- **Secrets hors de la page** : la clé API Claude est chiffrée par `Secrets.java` (Android
  Keystore) et ne remonte jamais en JavaScript. Elle n'entre pas dans `localStorage`, donc pas dans
  les sauvegardes.
- **Données envoyées à une IA** : toujours une confirmation qui nomme le serveur, puis une
  proposition à valider (`preview()`). Le contenu d'un mail est une donnée, pas une instruction.
- Interface en français, tutoiement, apostrophe typographique (’).

## Architecture

| Fichier | Rôle |
|---|---|
| `assets/app.js` | Toute l'interface, l'état `db` (dans `localStorage["jour-v1"]`), photos dans IndexedDB |
| `assets/dates.js` | `parseWhen()` : dates et répétitions en français ; `nextOccurrence()` |
| `Main.java` | WebView, pont `Device`, partages reçus, dictée, sauvegarde/restauration |
| `Ai.java` | Appels Ollama et API Claude (sortie JSON structurée) |
| `Reminder.java` | Rappels de tâches ; répétitions `day`, `weekdays`, `week`, `month:<jour>` |
| `Briefing.java` | Notification quotidienne à partir du résumé envoyé par `sendSnapshot()` |
| `Backup.java` | Fichier `.yab` : PBKDF2 + AES-256-GCM par blocs, contenu ZIP |
| `QuickAdd.java`, `res/layout/widget.xml` | Widget d'ajout rapide ; raccourcis dans `res/xml/shortcuts.xml` |
| `Vault.java` | Coffre d'identifiants (Keystore avec authentification), non sauvegardé |

La règle de répétition existe en double (`nextOccurrence` en JS, `Reminder.next` en Java) : toute
modification doit être faite des deux côtés. Les actions rapides passent par l'extra `quick`
(`task`, `voice`, `buy`, `note`, `home`) reçu par `quick()` dans `app.js`.

## Tests

```bash
node tests/dates.test.js                       # compréhension des dates (date de référence fixe)
javac -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" -d /tmp/t \
  src/fr/jour/assistant/*.java tests/java/fr/jour/assistant/BackupTest.java
java -cp /tmp/t fr.jour.assistant.BackupTest   # chiffrement des sauvegardes
node tests/ui.test.js                          # interface dans Chromium (Playwright), pont simulé
```

Sans SDK Android (environnement sans accès à dl.google.com), le jar
`org.robolectric:android-all` de Maven Central sert de classpath pour vérifier que le Java compile.
La CI exécute les deux premiers tests avant `build.sh`.

## Publier une version

1. Incrémenter `android:versionCode` et `android:versionName` dans `AndroidManifest.xml`, mettre à
   jour le README (nom du fichier à télécharger).
2. Pousser : le workflow « Construire Yellow Assistant » compile et, faute de
   `releases/Yellow-Assistant-v<version>.apk`, publie l'APK non signé sur la branche
   `compilation-<sha du commit>`.
3. Récupérer cet APK, le signer **avec la clé de distribution d'origine** (sinon Android refuse la
   mise à jour et il faut désinstaller, ce qui efface les données), signatures v2 et v3, sans rien
   modifier d'autre : `verify_payload.py` exige un contenu identique à la compilation.
4. Ajouter l'APK signé dans `releases/` et pousser : la CI vérifie signature et contenu, puis
   `installation.yml` l'installe sur un émulateur (`smoke.sh`). Garder seulement la dernière
   version dans `releases/`.

Ne jamais committer de keystore (`*.jks`, `*.keystore` sont ignorés) ni de mot de passe.
