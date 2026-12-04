# Yellow Assistant

Assistant personnel Android en français (Android 9 ou ultérieur). Quatre vues regroupent le briefing du matin, les messages entrants, l’organisation et les statistiques d’utilisation.

## Utilisation

La version 0.1.1 importe uniquement les extraits choisis par partage Android ou collage dans Mails. Les rappels programmés par l’utilisateur utilisent les notifications propres à Yellow Assistant. Chaque extrait peut être classé Pro/Perso, urgent ou important.

Le bouton de l’assistant prépare une tâche, un rappel, une note ou un achat. Le moteur local couvre des formulations simples. Un serveur Ollama personnel peut être configuré avec son URL HTTPS complète et un modèle installé. L’app demande confirmation avant chaque envoi puis présente la proposition avant application.

Le calendrier utilise les agendas du téléphone. Pour importer manuellement un bilan, copier le message YAB1 dans Mails → Importer du texte et choisir MT5, ou saisir les chiffres depuis l’accueil. Le message peut provenir du compagnon mt5/YellowBrief.mq5. Dans MetaEditor sur PC/VPS, compiler cet Expert Advisor puis le poser sur un seul graphique du compte à suivre. Configurer dans MT5 les notifications vers le MetaQuotes ID du téléphone et activer leur réception dans MT5 Android. Le bilan transite par les notifications MetaQuotes et peut être visible sur l’écran verrouillé selon ses réglages. Le résultat journalier cumule les profits, swaps, commissions et frais des deals achat/vente depuis minuit serveur. Une seule carte affiche le dernier bilan reçu. Aucun ordre de trading n’est émis.
 
Les scores Samsung Health peuvent être saisis sur l’accueil ou importés depuis un extrait choisi contenant un score explicite. La disponibilité dépend du téléphone et de la configuration de Samsung Health. Chaque carte indique sa source et sa date. Les statistiques d’utilisation nécessitent l’accès Android correspondant. Les rappels sont programmés avec AlarmManager et peuvent être différés par Android.

Les notes acceptent texte, cases, dessins, écriture manuscrite et images. Les documents importés sont copiés dans le stockage privé de l’application et ouverts avec un lecteur du téléphone. Le coffre utilise AES-GCM et une clé Android Keystore soumise à l’authentification de l’appareil. Il est lié au téléphone, sans mécanisme de récupération ni audit indépendant. La désinstallation efface les données.

## Construction

Le workflow GitHub Actions compile sous SDK 35 avec les Build Tools 35.0.0. La compilation initiale est disponible pour signature hors ligne sur une branche dédiée. Si une distribution signée est présente dans releases, le workflow vérifie sa signature et compare son contenu à une nouvelle compilation. Une signature de mise à jour nécessite la clé de distribution d’origine. Aucun secret de signature n’est conservé dans ce dépôt public.
