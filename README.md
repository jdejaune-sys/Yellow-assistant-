# Yellow Assistant

Assistant personnel Android en français (Android 9 ou ultérieur). Quatre vues regroupent le briefing du matin, les messages entrants, l’organisation et les statistiques d’utilisation.

## Installation

Télécharger depuis le téléphone le fichier `releases/Yellow-Assistant-v0.1.2.apk`, puis l’ouvrir. Android demande d’autoriser l’installation depuis le navigateur. Play Protect peut afficher « Appli inconnue » et proposer une analyse : choisir « Plus de détails » puis « Installer quand même ».

L’application ne déclare volontairement aucune permission d’accès aux SMS, aux notifications des autres applications ou à l’accessibilité. Play Protect bloque l’installation hors Play Store des applications qui en déclarent, ce qui arrivait à la version 0.1.0.

## Utilisation

Les extraits de mails et de messages s’importent par partage Android ou par collage dans Mails. Chaque extrait peut être classé Pro/Perso, urgent ou important.

Le bouton de l’assistant prépare une tâche, un rappel, une note ou un achat, et présente sa proposition avant de l’appliquer. Le moteur local comprend les dates usuelles en français : « demain à 9 h 30 », « ce soir », « lundi prochain », « le 12 décembre », « dans deux heures », « à 7 heures du soir ». Il comprend aussi les répétitions : « tous les jours », « en semaine », « tous les lundis », « le 5 de chaque mois ». Le bouton 🎤 lance la dictée vocale d’Android, sans que l’application ait accès au micro.

Pour les demandes longues ou les mails, l’assistant peut faire appel à une IA, au choix dans « Configurer mon IA » :

- Claude (Anthropic) : coller une clé API créée sur console.anthropic.com (facturation à l’usage). La clé est chiffrée avec Android Keystore, n’est jamais renvoyée à la page et n’est pas sauvegardée. Le modèle par défaut est `claude-opus-5-5` ; `claude-haiku-5-5` est plus rapide et beaucoup moins cher.
- Un serveur Ollama personnel, avec son URL HTTPS complète et un modèle installé.

L’application demande confirmation avant chaque envoi et indique le serveur destinataire.

Les tâches acceptent un rappel ponctuel ou répété (chaque jour, en semaine, chaque semaine, chaque mois). Terminer une tâche répétée programme l’occurrence suivante. Les rappels utilisent AlarmManager et peuvent être légèrement différés par Android.

Le briefing du matin, activé depuis l’accueil, envoie chaque jour à l’heure choisie une notification avec les rendez-vous du jour, les rappels, les priorités, le dernier bilan MT5 et les scores Samsung Health saisis.

Le widget « Yellow · Ajout rapide » (écran d’accueil) et l’appui long sur l’icône donnent accès à quatre actions : nouvelle tâche, dictée, courses et note rapide.

Le calendrier utilise les agendas du téléphone. Pour importer manuellement un bilan, copier le message YAB1 dans Mails → Importer du texte et choisir MT5, ou saisir les chiffres depuis l’accueil. Le message peut provenir du compagnon mt5/YellowBrief.mq5. Dans MetaEditor sur PC/VPS, compiler cet Expert Advisor puis le poser sur un seul graphique du compte à suivre. Configurer dans MT5 les notifications vers le MetaQuotes ID du téléphone et activer leur réception dans MT5 Android. Le bilan transite par les notifications MetaQuotes et peut être visible sur l’écran verrouillé selon ses réglages. Le résultat journalier cumule les profits, swaps, commissions et frais des deals achat/vente depuis minuit serveur. Une seule carte affiche le dernier bilan reçu. Aucun ordre de trading n’est émis.

Les scores Samsung Health peuvent être saisis sur l’accueil ou importés depuis un extrait choisi contenant un score explicite. Chaque carte indique sa source et sa date. Les statistiques d’utilisation nécessitent l’accès Android correspondant.

Les notes acceptent texte, cases, dessins, écriture manuscrite et images. Les documents importés sont copiés dans le stockage privé de l’application et ouverts avec un lecteur du téléphone. Le coffre utilise AES-GCM et une clé Android Keystore soumise à l’authentification de l’appareil. Il est lié au téléphone, sans mécanisme de récupération ni audit indépendant.

## Sauvegarde

Organiser → Sauvegarde exporte tâches, extraits, notes, photos, listes et documents dans un fichier `.yab` chiffré par mot de passe (PBKDF2-SHA256 puis AES-256-GCM par blocs authentifiés). Le restaurer sur un autre téléphone ou après réinstallation remplace les données de l’application. Le coffre et la clé API ne sont pas inclus. Sans sauvegarde, la désinstallation efface les données, car la sauvegarde automatique d’Android est désactivée.

## Construction

Le workflow GitHub Actions compile sous SDK 35 avec les Build Tools 35.0.0, sans Gradle ni dépendance. Il exécute d’abord les tests (`tests/dates.test.js` pour la compréhension des dates, `tests/java/…/BackupTest.java` pour le chiffrement des sauvegardes). `tests/ui.test.js` teste l’interface dans Chromium avec Playwright.

La version est lue dans `AndroidManifest.xml`. Si `releases/Yellow-Assistant-v<version>.apk` n’existe pas encore, la compilation est publiée pour signature hors ligne sur une branche `compilation-<commit>`. Une fois la distribution signée ajoutée, le workflow vérifie sa signature et compare son contenu à une nouvelle compilation, puis un essai sur émulateur l’installe et ouvre l’accueil et une action rapide. Une signature de mise à jour nécessite la clé de distribution d’origine. Aucun secret de signature n’est conservé dans ce dépôt public.
