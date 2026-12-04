const { parseWhen, nextOccurrence } = require(require("path").join(__dirname, "..", "assets", "dates.js"));
// Jeudi 4 décembre 2026, 10:53
const now = new Date(2026, 11, 4, 10, 53);
const fmt = (d) => d ? `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,"0")}-${String(d.getDate()).padStart(2,"0")} ${String(d.getHours()).padStart(2,"0")}:${String(d.getMinutes()).padStart(2,"0")}` : "null";
const cases = [
  ["demain à 11 h répondre au devis", "2026-12-05 11:00", "", "répondre au devis"],
  ["répondre au devis demain à 11h", "2026-12-05 11:00", "", "répondre au devis"],
  ["appeler Paul à 9h30", "2026-12-05 09:30", "", "appeler Paul"],
  ["appeler Paul à 15h", "2026-12-04 15:00", "", "appeler Paul"],
  ["dans 10 minutes sortir le linge", "2026-12-04 11:03", "", "sortir le linge"],
  ["dans deux heures relancer Marc", "2026-12-04 12:53", "", "relancer Marc"],
  ["dans une demi-heure pause", "2026-12-04 11:23", "", "pause"],
  ["dans 3 jours payer le loyer", "2026-12-07 09:00", "", "payer le loyer"],
  ["ce soir sortir les poubelles", "2026-12-04 19:00", "", "sortir les poubelles"],
  ["demain matin dentiste", "2026-12-05 09:00", "", "dentiste"],
  ["après-demain à 14h30 réunion", "2026-12-06 14:30", "", "réunion"],
  ["lundi à 8h réunion d'équipe", "2026-12-07 08:00", "", "réunion d'équipe"],
  ["vendredi prochain à 10h point budget", "2026-12-11 10:00", "", "point budget"],
  ["vendredi à 18h sport", "2026-12-04 18:00", "", "sport"],
  ["jeudi à 18h sport", "2026-12-10 18:00", "", "sport"],
  ["le 12 décembre anniversaire de Léa", "2026-12-12 09:00", "", "anniversaire de Léa"],
  ["le 2 décembre facture", "2027-12-02 09:00", "", "facture"],
  ["le 1er janvier 2027 à 0h bonne année", "2027-01-01 00:00", "", "bonne année"],
  ["le 15/01 à 10h visite", "2027-01-15 10:00", "", "visite"],
  ["tous les jours à 8h prendre le médicament", "2026-12-05 08:00", "day", "prendre le médicament"],
  ["tous les lundis à 9h point hebdo", "2026-12-07 09:00", "week", "point hebdo"],
  ["en semaine à 7h30 réveil", "2026-12-07 07:30", "weekdays", "réveil"],
  ["le 5 de chaque mois payer le loyer", "2026-12-05 09:00", "month:5", "payer le loyer"],
  ["le 2 de chaque mois payer le loyer", "2027-01-02 09:00", "month:2", "payer le loyer"],
  ["chaque mois le 31 relevé", "2026-12-31 09:00", "month:31", "relevé"],
  ["à 7 heures du soir appeler maman", "2026-12-04 19:00", "", "appeler maman"],
  ["à midi déjeuner avec Sophie", "2026-12-04 12:00", "", "déjeuner avec Sophie"],
  ["à 9h et demie café", "2026-12-05 09:30", "", "café"],
  ["acheter du pain", null, "", "acheter du pain"],
  ["le 3 à 10h banque", "2027-01-03 10:00", "", "banque"],
  ["chaque soir arroser les plantes", "2026-12-04 19:00", "day", "arroser les plantes"],
  ["demain soir à 20h ciné", "2026-12-05 20:00", "", "ciné"],
];
let fail = 0;
for (const [text, date, repeat, rest] of cases) {
  const r = parseWhen(text, now);
  const ok = (date === null || fmt(r.date) === date) && r.repeat === repeat && r.rest === rest;
  if (!ok) { fail++; console.log("ÉCHEC", JSON.stringify(text), "→", fmt(r.date), JSON.stringify(r.repeat), JSON.stringify(r.rest), "| attendu", date, repeat, rest); }
}
// Répétitions
const t = (d, rep, after, exp) => { const r = fmt(nextOccurrence(d, rep, after)); if (r !== exp) { fail++; console.log("ÉCHEC next", rep, r, "attendu", exp); } };
t(new Date(2026, 0, 31, 9), "month:31", new Date(2026, 0, 31, 10), "2026-02-28 09:00");
t(new Date(2026, 1, 28, 9), "month:31", new Date(2026, 1, 28, 10), "2026-03-31 09:00");
t(new Date(2026, 11, 4, 7, 30), "weekdays", new Date(2026, 11, 4, 8), "2026-12-07 07:30");
t(new Date(2026, 11, 4, 8), "day", new Date(2026, 11, 6, 9), "2026-12-07 08:00");
t(new Date(2026, 11, 7, 9), "week", new Date(2026, 11, 20), "2026-12-21 09:00");
console.log(fail ? fail + " échec(s)" : "Tous les cas passent (" + cases.length + " + 5)");
process.exit(fail ? 1 : 0);
