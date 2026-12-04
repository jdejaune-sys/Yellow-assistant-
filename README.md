# Yellow Assistant

Assistant personnel Android en français (Android 9 ou ultérieur). L’accueil réunit les mails, l’agenda, la santé et le bilan MT5, relevés automatiquement. Quatre onglets : Accueil, Mails, Organiser, Activité.

## Installation

Télécharger depuis le téléphone le fichier `releases/Yellow-Assistant-v0.2.2.apk`, puis l’ouvrir. Android demande d’autoriser l’installation depuis le navigateur. Play Protect peut afficher « Appli inconnue » et proposer une analyse : choisir « Plus de détails » puis « Installer quand même ». La mise à jour depuis la v0.1.2 conserve les données.

L’application ne déclare volontairement aucune permission d’accès aux SMS, aux notifications des autres applications ou à l’accessibilité. Play Protect bloque l’installation hors Play Store des applications qui en déclarent, ce qui arrivait à la version 0.1.0.

## Comptes connectés

Le bouton 🔗 en haut de l’accueil ouvre « Comptes ». C’est là que se relient les sources relevées automatiquement : environ toutes les 30 minutes quand le réseau est disponible, et à chaque ouverture de l’application.

### Boîtes mail

Yellow lit les boîtes en IMAP sécurisé (port 993, certificat vérifié), en lecture seule : rien n’est supprimé, déplacé ni marqué comme lu. Les nouveaux mails des 3 derniers jours sont importés à la première relève, puis seulement les nouveaux. Les mails importants (factures, devis, rendez-vous, mails marqués importants par Gmail) sont mis en avant, les lettres et promotions regroupées à part. Les onglets Promotions et Réseaux sociaux de Gmail sont ignorés.

