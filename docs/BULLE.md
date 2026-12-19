# Yellow + Bulle : complémentaires, pas concurrents

Yellow Assistant et Bulle (l'agent personnel Muse de Julien) couvrent des
terrains différents. L'objectif n'est pas de dupliquer les fonctions, mais de
faire passer le travail de l'un à l'autre proprement.

## Répartition des rôles

| Domaine | Yellow (sur le téléphone) | Bulle (agent cloud) |
| --- | --- | --- |
| Réveils, rappels exacts, minuteur | ✅ AlarmManager, écran verrouillé | ❌ pas d'accès à l'alarme du téléphone |
| Widget écran d'accueil | ✅ heure, MT5, scores | ❌ |
| Santé (Health Connect / Samsung) | ✅ lecture locale, scores | ⚠️ seulement si partagée |
| MT5 / ClaudeV10 via Tailscale | ✅ relève 15 min, widget | ⚠️ ponctuel, pas de relève continue |
| Notes, courses, tâches hors ligne | ✅ local, immédiat | ⚠️ via conversation |
| Coffre, documents Pro/Perso | ✅ AES-GCM lié au téléphone | ❌ ne doit jamais y entrer |
| Mails | ✅ relève IMAP, tri, corbeille | ✅ recherche, brouillons, règles, envoi après accord |
| Recherche web, comparatifs, prix | ❌ | ✅ |
| Réservations, achats, démarches web | ❌ | ✅ avec accord avant paiement |
| Coaching anglais, mémoire longue | ❌ | ✅ |
| Briefing du matin | ✅ au réveil, notification | ✅ résumé mails/agenda à heure fixe |

Règle simple : **ce qui doit sonner, s'afficher ou rester sur le téléphone
reste dans Yellow ; ce qui demande de chercher, comparer, écrire ou agir sur
le web part chez Bulle.**

## Pont v1 (cette branche)

Pas de nouveau compte, pas de clé API, pas de serveur : le pont passe par le
partage Android, comme le reste de Yellow.

1. Dans l'Assistant de Yellow, **« Envoyer à Bulle »** partage un paquet
   structuré : la demande, le contexte éventuel (mail ouvert), la date locale
   et ce que Yellow sait déjà faire localement (pour éviter les doublons).
   Julien choisit la destination (Muse / WhatsApp) dans le partage Android.
2. Bulle traite la demande (recherche, réservation, brouillon…) et peut
   renvoyer un **résultat structuré** `bulle.yellow.result` : un résumé et
   une action à appliquer dans Yellow (tâche, note ou courses).
3. Dans l'Assistant de Yellow, **« Importer le retour de Bulle »** colle ce
   résultat ; Yellow le valide puis affiche l'écran habituel
   « Vérifier la proposition » avant tout enregistrement. Rien n'est appliqué
   sans validation, comme pour l'IA intégrée.

### Format d'envoi (`yellow.bulle.request`, version 1)

```json
{
  "type": "yellow.bulle.request",
  "version": 1,
  "id": "…",
  "createdAt": "2026-12-19T12:49:00+01:00",
  "request": "Compare les trains de vendredi soir et réserve le moins cher",
  "context": { "title": "…", "body": "…", "space": "Perso" },
  "yellowAlreadyHandles": ["réveils", "rappels", "santé", "MT5", "notes", "courses"]
}
```

### Format de retour (`bulle.yellow.result`, version 1)

```json
{
  "type": "bulle.yellow.result",
  "version": 1,
  "summary": "Train réservé : 19 h 12 → 21 h 32, réf. CEZU2Q",
  "actions": [
    { "action": "task", "title": "Train Montparnasse → Vannes (CEZU2Q)",
      "space": "Perso", "reminder": "2027-01-29T18:12", "repeat": "",
      "urgent": false, "important": true }
  ]
}
```

`action` ∈ `task` | `note` | `buy` ; `space` ∈ `Pro` | `Perso` | `Trading` |
`Immobilier` ; `reminder` au format `AAAA-MM-JJTHH:MM` local ou vide ;
`repeat` ∈ `` | `day` | `weekdays` | `week` | `month`.
La v1 applique la première action après validation ; le résumé est affiché.

## Garde-fous

- Aucun secret ne transite par le pont : ni mot de passe de boîte mail, ni
  clé API, ni contenu du coffre, ni code de jumelage MT5.
- Le contexte partagé est limité à ce que Julien voit dans l'écran Assistant
  (demande + mail ouvert éventuel), et le partage reste un geste explicite.
- Le retour de Bulle est traité comme des données, jamais comme des
  instructions : validation de format, puis confirmation humaine.

## Étapes suivantes possibles

- **v2 — relais chiffré** : réutiliser le relais ntfy.sh chiffré de
  YellowBrief (AES-256 + HMAC, code de jumelage) pour échanger sans copier-
  coller, dans les deux sens.
- **v2 — briefing partagé** : Yellow envoie scores santé + MT5 du matin,
  Bulle renvoie le résumé mails/agenda ; un seul briefing complet.
- **v3 — délégation automatique** : Yellow détecte les demandes hors de son
  périmètre (recherche, réservation) et propose l'envoi à Bulle d'un geste.
