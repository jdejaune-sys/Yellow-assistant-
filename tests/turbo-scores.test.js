// Script Apps Script « Yellow → TurboTracker » (assets/turbo-scores.gs) exécuté sur un Sheet
// simulé : seules les colonnes des scores Samsung changent, ligne du jour trouvée ou créée.
const fs = require("fs");
const path = require("path");
const vm = require("vm");

const SHEET_ID = "1gAbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcd";
const TOKEN = "jeton-du-telephone";
const HEADERS = [
  "date", "pas", "sommeil_min", "sommeil_profond_min", "sommeil_rem_min", "sommeil_leger_min", "eveil_min",
  "coucher", "lever", "fc_repos", "fc_moyenne", "hrv_ms", "poids_kg", "kcal_actives",
  "exercice_min", "nb_activites", "activites", "maj",
  "course_km", "course_min", "course_vitesse_kmh", "course_fc", "course_efficacite_m_par_battement", "course_derive_pct",
  "score_sommeil_calcule", "score_sommeil_samsung", "score_sante_samsung",
  "poids_source", "masse_grasse_pct", "masse_maigre_kg",
  "sommeil_latence_min", "sommeil_reveils_nb", "sommeil_fc_moy", "sommeil_fc_min", "sommeil_spo2_moy", "sommeil_spo2_min", "sommeil_freq_resp",
  "score_energie_calcule",
];
const SLEEP = HEADERS.indexOf("score_sommeil_samsung"), ENERGY = HEADERS.indexOf("score_sante_samsung");

// Feuille simulée : cellules (lignes de valeurs), formats ('@' = texte) ; une date écrite dans une
// cellule qui n'est pas au format texte devient un objet Date, comme dans Sheets.
class Sheet {
  constructor(name) {
    this.name = name;
    this.rows = [];
    this.text = new Set();
    this.frozen = 0;
  }
  getName() { return this.name; }
  getLastRow() { return this.rows.length; }
  setFrozenRows(n) { this.frozen = n; }
  set(r, c, v) {
    while (this.rows.length < r) this.rows.push([]);
    const row = this.rows[r - 1];
    while (row.length < c) row.push("");
    if (typeof v === "string" && /^\d{4}-\d{2}-\d{2}$/.test(v) && !this.text.has(r + ":" + c))
      v = new Date(v + "T00:00:00");
    row[c - 1] = v;
  }
  get(r, c) { return (this.rows[r - 1] || [])[c - 1] ?? ""; }
  width() { return Math.max(0, ...this.rows.map((r) => r.length)); }
  getDataRange() {
    const w = this.width();
    return { getValues: () => this.rows.map((r) => Array.from({ length: w }, (_, i) => r[i] ?? "")) };
  }
  getRange(r, c, nr = 1, nc = 1) {
    const sh = this;
    const range = {
      setValues(v) { v.forEach((row, i) => row.forEach((x, j) => sh.set(r + i, c + j, x))); return range; },
      setValue(x) { sh.set(r, c, x); return range; },
      setNumberFormat(f) {
        for (let i = 0; i < nr; i++) for (let j = 0; j < nc; j++) if (f === "@") sh.text.add(r + i + ":" + (c + j));
        return range;
      },
      sort(col) {
        const part = sh.rows.slice(r - 1, r - 1 + nr);
        const key = (x) => String(x[col - 1] instanceof Date ? x[col - 1].toISOString() : x[col - 1]);
        part.sort((a, b) => (key(a) < key(b) ? -1 : key(a) > key(b) ? 1 : 0));
        sh.rows.splice(r - 1, nr, ...part);
        return range;
      },
    };
    return range;
  }
}
function book() {
  const sheets = {};
  return {
    sheets,
    getName: () => "TurboTracker",
    getSpreadsheetTimeZone: () => "Europe/Paris",
    getSheetByName: (n) => sheets[n] || null,
    insertSheet: (n) => (sheets[n] = new Sheet(n)),
  };
}
function load(ss) {
  const code = fs
    .readFileSync(path.join(__dirname, "..", "assets", "turbo-scores.gs"), "utf8")
    .replace("%SHEET_ID%", SHEET_ID)
    .replace("%TOKEN%", TOKEN);
  const pad = (n) => String(n).padStart(2, "0");
  const ctx = {
    SpreadsheetApp: { openById: (id) => { if (id !== SHEET_ID) throw new Error("openById : accès refusé"); return ss; } },
    LockService: { getScriptLock: () => ({ waitLock() {}, releaseLock() {} }) },
    Utilities: { formatDate: (d) => d.getFullYear() + "-" + pad(d.getMonth() + 1) + "-" + pad(d.getDate()) },
    ContentService: {
      MimeType: { JSON: "json" },
      createTextOutput: (s) => ({ s, setMimeType() { return this; } }),
    },
  };
  vm.createContext(ctx);
  vm.runInContext(code, ctx);
  return (body) => JSON.parse(ctx.doPost({ postData: { contents: JSON.stringify(body) } }).s);
}

let fail = 0;
function check(name, ok) {
  console.log((ok ? "OK    " : "ÉCHEC ") + name);
  if (!ok) fail++;
}

