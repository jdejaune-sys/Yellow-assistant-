/**
 * Yellow Assistant → Sheet TurboTracker : scores Samsung Health du matin.
 *
 * Projet Apps Script autonome (script.google.com → Nouveau projet), indépendant du script de
 * TurboTracker, qui ne change pas. Il ne remplit que les colonnes « score_sommeil_samsung » et
 * « score_sante_samsung » (score d'énergie) de la ligne du jour, dans l'onglet
 * « Samsung Health AAAA-MM » ; TurboTracker garde ces deux scores quand il synchronise la journée.
 *
 * Déploiement : Déployer → Nouveau déploiement → Application Web, exécuter en tant que Moi,
 * accès : Tout le monde. Yellow a écrit ci-dessous l'identifiant du Sheet et le jeton du téléphone.
 */
var SHEET_ID = '%SHEET_ID%';
var TOKEN = '%TOKEN%';
var PREFIX = 'Samsung Health ';
// En-têtes de TurboTracker (HEALTH_HEADERS de son script), pour un onglet de mois encore absent.
var HEADERS = [
  'date', 'pas', 'sommeil_min', 'sommeil_profond_min', 'sommeil_rem_min', 'sommeil_leger_min', 'eveil_min',
  'coucher', 'lever', 'fc_repos', 'fc_moyenne', 'hrv_ms', 'poids_kg', 'kcal_actives',
  'exercice_min', 'nb_activites', 'activites', 'maj',
  'course_km', 'course_min', 'course_vitesse_kmh', 'course_fc', 'course_efficacite_m_par_battement', 'course_derive_pct',
  'score_sommeil_calcule', 'score_sommeil_samsung', 'score_sante_samsung',
  'poids_source', 'masse_grasse_pct', 'masse_maigre_kg',
  'sommeil_latence_min', 'sommeil_reveils_nb', 'sommeil_fc_moy', 'sommeil_fc_min', 'sommeil_spo2_moy', 'sommeil_spo2_min', 'sommeil_freq_resp',
  'score_energie_calcule'
];
var COLUMNS = { sleep: 'score_sommeil_samsung', energy: 'score_sante_samsung' };

function doGet() {
  return json_({ ok: true, service: 'Yellow → TurboTracker', version: 1 });
}

function doPost(e) {
  try {
    var body = JSON.parse((e && e.postData && e.postData.contents) || '{}');
    if (body.token !== TOKEN) return json_({ ok: false, error: 'unauthorized' });
    var ss = SpreadsheetApp.openById(SHEET_ID);
    if (body.type === 'ping') return json_({ ok: true, sheet: ss.getName() });
    if (body.type !== 'samsung_scores') return json_({ ok: false, error: 'type' });
    return json_(saveScores_(ss, body));
  } catch (err) {
    return json_({ ok: false, error: String((err && err.message) || err) });
  }
}

// Scores d'une journée (date aaaa-mm-jj, sleep et energy de 0 à 100, l'un ou l'autre) : seules ces
// cases changent ; la ligne du jour est créée si TurboTracker ne l'a pas encore envoyée.
function saveScores_(ss, body) {
  var date = String(body.date || '');
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return { ok: false, error: 'date' };
  var values = {}, count = 0;
  for (var key in COLUMNS) {
    var v = body[key];
    if (v === null || v === undefined || v === '') continue;
    v = Number(v);
    if (!(v >= 0 && v <= 100) || Math.round(v) !== v) return { ok: false, error: 'score' };
    values[key] = v;
    count++;
  }
  if (!count) return { ok: false, error: 'empty' };
  var lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    var name = PREFIX + date.substring(0, 7);
    var sh = ss.getSheetByName(name);
    if (!sh) {
      sh = ss.insertSheet(name);
      sh.getRange(1, 1, 1, HEADERS.length).setValues([HEADERS]);
      sh.setFrozenRows(1);
      [1, 8, 9].forEach(function (c) { sh.getRange(1, c, 1000, 1).setNumberFormat('@'); });
    }
    var data = sh.getDataRange().getValues();
    var head = data[0];
    var cols = {};
    for (key in values) {
      cols[key] = head.indexOf(COLUMNS[key]) + 1;
      if (!cols[key]) return { ok: false, error: 'colonne ' + COLUMNS[key] + ' absente' };
    }
    var tz = ss.getSpreadsheetTimeZone() || 'Europe/Paris';
    var row = 0;
    for (var i = 1; i < data.length && !row; i++) {
      var d = data[i][0];
      if (Object.prototype.toString.call(d) === '[object Date]') d = Utilities.formatDate(d, tz, 'yyyy-MM-dd');
      if (String(d) === date) row = i + 1;
    }
    var added = !row;
    if (added) {
      row = Math.max(sh.getLastRow(), 1) + 1;
      sh.getRange(row, 1).setNumberFormat('@').setValue(date);
    }
    for (key in values) sh.getRange(row, cols[key]).setValue(values[key]);
    // Lignes gardées dans l'ordre des dates, comme le fait TurboTracker.
    if (added && row > 2) sh.getRange(2, 1, row - 1, head.length).sort(1);
    return { ok: true, date: date, added: added };
  } finally {
    lock.releaseLock();
  }
}

function json_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(ContentService.MimeType.JSON);
}
