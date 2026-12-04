# Yellow Assistant

Assistant personnel Android en français (Android 9 ou ultérieur). Quatre vues regroupent le briefing du matin, les messages entrants, l’organisation et les statistiques d’utilisation.

## Utilisation

Le téléphone conserve les données localement. Les notifications Gmail, Outlook, Yahoo, WhatsApp et Messages alimentent le briefing après activation volontaire dans Mails. Android fournit un extrait des nouvelles notifications. On peut aussi partager du texte depuis une autre application. Retirer un extrait agit sur la copie locale. Ouvrir le mail et le mettre à la corbeille utilisent l’action proposée par sa notification lorsqu’elle est encore disponible. La mise à la corbeille demande confirmation. Le classement du compte Pro/Perso et les règles de priorité sont modifiables.

Le bouton de l’assistant prépare une tâche, un rappel, une note ou un achat. Le moteur local couvre des formulations simples. Un serveur Ollama personnel peut être configuré avec son URL HTTPS complète et un modèle installé. L’app demande confirmation avant chaque envoi puis présente la proposition avant application.

Le calendrier utilise les agendas du téléphone. Le bilan MT5 peut provenir du compagnon mt5/YellowBrief.mq5. Dans MetaEditor sur PC/VPS, compiler cet Expert Advisor puis le poser sur un seul graphique du compte à suivre. Configurer dans MT5 les notifications vers le MetaQuotes ID du téléphone et activer leur réception dans MT5 Android. Le bilan transite par les notifications MetaQuotes et peut être visible sur l’écran verrouillé selon ses réglages. Le résultat journalier cumule les profits, swaps, commissions et frais des deals achat/vente depuis minuit serveur. Une seule carte affiche le dernier bilan reçu. Aucun ordre de trading n’est émis.
 
Les scores Samsung Health proviennent uniquement des notifications qui contiennent explicitement un score sommeil ou énergie pris en charge, ou d’une saisie manuelle. La disponibilité dépend du téléphone et de la configuration de Samsung Health. Chaque carte indique sa source et sa date. Les statistiques d’utilisation nécessitent l’accès Android correspondant. Les rappels sont programmés avec AlarmManager et peuvent être différés par Android.

Les notes acceptent texte, cases, dessins, écriture manuscrite et images. Les documents importés sont copiés dans le stockage privé de l’application et ouverts avec un lecteur du téléphone. Le coffre utilise AES-GCM et une clé Android Keystore soumise à l’authentification de l’appareil. Il est lié au téléphone, sans mécanisme de récupération ni audit indépendant. La désinstallation efface les données.

## Construction

Le workflow GitHub Actions compile sous SDK 35 avec les Build Tools 35.0.0. La compilation initiale est disponible pour signature hors ligne sur une branche dédiée. Si une distribution signée est présente dans releases, le workflow vérifie sa signature et compare son contenu à une nouvelle compilation. Une signature de mise à jour nécessite la clé de distribution d’origine. Aucun secret de signature n’est conservé dans ce dépôt public.