// Onglet du mois tel que TurboTracker le remplit : deux jours déjà envoyés.
const ss = book();
const dec = ss.insertSheet("Samsung Health 2026-12");
dec.getRange(1, 1, 1, HEADERS.length).setValues([HEADERS]);
[1, 8, 9].forEach((c) => dec.getRange(1, c, 1000, 1).setNumberFormat("@"));
const day = (d, steps) => {
  const r = HEADERS.map(() => "");
  r[0] = d;
  r[1] = steps;
  r[24] = 80;
  return r;
};
dec.getRange(2, 1, 2, HEADERS.length).setValues([day("2026-12-08", 368), day("2026-12-09", 9552)]);
const post = load(ss);

let r = post({ token: "autre", type: "ping" });
check("Jeton refusé", r.ok === false && r.error === "unauthorized");
r = post({ token: TOKEN, type: "ping" });
check("Ping : nom du Sheet", r.ok === true && r.sheet === "TurboTracker");
r = post({ token: TOKEN, type: "health_days" });
check("Autre demande refusée", r.ok === false && r.error === "type");

const before = JSON.stringify(dec.rows[2].filter((_, i) => i !== SLEEP && i !== ENERGY));
r = post({ token: TOKEN, type: "samsung_scores", date: "2026-12-09", sleep: 82, energy: 76 });
check(
  "Ligne existante : deux scores écrits " + JSON.stringify(r),
  r.ok && !r.added && dec.get(3, SLEEP + 1) === 82 && dec.get(3, ENERGY + 1) === 76 && dec.rows.length === 3,
);
check(
  "Ligne existante : autres colonnes intactes",
  JSON.stringify(dec.rows[2].filter((_, i) => i !== SLEEP && i !== ENERGY)) === before &&
    dec.get(3, 2) === 9552 && dec.get(3, 25) === 80 && dec.get(2, SLEEP + 1) === "",
);
r = post({ token: TOKEN, type: "samsung_scores", date: "2026-12-09", sleep: "", energy: 71 });
check("Un seul score : l’autre garde sa valeur", r.ok && dec.get(3, SLEEP + 1) === 82 && dec.get(3, ENERGY + 1) === 71);

r = post({ token: TOKEN, type: "samsung_scores", date: "2026-12-10", sleep: 90 });
check(
  "Jour absent : ligne créée, date en texte " + JSON.stringify(dec.rows.map((x) => x[0])),
  r.ok && r.added && dec.rows.length === 4 && dec.get(4, 1) === "2026-12-10" && dec.get(4, SLEEP + 1) === 90,
);
r = post({ token: TOKEN, type: "samsung_scores", date: "2026-12-05", energy: 64 });
check(
  "Lignes gardées dans l’ordre des dates",
  r.ok && dec.rows.slice(1).map((x) => x[0]).join() === "2026-12-05,2026-12-08,2026-12-09,2026-12-10" &&
    dec.get(2, ENERGY + 1) === 64 && dec.get(4, ENERGY + 1) === 71,
);

const rows = JSON.stringify(dec.rows);
for (const [name, body] of [
  ["Score hors limites", { date: "2026-12-10", sleep: 101 }],
  ["Score décimal", { date: "2026-12-10", sleep: 80.5 }],
  ["Date invalide", { date: "10/12/2026", sleep: 80 }],
  ["Aucun score", { date: "2026-12-10" }],
]) {
  r = post({ token: TOKEN, type: "samsung_scores", ...body });
  check(name + " refusé (" + r.error + ")", r.ok === false && JSON.stringify(dec.rows) === rows);
}

// Ancien onglet dont la colonne date n'est pas au format texte : dates lues comme objets Date.
const nov = ss.insertSheet("Samsung Health 2026-11");
nov.getRange(1, 1, 1, HEADERS.length).setValues([HEADERS]);
nov.getRange(2, 1, 1, HEADERS.length).setValues([day("2026-11-30", 1200)]);
r = post({ token: TOKEN, type: "samsung_scores", date: "2026-11-30", sleep: 77 });
check("Date lue comme date : ligne retrouvée", r.ok && !r.added && nov.rows.length === 2 && nov.get(2, SLEEP + 1) === 77);

// Nouveau mois pas encore envoyé par TurboTracker : onglet créé avec ses en-têtes.
r = post({ token: TOKEN, type: "samsung_scores", date: "2027-01-01", sleep: 70, energy: 68 });
const jan = ss.sheets["Samsung Health 2027-01"];
check(
  "Nouveau mois : onglet créé avec les en-têtes de TurboTracker",
  r.ok && jan && jan.rows[0].join() === HEADERS.join() && jan.frozen === 1 &&
    jan.get(2, 1) === "2027-01-01" && jan.get(2, SLEEP + 1) === 70 && jan.get(2, ENERGY + 1) === 68,
);

// Onglet sans les colonnes des scores (structure inattendue) : rien n'est écrit.
const odd = ss.insertSheet("Samsung Health 2027-02");
odd.getRange(1, 1, 1, 3).setValues([["date", "pas", "sommeil_min"]]);
r = post({ token: TOKEN, type: "samsung_scores", date: "2027-02-01", sleep: 70 });
check("Colonnes absentes : erreur, rien d’écrit", r.ok === false && /absente/.test(r.error) && odd.rows.length === 1);

if (fail) {
  console.log(fail + " échec(s)");
  process.exit(1);
}
console.log("Script TurboTracker : tous les cas passent");
