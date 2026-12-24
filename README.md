# Yellow Assistant

Assistant personnel Android en français (Android 9 ou ultérieur). L’accueil réunit les mails, l’agenda, la santé et le bilan MT5, relevés automatiquement, et le briefing du matin arrive au réveil. Cinq onglets :

- **Accueil** : la journée (agenda 24 h, mails, santé, MT5, météo, routine du matin).
- **Agenda** : mes tâches (urgentes et importantes en tête), puis le calendrier du mois.
- **Mails** : les boîtes reliées et les mails importés.
- **Réveil** : réveils Yellow, actualités, météo, routine et briefing ; « Chrono et minuteur » en haut.
- **Outils** : courses, notes, documents, coffre, chrono, temps d’écran, sauvegarde, comptes.

Deux espaces, Pro et Perso (filtre Tout / Pro / Perso sur Accueil, Agenda, Mails, Courses, Notes et Documents). Les anciens espaces Trading et Immobilier sont passés dans Perso.

Les articles des courses et de l’historique disposent d’une corbeille. Depuis une autre application, « Partager → Yellow Assistant » permet de ranger un ou plusieurs documents dans Pro ou Perso. Une sauvegarde .yab partagée seule ouvre la restauration par mot de passe.

Les notes regroupent les notes de texte, les listes à cocher et les post-it. Un appui long sur leur carte ou la corbeille en haut de la note permet de les supprimer après confirmation. Les listes et post-it existants sont repris à la mise à jour.

## Installation

Télécharger depuis le téléphone le fichier `releases/Yellow-Assistant-v0.3.37.apk`, puis l’ouvrir. Android demande d’autoriser l’installation depuis le navigateur. Play Protect peut afficher « Appli inconnue » et proposer une analyse : choisir « Plus de détails » puis « Installer quand même ». La mise à jour depuis une version précédente conserve les données.

L’application ne déclare volontairement aucune permission d’accès aux SMS, aux notifications des autres applications ou à l’accessibilité. Play Protect bloque l’installation hors Play Store des applications qui en déclarent, ce qui arrivait à la version 0.1.0.

Le HTTP non chiffré n’est autorisé que pour lire le tableau ClaudeV10 sur le réseau privé Tailscale : Yellow le refuse vers toute adresse publique. La position approximative sert uniquement à la météo : elle n’est lue que lorsque Yellow est ouvert ou que l’écran du réveil Yellow est affiché, et arrondie à environ 1 km avant d’être envoyée à Open-Meteo.

## Comptes connectés

Le bouton 🔗 en haut de l’accueil ouvre « Comptes ». C’est là que se relient les sources relevées automatiquement : environ toutes les 30 minutes quand le réseau est disponible, et à chaque ouverture de l’application. Le bilan MT5 est relevé à part, sans attendre les mails : toutes les 15 minutes en arrière-plan (le plus court permis par Android), à l’ouverture puis chaque minute tant que Yellow est à l’écran.

Pour économiser la batterie, une seule relève de fond passe toutes les 15 minutes : le bilan MT5 à chaque fois (sauf s’il a été relevé depuis moins de 10 minutes, par la page ou le widget), les mails, la météo et les envois en attente une fois sur deux. Le week-end, pendant la fermeture du marché (du vendredi 23 h 30 au dimanche 23 h, heure de Paris, soit du samedi 00:30 au lundi 00:00 heure serveur MT5), le bilan MT5 n’est plus relevé en arrière-plan ni chaque minute : il l’est encore à l’ouverture de Yellow et avec « Relever ». En mode économie d’énergie ou sous 15 % de batterie (hors charge), la relève de fond s’arrête ; elle reprend à la recharge, et l’ouverture de Yellow relève tout comme d’habitude. Réveils, rappels, briefing et lecture santé du matin ne changent pas. Les données de santé sont lues une fois le matin, à l’heure du réveil du téléphone (alarme de l’Horloge ou réveil Yellow entre 3 h et 9 h), sinon à 9 h ; si la nuit n’est pas encore arrivée dans Health Connect, Yellow relit 15, 30 puis 60 minutes plus tard. En arrière-plan, il faut Android 15 ou plus et l’autorisation « lecture en arrière-plan » de Health Connect (demandée avec les autres). Elles sont aussi relues à l’ouverture de Yellow (si la dernière lecture a plus de 20 minutes) et avant le briefing.

### Boîtes mail