| Fournisseur | Mot de passe à saisir |
|---|---|
| Gmail | Un mot de passe d’application (validation en deux étapes requise) : [myaccount.google.com/apppasswords](https://myaccount.google.com/apppasswords) |
| Yahoo, iCloud | Un mot de passe d’application créé dans la sécurité du compte |
| Orange, Free, SFR, La Poste | Le mot de passe habituel de la messagerie (l’accès IMAP doit être autorisé dans l’espace client) |
| Autre | Serveur IMAP, adresse et mot de passe |
| Outlook, Hotmail | Connexion Microsoft (voir ci-dessous) |

Le mot de passe est vérifié auprès du serveur, puis chiffré avec Android Keystore. Il n’est jamais renvoyé à l’interface ni inclus dans les sauvegardes.

**Outlook / Hotmail** : Microsoft n’accepte plus les mots de passe en IMAP. Yellow utilise la connexion Microsoft officielle (OAuth 2, PKCE), ce qui demande une fois de déclarer l’application dans [Microsoft Entra](https://entra.microsoft.com) : Inscriptions d’applications → Nouvelle inscription, nom « Yellow », comptes « organisationnels et Microsoft personnels », URI de redirection « Client public/natif » `fr.jour.assistant://oauth`. Coller ensuite l’« ID d’application (client) » dans Yellow et se connecter. Plus simple si un compte Gmail est relié : transférer les mails Outlook vers Gmail (Outlook.com → Paramètres → Courrier → Transfert).

### MetaTrader 5

L’Expert Advisor `mt5/YellowBrief.mq5` envoie le bilan du compte (solde, équité, résultat du jour, latent, positions) toutes les 30 minutes et après chaque opération. Aucun identifiant MT5 n’est demandé et aucun ordre n’est passé.

1. Dans Yellow : Comptes → MetaTrader 5 → Relier MT5. Un code de jumelage s’affiche (bouton « Envoyer sur mon PC »).
2. Sur le PC ou le VPS : enregistrer `YellowBrief.mq5` dans MQL5/Experts et le compiler dans MetaEditor.
3. Dans MT5 : Outils → Options → Expert Advisors → « Autoriser WebRequest pour les URL listées », ajouter `https://ntfy.sh`.
4. Poser YellowBrief sur un seul graphique du compte et coller le code dans « CodeJumelage ».

Le bilan transite par le service public ntfy.sh, chiffré (AES-256-CTR) et signé (HMAC-SHA256) avec une clé dérivée du code. ntfy ne peut ni le lire ni le modifier, et un bilan rejoué est rejeté. « Nouveau code » rend l’ancien inutilisable.

### Samsung Health

Samsung Health partage ses données avec Health Connect (Android 14 ou ultérieur). Dans Samsung Health : ⋮ → Paramètres → Health Connect, autoriser l’écriture du sommeil, des pas, de la fréquence cardiaque et des exercices. Puis dans Yellow : Connecter Samsung Health.

Yellow lit en lecture seule le sommeil (durée, phases), les pas, la fréquence cardiaque au repos, les exercices, le poids et la SpO2. Il calcule deux scores sur 100 :

- **Sommeil** : durée (50 points, au maximum entre 7 h et 9 h), efficacité (20), sommeil profond (15) et paradoxal (15).
- **Forme** : sommeil (50 %), fréquence cardiaque au repos comparée à sa moyenne des deux dernières semaines (30 %), activité de la veille (20 %).

Ce sont les scores de Yellow, pas ceux de Samsung : Samsung ne partage pas ses scores de sommeil et d’énergie. Sous Android 13 ou plus ancien, ou sans Health Connect, les scores Samsung peuvent être saisis à la main.

## Utilisation

Le bouton de l’assistant prépare une tâche, un rappel, une note ou un achat, et présente sa proposition avant de l’appliquer. Le moteur local comprend les dates usuelles en français : « demain à 9 h 30 », « ce soir », « lundi prochain », « le 12 décembre », « dans deux heures », « à 7 heures du soir ». Il comprend aussi les répétitions : « tous les jours », « en semaine », « tous les lundis », « le 5 de chaque mois ». Le bouton Dicter lance la dictée vocale d’Android, sans que l’application ait accès au micro.

Pour les demandes longues ou les mails, l’assistant peut faire appel à une IA (Comptes → Assistant IA) :

- Claude (Anthropic) : coller une clé API créée sur console.anthropic.com (facturation à l’usage). La clé est chiffrée avec Android Keystore, n’est jamais renvoyée à la page et n’est pas sauvegardée. Le modèle par défaut est `claude-opus-5-5` ; `claude-haiku-5-5` est plus rapide et beaucoup moins cher.
- Un serveur Ollama personnel, avec son URL HTTPS complète et un modèle installé.

L’application demande confirmation avant chaque envoi et indique le serveur destinataire.

Un mail ouvert peut être classé dans les priorités (urgent, important), transformé en rappel ou soumis à une règle (toujours important, espace Pro ou Perso). Les messages d’autres applications s’importent toujours par partage Android ou par collage (Mails → Importer un texte).

Les tâches acceptent un rappel ponctuel ou répété (chaque jour, en semaine, chaque semaine, chaque mois). Terminer une tâche répétée programme l’occurrence suivante. Les rappels utilisent AlarmManager et peuvent être légèrement différés par Android.

Le briefing du matin envoie chaque jour à l’heure choisie une notification avec les rendez-vous, les rappels, les priorités, les nouveaux mails, le bilan MT5 et la santé.

Le widget « Yellow · Ajout rapide » (écran d’accueil) et l’appui long sur l’icône donnent accès à quatre actions : nouvelle tâche, dictée, courses et note rapide.

Les notes acceptent texte, cases, dessins, écriture manuscrite et images. Les documents importés sont copiés dans le stockage privé de l’application et ouverts avec un lecteur du téléphone. Le coffre utilise AES-GCM et une clé Android Keystore soumise à l’authentification de l’appareil. Il est lié au téléphone, sans mécanisme de récupération ni audit indépendant. Les statistiques d’utilisation nécessitent l’accès Android correspondant.

## Sauvegarde

Organiser → Sauvegarde exporte tâches, mails importés, notes, photos, listes et documents dans un fichier `.yab` chiffré par mot de passe (PBKDF2-SHA256 puis AES-256-GCM par blocs authentifiés). Le restaurer sur un autre téléphone ou après réinstallation remplace les données de l’application. Le coffre, les mots de passe des boîtes mail, le code de jumelage MT5 et la clé API ne sont pas inclus : il faut relier à nouveau les comptes. Sans sauvegarde, la désinstallation efface les données, car la sauvegarde automatique d’Android est désactivée.

## Construction

Le workflow GitHub Actions compile sous SDK 35 avec les Build Tools 35.0.0, sans Gradle ni dépendance. Il exécute d’abord les tests : `tests/dates.test.js` (dates en français), `BackupTest.java` (chiffrement des sauvegardes) et `ConnectTest.java` (décodage MIME, dialogue IMAP, chiffrement du relais MT5 identique à l’Expert Advisor, scores de santé). `tests/ui.test.js` teste l’interface dans Chromium avec Playwright, pont Android simulé.

La version est lue dans `AndroidManifest.xml`. Si `releases/Yellow-Assistant-v<version>.apk` n’existe pas encore, la compilation est publiée pour signature hors ligne sur une branche `compilation-<commit>`. Une fois la distribution signée ajoutée, le workflow vérifie sa signature et compare son contenu à une nouvelle compilation, puis un essai sur émulateur l’installe et ouvre l’accueil et une action rapide. Une signature de mise à jour nécessite la clé de distribution d’origine. Aucun secret de signature n’est conservé dans ce dépôt public.