« Ajouter une boîte mail » ouvre un assistant pas à pas : l’adresse d’abord, d’où Yellow déduit le fournisseur, puis une étape par écran avec les liens vers les bonnes pages (validation en deux étapes et mot de passe d’application pour Gmail), un bouton « Coller » et, en cas de refus, l’explication et l’étape à reprendre.

Yellow lit les boîtes en IMAP sécurisé (port 993, certificat vérifié). La relève ne modifie rien : aucun mail n’est marqué comme lu. Le bouton « Supprimer » d’un mail, ou « Tout mettre à la corbeille » sur les promotions, déplace les mails dans la corbeille de leur boîte (Gmail, Outlook, Orange…), d’où ils restent récupérables. Pour en supprimer plusieurs : « Sélectionner » (ou appui long sur un mail), toucher les mails voulus (« Tout » / « Aucun »), puis la corbeille ; les messages partagés sans boîte sont simplement retirés de Yellow. Les nouveaux mails des 3 derniers jours sont importés à la première relève, puis seulement les nouveaux. Les mails importants (factures, devis, rendez-vous, mails marqués importants par Gmail) sont mis en avant, les lettres et promotions regroupées à part. Les onglets Promotions et Réseaux sociaux de Gmail sont ignorés.

| Fournisseur | Mot de passe à saisir |
|---|---|
| Gmail | Un mot de passe d’application (validation en deux étapes requise) : [myaccount.google.com/apppasswords](https://myaccount.google.com/apppasswords) |
| Yahoo, iCloud | Un mot de passe d’application créé dans la sécurité du compte |
| Orange, Free, SFR, La Poste | Le mot de passe habituel de la messagerie (l’accès IMAP doit être autorisé dans l’espace client) |
| Autre | Serveur IMAP, adresse et mot de passe |
| Outlook, Hotmail | Connexion Microsoft (voir ci-dessous) |

Le mot de passe est vérifié auprès du serveur, puis chiffré avec Android Keystore. Il n’est jamais renvoyé à l’interface ni inclus dans les sauvegardes.

**Outlook / Hotmail** : Microsoft n’accepte plus les mots de passe en IMAP. Le plus simple est de transférer les mails Outlook vers une boîte Gmail reliée à Yellow (l’assistant ouvre la page de transfert d’Outlook.com). Sinon, Yellow utilise la connexion Microsoft officielle (OAuth 2, PKCE), ce qui demande une fois de déclarer l’application dans [Microsoft Entra](https://entra.microsoft.com) : Inscriptions d’applications → Nouvelle inscription, nom « Yellow », comptes « organisationnels et Microsoft personnels », URI de redirection « Client public/natif » `fr.jour.assistant://oauth`. Coller ensuite l’« ID d’application (client) » dans Yellow et se connecter.

### MetaTrader 5

**Avec le tableau ClaudeV10 (recommandé)** : Comptes → MetaTrader 5 → Tableau ClaudeV10. Saisir la même adresse et le même mot de passe que dans l’application Tableau V10 (adresse Tailscale du VPS, par exemple `http://100.101.102.103:8765`), Tailscale activé sur le téléphone. Yellow se connecte comme l’application, lit la page « Trades » (chaque minute Yellow ouvert, toutes les 15 minutes sinon) et affiche le résultat net du jour, la semaine, les positions en cours et leur latent, l’équité, le solde, le gain et le creux du jour, l’âge du heartbeat de l’EA et une éventuelle pause. Le mot de passe et le cookie de session sont chiffrés avec Android Keystore. Le bouton « Tailscale » du titre de la carte MetaTrader 5 relance la connexion Tailscale (déconnexion puis reconnexion, par les commandes d’automatisation de l’appli Tailscale), puis relève de nouveau le tableau.

**Compte réel** : à chaque relève, Yellow lit aussi `/reel.json` sur le tableau (même adresse, même session). S’il y trouve un bloc `compte` (à défaut, le solde de fin des trades clos de `depuis_debut`, avec le net de la semaine et du jour de `semaines` : positions en cours inconnues), le compte réel passe en premier : widget (« Réel 10 234 $ », positions en cours dessous, ⚠ rouge si une alerte d’arrêt est levée), tuile et carte MT5 de l’accueil (le tableau Claude V10 dessous), et briefing. Si `/reel.json` est introuvable ou illisible, la carte MT5 le dit, et le widget montre le solde du tableau, marqué « Démo » si son serveur est une démo. Format attendu (valeur inconnue : `null`) :

```json
"compte": {
  "t": 1797170700, "devise": "USD", "serveur": "Courtier-Live",
  "solde": 10234.56, "equite": 10290.10, "positions": 2, "latent": -55.50,
  "jour": 120.00, "semaine": 340.00, "alerte": ""
}
```

`t` : heure du relevé (secondes Unix, UTC) ; `latent` : résultat des positions ouvertes ; `jour` et `semaine` : net des trades clos du jour et de la semaine de bourse en cours ; `alerte` : texte de l’alerte d’arrêt (`alerte_arret`), vide s’il n’y en a pas.

**PNL total et panier** : le tableau ClaudeV10 suit lui-même le solde du compte, lu dans le heartbeat de Claude V10 (aucun EA de plus). Il affiche dans la carte Compte « Compte du jour » (solde − solde à minuit, heure serveur ; semaine depuis le lundi 0 h) et « Hors V10 du jour » (compte − Claude V10), et Yellow les reprend par Tailscale : PNL total = compte entier, panier = compte − Claude V10. Le tableau se met à jour par `git pull` (Comptes → MetaTrader 5 → « Mettre à jour le tableau » donne la commande) ; les chiffres du jour arrivent après le premier minuit serveur suivi, ceux de la semaine après le premier lundi. La saisie manuelle du PNL du panier n’existe plus.

Sur l’accueil, la tuile « MT5 · solde » affiche le solde du compte et, en dessous, les positions en cours (résultat latent en vert ou en rouge, nombre de positions). La carte MetaTrader 5 affiche le solde total puis un tableau des gains et pertes clôturés du jour et de la semaine : PNL total, PNL panier et PNL Claude V10. Le PNL total est celui du compte entier et le panier en est la différence avec Claude V10 : lus sur le tableau ClaudeV10 (solde du compte suivi par le tableau), sinon, sans tableau, reçus de YellowBrief par ntfy.sh (bilans du même jour de bourse, heure serveur UTC+2 l’hiver et UTC+3 l’été, comme le tableau). Viennent ensuite les positions en cours et l’équité ; « Voir le détail » affiche gains, creux et soldes de chaque source. Si le dernier relevé du tableau a plus de 20 minutes (Tailscale coupé, relève bloquée), la carte le signale avec un bouton « Relever ».

Le widget affiche « PNL 14:05 » au lieu de « PNL total » quand le bilan a plus de 20 minutes. Il se relève 15 minutes après la dernière relève MT5 (page, widget ou relève de fond, jamais en double) dès que le téléphone est allumé, sauf le week-end marché fermé, en plus de la relève de fond d’Android (pour qu’elle ne soit pas retardée : réglages de Yellow, Batterie → Non restreinte).

**Sans tableau ClaudeV10** : l’Expert Advisor `mt5/YellowBrief.mq5` (version 2.20, avec un code de jumelage) envoie le bilan du compte (solde, équité, résultat clôturé du jour et de la semaine, latent, positions) toutes les 10 minutes (paramètre « Fréquence d’envoi ») et dans la minute qui suit chaque opération, en restant sous la limite de 250 messages par jour de ntfy.sh. Aucun identifiant MT5 n’est demandé et aucun ordre n’est passé.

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

Ce sont les scores de Yellow, pas ceux de Samsung : Samsung ne partage pas ses scores de sommeil et d’énergie. Les vrais scores Samsung se recopient chaque matin dans la routine du matin (accueil le matin, ou Réveil) : ils passent avant les scores calculés dans le widget et le briefing du jour.

### Sheet TurboTracker

Les scores Samsung saisis dans la routine du matin peuvent aller dans le Google Sheet de TurboTracker : onglet « Samsung Health AAAA-MM » du mois, colonnes `score_sommeil_samsung` et `score_sante_samsung`, sur la ligne du jour (créée si elle manque). TurboTracker garde ces deux colonnes quand il synchronise.

Mise en place, une fois, dans Comptes → Sheet TurboTracker :

1. Copier le lien du Sheet (Google Sheets : ⋮ → Partager et exporter → Copier le lien) et le coller.
2. Ouvrir script.new, coller le script copié par Yellow (`assets/turbo-scores.gs`, complété avec l’identifiant du Sheet et un jeton propre au téléphone), enregistrer.
3. Déployer → Nouveau déploiement → Application Web : exécuter en tant que « Moi », accès « Tout le monde ». Autoriser l’accès (c’est son propre script).
4. Coller l’URL de l’application Web (…/exec) dans Yellow, puis Relier.

Le script est séparé de celui de TurboTracker, qui ne change pas. Il n’écrit que ces deux cellules et refuse toute requête sans le jeton du téléphone. Sans réseau, l’envoi attend (14 jours au plus) et repart à la synchronisation suivante.

## Utilisation

Le bouton de l’assistant prépare une tâche, un rappel, une note ou un achat, et présente sa proposition avant de l’appliquer. Le moteur local comprend les dates usuelles en français : « demain à 9 h 30 », « ce soir », « lundi prochain », « le 12 décembre », « dans deux heures », « à 7 heures du soir ». Il comprend aussi les répétitions : « tous les jours », « en semaine », « tous les lundis », « le 5 de chaque mois ». Le bouton Dicter lance la dictée vocale d’Android, sans que l’application ait accès au micro.

Pour les demandes longues ou les mails, l’assistant peut faire appel à une IA (Comptes → Assistant IA) :

- Claude (Anthropic) : coller une clé API créée sur console.anthropic.com (facturation à l’usage). La clé est chiffrée avec Android Keystore, n’est jamais renvoyée à la page et n’est pas sauvegardée. Le modèle par défaut est `claude-opus-5-5` ; `claude-haiku-5-5` est plus rapide et beaucoup moins cher.
- Muse (Meta) : coller une clé API de la Meta Model API, créée sur dev.meta.ai (facturation et pays couverts selon Meta). La clé est chiffrée avec Android Keystore et n’est pas sauvegardée. Le modèle par défaut est `muse-spark-1.3` ; Yellow appelle `https://api.meta.ai/v1/chat/completions` et ne garde que l’objet JSON de la réponse. Si Meta refuse l’accès (clé, pays, facturation ou modèle), le message de Meta s’affiche.
- Un serveur Ollama personnel, avec son URL HTTPS complète et un modèle installé.

L’application demande confirmation avant chaque envoi et indique le serveur destinataire.

Un mail ouvert peut être classé dans les priorités (urgent, important), transformé en rappel ou soumis à une règle (toujours important, espace Pro ou Perso). Les messages d’autres applications s’importent toujours par partage Android ou par collage (Mails → Importer un texte).

Les tâches acceptent un rappel ponctuel ou répété (chaque jour, en semaine, chaque semaine, chaque mois). Terminer une tâche répétée programme l’occurrence suivante. Les rappels sonnent à l’heure exacte (AlarmManager), avec le son de notification du téléphone : ils suivent le mode sonnerie, vibreur ou silencieux.

Tâches dans Google Agenda (Agenda → « Mettre mes tâches datées dans Google Agenda », ou Comptes → Agenda du téléphone) : Yellow demande l’accès en écriture à l’agenda, puis le choix de l’agenda (les agendas Google d’abord). Chaque tâche avec une date y devient un rendez-vous de 30 minutes à l’heure du rappel, synchronisé par le compte Google du téléphone (visible aussi sur l’ordinateur) et affiché dans le calendrier de Yellow. Changer le titre ou la date déplace le rendez-vous ; une tâche répétée passe à l’occurrence suivante ; une tâche terminée, supprimée ou sans date le retire. Les rendez-vous n’ont pas d’alarme (Yellow garde ses rappels), et Yellow ne modifie ni ne supprime que ceux qu’il a créés (description « Tâche Yellow n° … »). « Arrêter » retire ces rendez-vous. Les tâches sans date restent dans Yellow.

Le briefing du matin envoie une notification avec la météo, les rendez-vous, les rappels, les priorités, les nouveaux mails, le bilan MT5 et la santé. Il part au réveil Yellow : quand le réveil du matin (entre 3 h et midi) sonne, une fois par jour ; l’heure choisie sert de secours les jours sans réveil Yellow. Yellow relève mails, MT5 et santé 20 minutes avant le réveil, puis encore au moment de l’envoi. L’onglet Réveil, sur fond jaune léger, affiche le prochain réveil Yellow en tête.

Couleurs par thème : tout ce qui touche au réveil est sur fond jaune léger (onglet Réveil, briefing et routine du matin, outil Réveil), MetaTrader 5 sur fond bleu léger, la santé sur fond vert léger et les mails sur fond orange léger (page Mails, tuile, boîtes mail dans Comptes). Sur l’accueil, ce sont les tuiles et les cartes qui prennent la couleur de leur thème.

Actualités à l’arrêt du réveil (Réveil) : par défaut le journal d’Europe 1, ou une autre émission trouvée par son nom dans l’annuaire Apple Podcasts, un lien de flux RSS / Apple Podcasts, ou une radio en direct (lien du flux audio). Yellow lit le dernier épisode, avec pause et arrêt dans la notification et sur l’écran verrouillé. Restées en pause plus de 15 minutes (mises en pause à la main, ou par un appel ou une autre appli qui prend le son), elles s’arrêtent d’elles-mêmes, pour ne pas garder le téléphone éveillé.

Réveils Yellow : Yellow sonne lui-même (sonnerie d’alarme du téléphone, vibration, écran du réveil par-dessus l’écran verrouillé) à l’heure et aux jours choisis, même application fermée ou téléphone en veille. On peut en créer plusieurs (jusqu’à 12), par exemple « Semaine » à 6 h 30 du lundi au vendredi et « Week-end » à 9 h, chacun avec son nom, ses jours, ses actualités et sa durée de répétition (5 à 30 minutes, 9 par défaut). « Arrêter » lance alors les actualités si la case est cochée. « Répéter » relance le réveil après sa durée de répétition ; un réveil non arrêté se tait au bout de 10 minutes. « Essayer » fait sonner tout de suite le prochain réveil. La prochaine sonnerie Yellow est aussi celle du widget et de la lecture santé du matin. Téléphone verrouillé ou écran éteint, l’écran du réveil (Arrêter, Répéter dans N min) occupe tout l’écran ; téléphone en main, Android le remplace par un bandeau avec les mêmes boutons, sauf dans Yellow où l’écran du réveil s’ouvre. 30 minutes avant chaque sonnerie, une notification silencieuse propose « Ignorer » (un réveil répété sonnera la fois suivante, un réveil unique se désactive) ou « Ignorer et écouter » (les actualités tout de suite) ; une sonnerie ignorée se rétablit dans Réveil.

Pour plus de sûreté, régler la batterie de Yellow sur « Non restreinte ».

Chrono (Réveil → Chrono et minuteur, ou Outils → Chrono) : un chronomètre avec les tours et les splits (temps du tour, écart avec le tour précédent, split = temps cumulé ; meilleur tour en vert, plus lent en rouge ; « Copier les temps »), qui continue de tourner Yellow fermé, et un minuteur (durées toutes prêtes de 1 minute à 1 heure, ou heures, minutes et secondes au choix, avec un nom facultatif). Le minuteur sonne même Yellow fermé, avec la sonnerie d’alarme et l’écran par-dessus l’écran verrouillé ; pendant le décompte, une notification affiche le temps restant avec Pause, Reprendre et Annuler. Il ne compte pas comme prochain réveil du téléphone (briefing, lecture santé du matin et widget n’en tiennent pas compte).

Météo (en bas de l’accueil, et sur Réveil) : par défaut, la météo de la position actuelle (autorisation de position approximative demandée une fois) ; « Changer de lieu » permet de choisir une ville (nom ou code postal) à la place. La position est relue quand l’écran du réveil Yellow s’affiche, puis à l’ouverture de Yellow si elle a plus de 3 heures ; jamais en arrière-plan, pour la batterie. La carte affiche le temps actuel, la journée (minimum et maximum, pluie, soleil, vent), les 24 prochaines heures et les prévisions sur une ou deux semaines. Les prévisions viennent d’Open-Meteo (gratuit, sans compte) : seules les coordonnées du lieu, arrondies à 0,01° (environ 1 km), sont envoyées. Elles sont relevées au plus une fois par heure en arrière-plan et avant le briefing.

Routine du matin (Réveil, ou « Podcasts » sur la carte du briefing) : ajoute tes podcasts avec leur lien (dans Spotify, Deezer, Radio France, YouTube… : Partager → Copier le lien, puis « Coller » ; ou partager l’émission directement vers Yellow) et les jours d’écoute. Les trois premiers du jour ont un bouton « Écouter » dans la notification du briefing, et la carte « Routine du matin » apparaît sur l’accueil de 4 h à midi. Chaque lien (https uniquement) s’ouvre dans l’application correspondante.

La liste de courses est rangée par rayon. Yellow devine le rayon d’un nouvel article et retient celui choisi. Les rayons se créent, se renomment, se réordonnent (ordre du magasin) et se suppriment dans l’application (bouton Rayons). Le bouton Lidl Plus ouvre l’application Lidl Plus (catalogues, coupons), ou sa page du Play Store si elle n’est pas installée.

Les volets (feuilles qui montent du bas de l’écran) se ferment en les glissant vers le bas depuis leur haut, en plus du bouton Fermer et du retour Android.

Le widget « Yellow · Heure, MT5 et ajout rapide » (écran d’accueil, 4 × 2 cases, fond transparent) affiche l’heure (à la taille que permet le widget), la date, la prochaine alarme du téléphone (Horloge ou réveil Yellow), la météo du jour sur une ligne (« 🌦️ 4° · 2°/9° · 💧70 % · Lyon » : temps du jour, température actuelle si la relève a moins de 2 heures, minimum et maximum, risque de pluie à partir de 20 %, ville ; mêmes prévisions que la carte Météo, sans relève de plus ; cachée sans prévision du jour ou si le widget est trop bas), puis, centrés en hauteur sur l’heure et la date, le solde MT5, le résultat en dollars des positions en cours (« En cours +247,00 $ », en vert ou en rouge ; « aucune » sans position ; daté s'il a plus de 20 minutes) et les scores de sommeil et d’énergie (Health Connect, sinon la saisie manuelle de moins de 36 h), mis à jour par la relève MT5 (toutes les 15 minutes environ, chaque minute Yellow ouvert) et à chaque changement d’alarme. Un widget déjà posé sur une seule ligne s’agrandit par appui long → Redimensionner. Le widget et l’appui long sur l’icône donnent aussi accès à quatre actions : nouvelle tâche, dictée, courses et note rapide. Le bouton ⟳ du widget (affiché quand un compte MT5 est relié) fait comme le raccourci « Tailscale » de la carte MT5 : il relance Tailscale (déconnexion puis reconnexion, environ 2,5 s sans rien d’affiché), attend que la connexion revienne, puis relève MT5 tout de suite, même le week-end ou batterie faible. Le widget affiche « Tailscale… » puis « Relève… », et un message donne le résultat (« MT5 à jour », ou l’erreur : tableau injoignable, /reel.json introuvable…). Sans tableau ClaudeV10 ou sans l’appli Tailscale, il relève seulement.

Les notes acceptent texte, cases, dessins, écriture manuscrite et images. Les post-it s’affichent en entier dans Notes, cases cochables sans les ouvrir. Les documents importés sont copiés dans le stockage privé de l’application et ouverts avec un lecteur du téléphone. Le coffre utilise AES-GCM et une clé Android Keystore soumise à l’authentification de l’appareil. Il est lié au téléphone, sans mécanisme de récupération ni audit indépendant. Les statistiques d’utilisation nécessitent l’accès Android correspondant.

## Sauvegarde

Outils → Sauvegarde exporte tâches, mails importés, notes, photos, listes et documents dans un fichier `.yab` chiffré par mot de passe (PBKDF2-SHA256 puis AES-256-GCM par blocs authentifiés). Le restaurer sur un autre téléphone ou après réinstallation remplace les données de l’application. Le coffre, les mots de passe des boîtes mail et du tableau ClaudeV10, le code de jumelage MT5 et la clé API ne sont pas inclus : il faut relier à nouveau les comptes. Sans sauvegarde, la désinstallation efface les données, car la sauvegarde automatique d’Android est désactivée.

## Construction

Le workflow GitHub Actions compile sous SDK 35 avec les Build Tools 35.0.0, sans Gradle ni dépendance. Il exécute d’abord les tests : `tests/dates.test.js` (dates en français), `BackupTest.java` (chiffrement des sauvegardes) et `ConnectTest.java` (décodage MIME, dialogue IMAP, chiffrement du relais MT5 identique à l’Expert Advisor, lecture du tableau ClaudeV10, scores de santé). `tests/ui.test.js` teste l’interface dans Chromium avec Playwright, pont Android simulé.

La version est lue dans `AndroidManifest.xml`. Si `releases/Yellow-Assistant-v<version>.apk` n’existe pas encore, la compilation est publiée pour signature hors ligne sur une branche `compilation-<commit>`. Une fois la distribution signée ajoutée, le workflow vérifie sa signature et compare son contenu à une nouvelle compilation, puis un essai sur émulateur l’installe et ouvre l’accueil et une action rapide. Une signature de mise à jour nécessite la clé de distribution d’origine. Aucun secret de signature n’est conservé dans ce dépôt public.
