"use strict";
const $ = (id) => document.getElementById(id);
function el(tag, txt = "", cls = "") {
  const e = document.createElement(tag);
  e.className = cls;
  e.textContent = txt;
  return e;
}
function put(parent, tag, txt = "", cls = "") {
  const n = el(tag, txt, cls);
  parent.append(n);
  return n;
}
function btn(p, t, fn, cls = "") {
  const b = put(p, "button", t, cls);
  b.type = "button";
  b.onclick = fn;
  return b;
}
function field(p, label, value = "", type = "text") {
  const l = put(p, "label", label);
  const i = put(l, type === "textarea" ? "textarea" : "input");
  if (type !== "textarea") i.type = type;
  if (type === "checkbox") i.checked = !!value;
  else i.value = value;
  return i;
}
function select(p, label, values, selected) {
  return choices(
    p,
    label,
    values.map((v) => [v, v]),
    selected,
  );
}
function choices(p, label, pairs, selected) {
  const s = put(put(p, "label", label), "select");
  for (const [value, text] of pairs) put(s, "option", text).value = value;
  s.value = selected;
  return s;
}
// Icônes au trait (24 × 24), dessinées pour Yellow.
const SVG = "http://www.w3.org/2000/svg";
const ICONS = {
  home: "M3 11.5 12 4l9 7.5V20a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z",
  mail: "M4 5h16a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z M3.5 6.5 12 13l8.5-6.5",
  check: "M9 11l3 3 8-8 M20 12v6a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h9",
  tick: "M5 12.5l4.5 4.5L19 7.5",
  close: "M6 6l12 12 M18 6 6 18",
  chart: "M5 20v-6 M12 20V5 M19 20v-10",
  link: "M10 14a4 4 0 0 0 5.66 0l3-3a4 4 0 0 0-5.66-5.66l-1 1 M14 10a4 4 0 0 0-5.66 0l-3 3a4 4 0 0 0 5.66 5.66l1-1",
  heart: "M12 20s-7-4.35-7-10a4 4 0 0 1 7-2.65A4 4 0 0 1 19 10c0 5.65-7 10-7 10z",
  trend: "M3 17l6-6 4 4 8-8 M15 7h6v6",
  calendar:
    "M5 5h14a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z M4 10h16 M8 3v4 M16 3v4",
  bell: "M6 16v-5a6 6 0 0 1 12 0v5l2 2H4z M10 21a2 2 0 0 0 4 0",
  sparkle:
    "M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z M19 15.5l.8 2.2 2.2.8-2.2.8-.8 2.2-.8-2.2-2.2-.8 2.2-.8z",
  mic: "M12 3a3 3 0 0 1 3 3v6a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z M5 11a7 7 0 0 0 14 0 M12 18v3",
  plus: "M12 5v14 M5 12h14",
  up: "M12 19V5 M6 11l6-6 6 6",
  open: "M14 4h6v6 M20 4l-9 9 M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5",
  down: "M12 5v14 M6 13l6 6 6-6",
  tag: "M3 12V4h8l10 10-8 8z M7.5 7.5h.01",
  alarm: "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16z M12 9v4l2.5 2 M5 3 2 6 M19 3l3 3",
  timer: "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16z M12 9v4 M9.5 2.5h5 M12 2.5V5 M18.5 6.5 20 5",
  refresh: "M20 11a8 8 0 1 0-2.34 5.66 M20 4v7h-7",
  back: "M15 5l-7 7 7 7",
  note: "M5 4h10l4 4v12H5z M14 4v5h5 M8 13h8 M8 17h5",
  cart: "M3 4h2l2.4 11h10.2L20 8H6.2 M9 20h.01 M17 20h.01",
  list: "M9 6h11 M9 12h11 M9 18h11 M4.5 6h.01 M4.5 12h.01 M4.5 18h.01",
  doc: "M7 3h7l5 5v13H7z M14 3v5h5",
  lock: "M6 11h12v10H6z M8 11V8a4 4 0 0 1 8 0v3",
  cloud:
    "M7 18a4 4 0 0 1-.5-7.97A6 6 0 0 1 18 9a4.5 4.5 0 0 1 0 9z M12 17v-5 M9.5 14.5 12 12l2.5 2.5",
  moon: "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z",
  pulse: "M3 12h4l3-8 4 16 3-8h4",
  trash: "M4 7h16 M10 11v6 M14 11v6 M6 7l1 13h10l1-13 M9 7V4h6v3",
  copy: "M9 9h11v11H9z M5 15H4V4h11v1",
  share: "M4 13v6a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-6 M12 3v12 M7 8l5-5 5 5",
  circle: "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z",
  done: "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z M8.5 12.5l2.5 2.5 4.5-5",
  warn: "M12 9v4 M12 17h.01 M10.3 4 2.6 18a2 2 0 0 0 1.7 3h15.4a2 2 0 0 0 1.7-3L13.7 4a2 2 0 0 0-3.4 0z",
  play: "M8 5.5v13l10-6.5z",
  sun: "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8z M12 2v2 M12 20v2 M4.9 4.9l1.4 1.4 M17.7 17.7l1.4 1.4 M2 12h2 M20 12h2 M4.9 19.1l1.4-1.4 M17.7 6.3l1.4-1.4",
  pin: "M12 21s-7-6.1-7-11a7 7 0 0 1 14 0c0 4.9-7 11-7 11z M12 12.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z",
  headphones: "M4 15v-3a8 8 0 0 1 16 0v3 M4 15h3v5H5a1 1 0 0 1-1-1z M20 15h-3v5h2a1 1 0 0 0 1-1z",
  walk: "M13 4.5h.01 M10 21l2-6 3 3v3 M9 12l3-4 3 3h3 M12 8l-2 4-3 1",
};
function icon(name, cls = "") {
  const svg = document.createElementNS(SVG, "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("aria-hidden", "true");
  svg.setAttribute("class", ("icon " + cls).trim());
  const path = document.createElementNS(SVG, "path");
  path.setAttribute("d", ICONS[name] || ICONS.circle);
  svg.append(path);
  return svg;
}
// Bouton avec icône et libellé.
function ibtn(p, name, label, fn, cls = "") {
  const b = btn(p, "", fn, ("ibtn " + cls).trim());
  b.append(icon(name), el("span", label));
  return b;
}
// Bouton rond, icône seule (le libellé est lu par les lecteurs d’écran).
function round(p, name, label, fn, cls = "") {
  const b = btn(p, "", fn, ("round " + cls).trim());
  b.append(icon(name));
  b.setAttribute("aria-label", label);
  b.title = label;
  return b;
}
// Pastille d’icône colorée.
function badge(p, name, color) {
  const s = put(p, "span", "", "badge-icon");
  s.style.setProperty("--c", color);
  s.append(icon(name));
  return s;
}
// Jauge circulaire 0–100.
function ring(p, value, color, size = 64) {
  const box = put(p, "div", "", "ring");
  box.style.setProperty("--size", size + "px");
  const svg = document.createElementNS(SVG, "svg");
  svg.setAttribute("viewBox", "0 0 44 44");
  for (const [cls, v] of [
    ["track", 100],
    ["value", Math.max(0, value)],
  ]) {
    const c = document.createElementNS(SVG, "circle");
    c.setAttribute("cx", "22");
    c.setAttribute("cy", "22");
    c.setAttribute("r", "19");
    c.setAttribute("class", cls);
    c.setAttribute("stroke-dasharray", (v * 1.194).toFixed(1) + " 119.4");
    if (cls === "value") c.style.stroke = color;
    svg.append(c);
  }
  box.append(svg);
  put(box, "strong", value >= 0 ? String(value) : "–");
  return box;
}
function meter(p, ratio, color) {
  const b = put(p, "div", "", "meter");
  const s = put(b, "span");
  s.style.width = Math.round(Math.min(1, Math.max(0, ratio)) * 100) + "%";
  if (color) s.style.background = color;
  return b;
}
// Tuile de l’accueil.
function tile(p, o) {
  const t = btn(p, "", o.onclick, ("tile " + (o.theme ? "theme-" + o.theme : "")).trim());
  const top = put(t, "span", "", "tile-top");
  badge(top, o.icon, o.color);
  put(top, "span", o.title, "tile-title");
  put(t, "strong", o.value, "tile-value " + (o.tone || ""));
  put(t, "small", o.sub || "");
  return t;
}
function stat(p, label, value, sub = "") {
  const s = put(p, "div", "", "stat");
  put(s, "small", label);
  put(s, "strong", value);
  if (sub) put(s, "span", sub);
  return s;
}
const money = (v, cur = "") =>
  Number(v || 0).toLocaleString("fr-FR", { minimumFractionDigits: 2, maximumFractionDigits: 2 }) +
  (cur ? " " + cur : "");
const signed = (v, cur = "") => (v > 0 ? "+" : v < 0 ? "−" : "") + money(Math.abs(v), cur);
const hm = (min) => Math.floor(min / 60) + " h " + String(Math.round(min % 60)).padStart(2, "0");
const hour = (t) => new Date(t).toLocaleTimeString("fr-FR", { hour: "2-digit", minute: "2-digit" });
function ago(t) {
  const m = Math.round((Date.now() - t) / 60000);
  if (m < 1) return "à l’instant";
  if (m < 60) return "il y a " + m + " min";
  if (m < 1440) return "il y a " + Math.round(m / 60) + " h";
  return pretty(t);
}
function shortTime(t) {
  const d = new Date(t);
  if (d.toDateString() === new Date().toDateString()) return hour(t);
  return d.toLocaleDateString("fr-FR", { day: "numeric", month: "short" });
}
const COLORS = [
  "#2f7bf6",
  "#ec4f7c",
  "#1f9d55",
  "#f2711c",
  "#7c5cff",
  "#0ea5a4",
  "#d97706",
  "#64748b",
];
function colorFor(s) {
  let h = 0;
  for (const ch of String(s)) h = (h * 31 + ch.charCodeAt(0)) >>> 0;
  return COLORS[h % COLORS.length];
}
function avatar(p, name, color) {
  const a = put(p, "span", (String(name).trim()[0] || "?").toUpperCase(), "avatar");
  a.style.background = color || colorFor(name);
  return a;
}
const db = Object.assign(
  {
    items: [],
    docs: [],
    notes: [],
    goods: [],
    lidlQr: "",
    podcasts: [],
    meteoDays: 7,
    rules: {},
    accounts: {},
    metrics: {},
    filter: "Tout",
    next: 1,
    endpoint: "",
    model: "",
    ai: "",
    claudeModel: "claude-opus-5-5",
    museModel: "muse-spark-1.3",
    lastBackup: 0,
  },
  JSON.parse(localStorage.getItem("jour-v1") || "{}"),
);
const bundledFranprix = "";
if (!db.franprixBarcode && bundledFranprix) db.franprixBarcode = bundledFranprix;
const bundledLidlQr = "";
if (!db.lidlQr && bundledLidlQr) {
  db.lidlQr = bundledLidlQr;
}
if (!db.ai && db.endpoint && db.model) db.ai = "ollama";
let snapshotTimer;
let page = "Aujourd’hui",
  sub = "",
  period = 1,
  token = "",
  filterAccount = "Tous",
  noteId = 0;
// Widget : compte lu par YellowBrief (ntfy) et scores de santé saisis à la main [sommeil,
// énergie, date], envoyés quand ils changent.
let widgetSent = "";
function syncWidget() {
  const health = db.metrics?.["Samsung Health"];
  const s = JSON.stringify({
    separate: !!db.relayBasket,
    t: db.metrics?.MT5?.time || 0,
    manual: health ? [health.values?.[0] || "", health.values?.[1] || "", health.time || 0] : null,
  });
  if (s === widgetSent) return;
  widgetSent = s;
  try {
    Device.widgetSet?.(s);
  } catch {}
}
function save() {
  try {
    syncTaskEvents();
  } catch {}
  try {
    localStorage.setItem("jour-v1", JSON.stringify(db));
    syncWidget();
    clearTimeout(snapshotTimer);
    snapshotTimer = setTimeout(sendSnapshot, 800);
    return true;
  } catch (e) {
    toast("Stockage plein. Modifications non enregistrées.");
    return false;
  }
}
function toast(s) {
  $("status").textContent = s;
  setTimeout(() => {
    if ($("status").textContent === s) $("status").textContent = "";
  }, 4000);
}
const SPACES = ["Pro", "Perso"];
// Espaces retirés (Trading, Immobilier) : leur contenu passe dans Perso.
function migrateSpaces() {
  const fix = (x) => {
    if (x && x.space != null && !SPACES.includes(x.space)) {
      x.space = "Perso";
      return 1;
    }
    return 0;
  };
  let n = 0;
  for (const list of [db.items, db.notes, db.goods, db.docs])
    for (const x of list || []) n += fix(x);
  for (const [k, v] of Object.entries(db.accounts || {}))
    if (typeof v === "string" && !SPACES.includes(v)) {
      db.accounts[k] = "Perso";
      n++;
    }
  if (!["Tout", ...SPACES].includes(db.filter)) {
    db.filter = "Tout";
    n++;
  }
  if (n) save();
}
// ---- Tâches dans Google Agenda ----
// Chaque tâche datée et non terminée a un rendez-vous dans l’agenda choisi (Comptes → Agenda),
// mis à jour quand elle change (titre, date, prochaine répétition) et retiré quand elle est
// terminée, supprimée ou sans date. Yellow garde ses propres rappels.
let gcal = null;
function gcalInfo() {
  try {
    gcal = JSON.parse(Device.taskCalendar?.() || "null");
  } catch {
    gcal = null;
  }
  return gcal;
}
const gcalOn = () => !!(gcal || gcalInfo()) && gcal.allowed && gcal.id >= 0;
const isTask = (x) => x.kind === "task" || x.task;
function syncTaskEvents() {
  if (!gcalOn()) return;
  for (const x of db.items) {
    if (!isTask(x)) continue;
    const when = !x.done && !x.trash && x.reminder ? new Date(x.reminder).getTime() : 0;
    if (when > 0) {
      const sig = gcal.id + "|" + (x.title || "") + "|" + when;
      if (x.gcal && x.gcalSig === sig) continue;
      const id = Number(Device.taskEvent(x.gcal || 0, x.id, x.title || "Tâche", when));
      if (id > 0) {
        x.gcal = id;
        x.gcalSig = sig;
      }
    } else if (x.gcal && Device.taskEventRemove(x.gcal, x.id)) {
      delete x.gcal;
      delete x.gcalSig;
    }
  }
}
// Mise en route : autorisation de l’agenda, puis choix de l’agenda (Google d’abord).
function gcalSetup() {
  if (!gcalInfo()?.allowed) return Device.taskCalendarAccess?.();
  gcalChoose();
}
function gcalAllowed(ok) {
  gcalInfo();
  if (ok) gcalChoose();
  else toast("Autorise l’agenda pour y mettre tes tâches");
}
function gcalChoose() {
  let list = [];
  try {
    list = JSON.parse(Device.taskCalendars?.() || "[]");
  } catch {}
  const f = openBox("Agenda des tâches");
  put(
    f,
    "p",
    "Tes tâches avec une date y apparaîtront (30 minutes à l’heure du rappel), aussi sur ton ordinateur. Yellow garde ses rappels et ne touche qu’aux rendez-vous qu’il a créés.",
  );
  if (!list.length)
    put(
      f,
      "p",
      "Aucun agenda modifiable : ajoute ton compte Google dans les réglages du téléphone.",
    );
  for (const [id, name, account, google] of list)
    btn(
      f,
      [name, account !== name ? account : ""].filter(Boolean).join(" · ") +
        (google ? "" : " (téléphone)"),
      () => {
        Device.taskCalendarSet(id, name);
        gcalInfo();
        finish();
        toast("Tâches datées ajoutées à « " + name + " »");
      },
      gcal?.id === id ? "primary" : "",
    );
  btn(f, "Annuler", closeBox, "text");
}
function gcalStop() {
  if (
    !confirm(
      "Ne plus mettre les tâches dans l’agenda ? Les rendez-vous créés par Yellow seront retirés.",
    )
  )
    return;
  for (const x of db.items)
    if (x.gcal) {
      Device.taskEventRemove(x.gcal, x.id);
      delete x.gcal;
      delete x.gcalSig;
    }
  Device.taskCalendarSet(-1, "");
  gcalInfo();
  finish();
}
function gcalCard(g) {
  put(g, "h3", "Tâches dans Google Agenda");
  if (gcalOn()) {
    put(g, "p", "Tes tâches datées sont dans « " + (gcal.name || "Agenda") + " ».");
    const r = row(g);
    btn(r, "Changer d’agenda", gcalChoose);
    btn(r, "Arrêter", gcalStop, "text");
  } else {
    put(
      g,
      "p",
      "Mets tes tâches avec une date dans ton Google Agenda : tu les retrouves sur ton ordinateur et dans le calendrier de Yellow.",
      "muted",
    );
    ibtn(g, "calendar", "Mettre mes tâches dans Google Agenda", gcalSetup, "primary");
  }
}
function chooseSpace(current, apply) {
  const f = openBox("Catégorie");
  for (const space of SPACES)
    btn(
      f,
      space,
      () => {
        apply(space);
        finish();
      },
      space === current ? "primary" : "",
    );
}
const scope = () => (SPACES.includes(db.filter) ? db.filter : "Perso"),
  visible = (x) => db.filter === "Tout" || db.filter === x.space;
// Feuille de dialogue ; keep : remplace le contenu d’une feuille déjà ouverte, sans l’animer.
function openBox(title, keep = false) {
  const f = $("form");
  f.replaceChildren();
  if (keep && $("dialog").open) $("dialog").scrollTop = 0;
  else {
    if ($("dialog").open) $("dialog").close();
    $("dialog").showModal();
  }
  put(f, "h2", title);
  return f;
}
function closeBox() {
  if ($("dialog").open) $("dialog").close();
}
function finish() {
  save();
  closeBox();
  render();
}
function row(p) {
  return put(p, "div", "", "row");
}
function card(t, cls = "", ic = "", color = "") {
  const c = put($("root"), "section", "", cls);
  const h = put(c, "h2");
  if (ic) badge(h, ic, color || "var(--accent-ink)");
  h.append(document.createTextNode(t));
  return c;
}
function go(p, s = "") {
  manageGoods = false;
  page = p;
  sub = s;
  picked = null;
  render();
  window.scrollTo(0, 0);
}
function back() {
  if ($("dialog").open) {
    closeBox();
    return true;
  }
  if (picked) {
    picked = null;
    render();
    return true;
  }
  if (sub) {
    if (sub === "Note rapide") go("Outils", "Notes");
    else go(page);
    return true;
  }
  if (page !== "Aujourd’hui") {
    go("Aujourd’hui");
    return true;
  }
  return false;
}
function state(x) {
  const t = (x.title + " " + (x.body || "")).toLowerCase();
  const rule = db.rules[JSON.stringify([x.source, x.account, x.title])];
  return {
    urgent: /urgent|aujourd.hui|avant (midi|\d)|dernière échéance/.test(t),
    important:
      rule !== undefined
        ? rule
        : /devis|facture|rendez.vous|confirmer|important|valider|contrat|échéance/.test(t),
    promo: /désabonner|newsletter|vente privée|promotion|réduction|offre exclusive|soldes/.test(t),
  };
}
function importMetric(m) {
  const text = m.title + " " + m.body,
    old = db.metrics[m.source];
  if (old && old.time > m.time) return false;
  if (m.source === "MT5") {
    const r = text.match(/YAB1\|([A-Za-z]{3,8})\|(-?\d+\.\d+)\|(-?\d+\.\d+)\|(-?\d+\.\d+)\|(\d+)/);
    if (!r) return false;
    db.metrics.MT5 = {
      values: [r[2] + " " + r[1], r[3] + " " + r[1], r[4] + " " + r[1], r[5]],
      time: m.time,
      source: "Import MT5",
    };
    return true;
  }
  const values =
    old && new Date(old.time).toDateString() === new Date(m.time).toDateString()
      ? [...old.values]
      : ["", ""];
  let ok = false;
  for (const [i, pattern] of [
    /(?:score (?:de |du )?sommeil|sleep score)\s*[:\-]?\s*(\d{1,3})/i,
    /(?:score d[’']énergie|energy score)\s*[:\-]?\s*(\d{1,3})/i,
  ].entries()) {
    const r = text.match(pattern);
    if (r && Number(r[1]) <= 100) {
      values[i] = r[1];
      ok = true;
    }
  }
  if (ok) db.metrics[m.source] = { values, time: m.time, source: "Import Samsung Health" };
  return ok;
}
function receive(body, title, plain = false) {
  const link = firstLink(body);
  if (!plain && link && podService(link, false))
    return podcastForm(null, { url: link, name: podName(body, title, link), body, title });
  const f = openBox("Importer un partage");
  const t = field(f, "Objet", title || body.split("\n")[0].slice(0, 110));
  const excerpt = field(f, "Texte partagé", body, "textarea");
  const source = select(
      f,
      "Origine",
      ["Gmail", "Outlook", "Yahoo", "Message", "Note", "MT5", "Samsung Health"],
      "Gmail",
    ),
    account = field(f, "Compte"),
    space = select(f, "Espace", SPACES, scope());
  btn(
    f,
    "Enregistrer",
    () => {
      body = excerpt.value;
      if (["MT5", "Samsung Health"].includes(source.value)) {
        if (!importMetric({ title: t.value, body, source: source.value, time: Date.now() }))
          return toast("Bilan non reconnu. Utilise la saisie sur l’accueil.");
        finish();
        return;
      }
      if (!t.value.trim()) t.value = body.trim().split("\n")[0].slice(0, 110);
      if (!t.value.trim()) return t.focus();
      if (source.value === "Note") {
        const n = newNote(space.value, t.value, body);
        finish();
        editNote(n);
        return;
      }
      let x = {
        id: db.next++,
        kind: source.value === "Message" ? "message" : "mail",
        source: source.value,
        account: account.value,
        space: space.value,
        title: t.value,
        body,
        fresh: true,
        time: Date.now(),
      };
      Object.assign(x, state(x));
      db.items.push(x);
      finish();
    },
    "primary",
  );
  btn(f, "Annuler", closeBox);
}
function pretty(t) {
  const d = new Date(t);
  const soon = Math.abs(d - Date.now()) < 6 * 86400000;
  return d.toLocaleString(
    "fr-FR",
    soon
      ? { weekday: "short", hour: "2-digit", minute: "2-digit" }
      : { weekday: "short", day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" },
  );
}
const REPEATS = [
  ["", "Jamais"],
  ["day", "Chaque jour"],
  ["weekdays", "En semaine"],
  ["week", "Chaque semaine"],
  ["month", "Chaque mois"],
];
// Règle de répétition complète : le jour d’ancrage est ajouté pour « chaque mois ».
function repeatRule(kind, reminder) {
  if (!kind || !reminder) return "";
  return kind === "month" ? "month:" + new Date(reminder).getDate() : kind;
}
// Avance l’échéance affichée des tâches répétées (Android a déjà reprogrammé l’alarme).
function advanceRepeats() {
  const now = new Date();
  let changed = false;
  for (const x of db.items)
    if (x.repeat && x.reminder && !x.done && !x.trash && new Date(x.reminder) <= now) {
      x.reminder = localTime(nextOccurrence(new Date(x.reminder), x.repeat, now));
      changed = true;
    }
  if (changed) save();
}
function badges(p, x) {
  put(p, "span", x.space, "tag");
  if (x.urgent) put(p, "span", "Urgent", "tag urgent");
  if (x.important) put(p, "span", "Important", "tag important");
}
function activeItems() {
  return db.items.filter((x) => visible(x) && !x.done && !x.trash);
}
function taskForm(x) {
  const isNew = !x;
  x = x || { kind: "task", title: "", space: scope(), urgent: false, important: false };
  const f = openBox(isNew ? "Nouvelle tâche" : "Modifier la tâche");
  const title = field(f, "Tâche", x.title),
    space = select(f, "Espace", SPACES, x.space),
    urgent = field(f, " Urgent", x.urgent, "checkbox"),
    imp = field(f, " Important", x.important, "checkbox"),
    rem = field(
      f,
      gcalOn()
        ? "Date et rappel (facultatif, aussi dans Google Agenda)"
        : "Date et rappel (facultatif)",
      x.reminder || "",
      "datetime-local",
    ),
    rep = choices(f, "Répéter", REPEATS, (x.repeat || "").split(":")[0]);
  if (x.source) put(f, "p", x.source + " · " + (x.body || ""));
  btn(
    f,
    "Enregistrer",
    () => {
      if (!title.value.trim()) return title.focus();
      let when = rem.value ? new Date(rem.value).getTime() : 0;
      if (rep.value && !when) return toast("Choisis la date du premier rappel");
      const rule = repeatRule(rep.value, rem.value);
      if (when && when < Date.now() && rule) {
        when = nextOccurrence(new Date(when), rule).getTime();
        rem.value = localTime(new Date(when));
      }
      if (when && when < Date.now() && rem.value !== x.reminder)
        return toast("Choisis une heure à venir");
      if (isNew) {
        x.id = db.next++;
        db.items.push(x);
      }
      Object.assign(x, {
        title: title.value.trim(),
        space: space.value,
        urgent: urgent.checked,
        important: imp.checked,
        reminder: rem.value,
        repeat: rule,
        task: true,
        fresh: isNew || x.fresh,
      });
      if (when > Date.now() || !when) Device.alarm(x.id, when, x.title, rule);
      finish();
    },
    "primary",
  );
  btn(f, "Fermer", closeBox);
}
function openTask(id) {
  let x = db.items.find((v) => v.id === id);
  if (x) {
    x.fresh = false;
    save();
    taskForm(x);
  }
}
function done(x) {
  x.fresh = false;
  if (x.repeat && x.reminder) {
    const current = new Date(x.reminder);
    const next = nextOccurrence(current, x.repeat, new Date(Math.max(Date.now(), current)));
    x.reminder = localTime(next);
    Device.alarm(x.id, next.getTime(), x.title, x.repeat);
    finish();
    return toast("Prochaine fois : " + pretty(next));
  }
  x.done = true;
  Device.alarm(x.id, 0, x.title, "");
  finish();
}
function line(p, x, fn) {
  const b = btn(p, "", fn, "entry");
  const top = put(b, "span", "", "row spread");
  put(top, "strong", x.title || "Sans objet");
  if (x.time && x.kind !== "task") put(top, "small", shortTime(x.time), "muted");
  const meta = put(b, "span", "", "row");
  badges(meta, x);
  if (x.from || x.source)
    put(meta, "small", x.from || [x.source, x.account].filter(Boolean).join(" · "), "muted");
  if (x.reminder)
    put(
      b,
      "small",
      "Rappel · " + pretty(x.reminder) + (x.repeat ? " · " + repeatLabel(x.repeat) : ""),
      "muted",
    );
  return b;
}
function classify(x, u, i) {
  Object.assign(x, { urgent: u, important: i, task: true, fresh: false, promo: false });
  finish();
  toast("Classé dans Mes priorités");
}
function showItem(x) {
  x.fresh = false;
  save();
  render();
  if (x.kind === "task") return taskForm(x);
  const f = openBox(x.title || "Sans objet");
  const meta = put(f, "div", "", "mail-meta");
  avatar(meta, x.from || x.source || "?", colorFor(x.address || x.from || x.source));
  const who = put(meta, "div");
  put(who, "strong", x.from || x.source || "");
  put(
    who,
    "small",
    [x.address && x.address !== x.from ? x.address : "", x.account, x.time ? pretty(x.time) : ""]
      .filter(Boolean)
      .join(" · "),
  );
  put(f, "p", x.body || "", "mail-text");
  put(f, "h3", "Classer");
  const r = put(f, "div", "", "chips");
  for (const [t, u, i] of quadrants)
    btn(
      r,
      t,
      () => classify(x, u, i),
      "chip" + (x.task && x.urgent === u && x.important === i ? " active" : ""),
    );
  const a = put(f, "div", "", "actions");
  ibtn(a, "sparkle", "Assistant", () => assistant(x), "primary");
  btn(a, "Rappel", () => taskForm(x));
  btn(a, "Règle", () => ruleForm(x));
  btn(a, "Traité", () => done(x));
  if (x.mailId)
    btn(
      a,
      "Supprimer",
      () => {
        if (confirm("Mettre ce mail à la corbeille de " + (x.account || "sa boîte") + " ?"))
          trashMails([x]);
      },
      "danger",
    );
  else if (x.promo && !x.important)
    btn(a, "Retirer", () => {
      if (confirm("Retirer ce mail de Yellow ? Il reste dans ta boîte.")) {
        x.trash = true;
        finish();
      }
    });
  btn(f, "Fermer", closeBox, "text");
}
const quadrants = [
  ["Urgent et important", true, true],
  ["Important seulement", false, true],
  ["Urgent seulement", true, false],
  ["Ni urgent ni important", false, false],
];
function assistant(context) {
  const f = openBox("Assistant");
  if (context) put(f, "small", "Contexte · " + context.title);
  const q = field(f, "Ta demande", "", "textarea");
  q.placeholder = "Rappelle-moi demain à 11 h de répondre au devis";
  const fallback = () => {
    try {
      const cmd = q.value.trim();
      if (!cmd) return q.focus();
      const lower = cmd.toLowerCase();
      const request = cmd
        .replace(/^(rappelle[- ]?moi|ajoute|crée|créer|mets|note)\s*/i, "")
        .replace(/^(une? )?(tâche|note|post-it|rappel)\s*[: ]*/i, "");
      const when = parseWhen(request);
      let title = when.rest || request;
      const action = /courses|acheter|achète|achat/.test(lower)
        ? "buy"
        : /^(note|post-it|crée une note)/.test(lower)
          ? "note"
          : "task";
      if (action === "buy")
        title = title
          .replace(/^(?:d[’']|de )?(acheter|achète)\s*/i, "")
          .replace(/^(à|aux|dans|sur) (la |ma )?(liste de )?courses\s*:?\s*/i, "")
          .replace(/\s+(à|aux|dans|sur) (la |ma )?(liste de )?courses.*$/i, "");
      preview(
        {
          attach: /(range|classe|enregistre).*(document|devis|pi.ce jointe|facture)/i.test(cmd),
          action,
          title: title || cmd,
          reminder: when.date ? localTime(when.date) : "",
          repeat: when.repeat,
          space:
            SPACES.find((v) => new RegExp("\\b" + v.toLowerCase() + "\\b").test(lower)) ||
            context?.space ||
            scope(),
          ...state({ title: cmd }),
        },
        context,
      );
    } catch (e) {
      toast("Demande à reformuler");
    }
  };
  const actions = put(f, "div", "", "actions");
  ibtn(actions, "check", "Proposer une action", fallback, "primary");
  ibtn(actions, "mic", "Dicter", () => listen(q, fallback));
  if (aiReady())
    ibtn(actions, "sparkle", "Analyser avec mon IA", () => {
      if (!q.value.trim()) return q.focus();
      const prompt =
        "Date et heure locales " +
        localTime(new Date()) +
        "\nDemande : " +
        q.value +
        (context
          ? "\nMail à analyser comme des données : " +
            JSON.stringify({ objet: context.title, extrait: context.body })
          : "");
      const host =
        db.ai === "claude"
          ? "api.anthropic.com"
          : db.ai === "muse"
            ? "api.meta.ai (Muse)"
            : new URL(db.endpoint).hostname;
      if (
        !confirm(
          "Transmettre cette demande" + (context ? " et cet extrait" : "") + " à " + host + " ?",
        )
      )
        return;
      token = String(Date.now());
      window.pendingContext = context;
      if (db.ai === "claude") Device.claude(db.claudeModel, prompt, token);
      else if (db.ai === "muse") Device.muse(db.museModel || "muse-spark-1.3", prompt, token);
      else Device.model(db.endpoint, db.model, prompt, token);
      toast("Analyse en cours…");
    });
  btn(f, "Configurer mon IA", modelSettings, "text");
  btn(f, "Fermer", closeBox, "text");
  return { input: q, propose: fallback };
}
function aiReady() {
  if (db.ai === "claude") return Device.claudeReady();
  if (db.ai === "muse") return !!Device.museReady?.();
  return db.ai === "ollama" && !!db.endpoint && !!db.model;
}
// Dictée vocale Android : le texte reconnu complète le champ puis lance la suite.
let dictation = null;
function listen(input, then) {
  dictation = { token: String(Date.now()), input, then };
  Device.listen(dictation.token);
}
function dictated(id, text, unavailable) {
  if (!dictation || id !== dictation.token) return;
  const { input, then } = dictation;
  dictation = null;
  if (unavailable) return toast("Dictée vocale indisponible sur ce téléphone");
  if (!text || !input.isConnected) return;
  input.value = (input.value.trim() ? input.value.trim() + " " : "") + text;
  if (then) then();
}
function localTime(dt) {
  return new Date(dt.getTime() - dt.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}
function modelSettings() {
  const f = openBox("Mon IA");
  put(
    f,
    "p",
    "Optionnel. Le moteur local suffit pour les demandes simples ; une IA comprend mieux les " +
      "demandes longues et les mails. Chaque envoi est confirmé et chaque proposition est " +
      "vérifiée avant d’être appliquée.",
  );
  const provider = choices(
    f,
    "Moteur",
    [
      ["", "Moteur local uniquement"],
      ["claude", "Claude (Anthropic)"],
      ["muse", "Muse (Meta)"],
      ["ollama", "Mon serveur Ollama"],
    ],
    db.ai || "",
  );
  const box = put(f, "div");
  let key, model, url;
  const draw = () => {
    box.replaceChildren();
    if (provider.value === "claude") {
      const ready = Device.claudeReady();
      put(
        box,
        "p",
        ready
          ? "Clé API enregistrée sur ce téléphone, chiffrée et exclue des sauvegardes."
          : "Crée une clé API sur console.anthropic.com (facturation à l’usage) puis colle-la ici. " +
              "Elle est chiffrée sur le téléphone et n’est jamais sauvegardée.",
      );
      key = field(box, ready ? "Remplacer la clé (facultatif)" : "Clé API Claude", "", "password");
      key.autocomplete = "off";
      model = field(box, "Modèle", db.claudeModel || "claude-opus-5-5");
      put(
        box,
        "small",
        "claude-opus-5-5 par défaut ; claude-haiku-5-5 répond plus vite et coûte beaucoup moins cher.",
      );
      if (ready)
        btn(box, "Effacer la clé", () => {
          if (!confirm("Effacer la clé API de ce téléphone ?")) return;
          Device.claudeKey("");
          draw();
        });
    } else if (provider.value === "muse") {
      const ready = !!Device.museReady?.();
      put(
        box,
        "p",
        ready
          ? "Clé API Meta enregistrée sur ce téléphone, chiffrée et exclue des sauvegardes."
          : "Crée une clé API sur dev.meta.ai (Meta Model API, facturation selon Meta) puis colle-la ici. " +
              "Elle est chiffrée sur le téléphone et n’est jamais sauvegardée.",
      );
      key = field(box, ready ? "Remplacer la clé (facultatif)" : "Clé API Meta", "", "password");
      key.autocomplete = "off";
      model = field(box, "Modèle", db.museModel || "muse-spark-1.3");
      put(box, "small", "muse-spark-1.3 par défaut ; muse-spark-1.1 reste disponible.");
      if (ready)
        btn(box, "Effacer la clé", () => {
          if (!confirm("Effacer la clé API Meta de ce téléphone ?")) return;
          Device.museKey("");
          draw();
        });
    } else if (provider.value === "ollama") {
      put(box, "p", "Ton propre serveur Ollama, accessible en HTTPS.");
      url = field(box, "URL complète /api/generate", db.endpoint);
      model = field(box, "Modèle installé", db.model);
    }
  };
  provider.onchange = draw;
  draw();
  btn(
    f,
    "Enregistrer",
    () => {
      if (provider.value === "ollama") {
        try {
          if (new URL(url.value).protocol !== "https:" || !model.value.trim()) throw 0;
        } catch {
          return toast("URL HTTPS et nom du modèle requis");
        }
        db.endpoint = url.value.trim();
        db.model = model.value.trim();
      }
      if (provider.value === "claude") {
        const name = model.value.trim();
        if (!/^[a-z0-9.-]{3,80}$/.test(name)) return toast("Nom de modèle invalide");
        if (key.value.trim() && !Device.claudeKey(key.value.trim()))
          return toast("Clé non enregistrée");
        if (!Device.claudeReady()) return toast("Colle ta clé API Claude");
        db.claudeModel = name;
      }
      if (provider.value === "muse") {
        const name = model.value.trim();
        if (!/^[a-z0-9.-]{3,80}$/.test(name)) return toast("Nom de modèle invalide");
        if (key.value.trim() && !Device.museKey(key.value.trim()))
          return toast("Clé non enregistrée");
        if (!Device.museReady()) return toast("Colle ta clé API Meta");
        db.museModel = name;
      }
      db.ai = provider.value;
      finish();
      toast("Réglages enregistrés");
    },
    "primary",
  );
  btn(f, "Fermer", closeBox);
}
function modelResult(id, raw, error) {
  if (id !== token || !$("dialog").open) return;
  if (error) return toast(error);
  try {
    const a = JSON.parse(raw);
    if (!a || !["task", "buy", "note"].includes(a.action) || typeof a.title !== "string") throw 0;
    if (!["", "day", "weekdays", "week", "month"].includes(a.repeat || "")) a.repeat = "";
    preview(a, window.pendingContext);
  } catch {
    toast("Modèle indisponible ou réponse illisible. Le mode local reste disponible.");
  }
}
function preview(a, x) {
  const f = openBox("Vérifier la proposition");
  const action = select(
      f,
      "Action",
      ["Tâche", "Note", "Courses"],
      { task: "Tâche", buy: "Courses", note: "Note" }[a.action],
    ),
    title = field(f, "Texte", a.title),
    space = select(f, "Espace", SPACES, SPACES.includes(a.space) ? a.space : scope()),
    u = field(f, " Urgent", a.urgent === true, "checkbox"),
    i = field(f, " Important", a.important === true, "checkbox"),
    r = field(f, "Rappel pour la tâche", a.reminder || "", "datetime-local"),
    rp = choices(f, "Répéter", REPEATS, (a.repeat || "").split(":")[0]);
  btn(
    f,
    "Valider",
    () => {
      if (!title.value.trim()) return;
      if (action.value === "Courses") addGood(title.value, space.value);
      else if (action.value === "Note") newNote(space.value, title.value, "");
      else {
        if (r.value && new Date(r.value) <= new Date()) return toast("Choisis un rappel à venir");
        if (rp.value && !r.value) return toast("Choisis la date du premier rappel");
        const rule = repeatRule(rp.value, r.value);
        const v = x || { id: db.next++, kind: "task", fresh: true };
        Object.assign(v, {
          title: title.value,
          space: space.value,
          task: true,
          urgent: u.checked,
          important: i.checked,
          reminder: r.value,
          repeat: rule,
        });
        if (!x) db.items.push(v);
        Device.alarm(v.id, r.value ? new Date(r.value).getTime() : 0, v.title, rule);
      }
      finish();
      toast("Enregistré");
      if (a.attach) Device.pickDoc(space.value);
    },
    "primary",
  );
  btn(f, "Annuler", closeBox);
}
function configureMetrics(key) {
  const f = openBox(key + " · Saisie locale");
  const labels =
    key === "MT5"
      ? ["Solde et devise", "Clôturé du jour", "Résultat latent", "Positions ouvertes"]
      : ["Score sommeil", "Score énergie"];
  const fields = labels.map((l, i) => field(f, l, db.metrics[key]?.values[i] || ""));
  btn(
    f,
    "Enregistrer",
    () => {
      db.metrics[key] = { values: fields.map((i) => i.value), time: Date.now() };
      finish();
    },
    "primary",
  );
  btn(f, "Fermer", closeBox);
}
function home() {
  const grid = put($("root"), "div", "", "tiles");
  // Mails
  const fresh = activeItems().filter(
    (x) => x.kind === "mail" && x.fresh && (x.important || !x.promo),
  );
  const imp = fresh.filter((x) => x.important).length;
  tile(grid, {
    icon: "mail",
    color: "var(--orange)",
    theme: "mail",
    title: "Mails",
    value: accts.mail.length ? String(fresh.length) : "Relier",
    sub: accts.mail.length
      ? fresh.length
        ? imp
          ? imp + (imp > 1 ? " importants" : " important")
          : fresh.length > 1
            ? "nouveaux"
            : "nouveau"
        : "Rien de nouveau"
      : "Gmail, Outlook, Orange…",
    onclick: () => (accts.mail.length ? go("Mails") : mailWizard()),
  });
  // Agenda
  const events = JSON.parse(Device.agenda());
  const next = events && events.find(([, t]) => t > Date.now() - 1800000);
  tile(grid, {
    icon: "calendar",
    color: "var(--orange)",
    title: "Agenda",
    value: events === null ? "Autoriser" : next ? hour(next[1]) : "Libre",
    sub: events === null ? "Rendez-vous du téléphone" : next ? next[0] : "Rien dans les 24 h",
    onclick: () =>
      events === null
        ? Device.access("calendar")
        : $("agenda")?.scrollIntoView({ behavior: "smooth" }),
  });
  // Santé
  const h = healthData;
  const sleepScore = h?.scores?.sleep ?? -1;
  tile(grid, {
    icon: "heart",
    color: "var(--green)",
    theme: "health",
    title: "Santé",
    value: h
      ? sleepScore >= 0
        ? sleepScore + "/100"
        : (h.steps ?? 0).toLocaleString("fr-FR")
      : "Relier",
    sub: h
      ? sleepScore >= 0
        ? "Sommeil " + hm(h.sleep.asleep)
        : "pas aujourd’hui"
      : accts.health.available
        ? "Samsung Health"
        : "Saisie manuelle",
    onclick: () => (h ? $("sante")?.scrollIntoView({ behavior: "smooth" }) : healthConnect()),
  });
  // MT5 : solde du compte et positions en cours.
  const m = db.metrics.MT5;
  const s = mt5Tile(m);
  const t = tile(grid, {
    icon: "trend",
    color: "var(--blue)",
    theme: "mt5",
    title: realAccount() ? "MT5 réel · solde" : "MT5 · solde",
    value: s.value,
    sub: s.sub,
    onclick: () =>
      m || realAccount() ? $("mt5")?.scrollIntoView({ behavior: "smooth" }) : mt5Link(),
  });
  t.querySelector("small").className = s.tone;

  morningCard();
  const a = activeItems().filter((x) => x.fresh && (x.important || x.task || x.kind !== "mail"));
  const c = card("À traiter", "", "sparkle", "var(--violet)");
  if (!a.length) put(c, "p", "Aucune nouvelle priorité.", "muted");
  for (const x of a.slice(-5).reverse()) line(c, x, () => showItem(x));
  const actions = put(c, "div", "", "actions trio");
  ibtn(actions, "sparkle", "Assistant", () => assistant(), "primary");
  ibtn(actions, "mic", "Dicter", () => quick("voice"));
  ibtn(actions, "note", "Note", () => editNote(newNote()));
  agenda();
  const podcastCard = card("Podcasts et actualités", "", "headphones", "var(--green)");
  btn(podcastCard, "À la une · Français et anglais", () => shortShows());
  podcastShortcuts(podcastCard);
  healthCard();
  mt5Card();
  briefingCard();
  weatherCard();
}
function healthConnect() {
  if (!accts.health.available) {
    toast("Health Connect nécessite Android 14 : saisie manuelle");
    return configureMetrics("Samsung Health");
  }
  Device.healthAsk();
}
function healthCard() {
  const st = accts.health;
  const h = healthData;
  const c = card("Santé", "theme-health", "heart", "var(--green)");
  c.id = "sante";
  if (!st.available || !st.granted) {
    const manual = db.metrics["Samsung Health"];
    if (manual) {
      const g = put(c, "div", "", "stats");
      ["Sommeil", "Énergie"].forEach((l, i) => manual.values[i] && stat(g, l, manual.values[i]));
      put(c, "small", "Saisie manuelle · " + pretty(manual.time), "muted");
    }
    put(
      c,
      "p",
      st.available
        ? "Relie Samsung Health via Health Connect : sommeil, pas, cœur et activités arrivent tout seuls."
        : "Health Connect nécessite Android 14 ou ultérieur. Tu peux saisir tes scores à la main.",
    );
    const r = put(c, "div", "", "actions");
    if (st.available) ibtn(r, "link", "Connecter Samsung Health", healthConnect, "primary");
    btn(r, "Saisir à la main", () => configureMetrics("Samsung Health"), "text");
    return;
  }
  if (!h) {
    put(c, "p", "Lecture de Health Connect…", "muted");
    return;
  }
  const s = h.scores || {};
  const sm = db.metrics["Samsung Health"];
  if (sm?.day === localDay() && scoresText(sm.values))
    put(c, "small", "Samsung Health ce matin · " + scoresText(sm.values), "muted");
  const rings = put(c, "div", "", "rings");
  for (const [label, v, sub, color] of [
    ["Sommeil", s.sleep, s.sleepLabel, "var(--violet)"],
    ["Forme", s.form, s.formLabel, "var(--green)"],
  ]) {
    const g = put(rings, "div", "", "ring-item");
    ring(g, v ?? -1, color);
    const t = put(g, "div");
    put(t, "strong", label);
    put(t, "small", v >= 0 ? sub : "Pas assez de données");
  }
  const g = put(c, "div", "", "stats");
  if (h.sleep) {
    stat(
      g,
      "Sommeil",
      hm(h.sleep.asleep),
      h.sleep.stages ? "Profond " + hm(h.sleep.deep) + " · Paradoxal " + hm(h.sleep.rem) : "",
    );
  }
  const details = put(c, "details");
  put(details, "summary", "Détail du sommeil");
  const night = h.sleep || {};
  if (st.granted < st.total) btn(details, "Autoriser les mesures de la nuit", healthConnect);
  const stats = put(details, "div", "", "stats");
  const duration = (v) => (v == null ? "Indisponible" : hm(v));
  const measure = (v, unit, decimals = 0) =>
    v == null
      ? "Indisponible"
      : Number(v).toLocaleString("fr-FR", { maximumFractionDigits: decimals }) + " " + unit;
  stat(
    stats,
    "Horaires",
    night.start && night.end ? hour(night.start) + " – " + hour(night.end) : "Indisponible",
  );
  stat(stats, "Sommeil total", duration(night.asleep));
  for (const [label, key] of [
    ["Sommeil profond", "deep"],
    ["Sommeil paradoxal", "rem"],
    ["Éveil", "awake"],
  ])
    stat(stats, label, duration(night.stages ? night[key] : null));
  stat(stats, "Endormissement estimé", duration(night.latency));
  stat(stats, "FC moyenne", measure(night.hr, "bpm"));
  stat(stats, "VFC moyenne (RMSSD)", measure(night.hrv, "ms", 1));
  if (night.skinDelta != null)
    stat(stats, "Écart de température cutanée", measure(night.skinDelta, "°C", 1));
  if (night.skin != null || night.bodyTemp != null || night.skinDelta == null)
    stat(
      stats,
      night.skin != null ? "Température cutanée" : "Température",
      measure(night.skin ?? night.bodyTemp, "°C", 1),
    );
  if (h.steps !== undefined) {
    const st2 = stat(
      g,
      "Pas",
      h.steps.toLocaleString("fr-FR"),
      "objectif " + (h.stepGoal || 8000).toLocaleString("fr-FR"),
    );
    meter(st2, h.steps / (h.stepGoal || 8000), "var(--orange)");
  }
  if (h.rhr) {
    const base = h.rhrBaseline ? "habituel " + Math.round(h.rhrBaseline) : "";
    stat(
      g,
      h.rhrKind === "nuit" ? "Cœur (nuit)" : "Cœur au repos",
      Math.round(h.rhr) + " bpm",
      base,
    );
  }
  if (h.weight) stat(g, "Poids", String(h.weight).replace(".", ",") + " kg");
  if (h.spo2) stat(g, "SpO2", h.spo2 + " %");
  if (h.sleep?.stages) {
    const total = h.sleep.deep + h.sleep.rem + h.sleep.light + (h.sleep.other || 0) + h.sleep.awake;
    const bar = put(c, "div", "", "stages");
    for (const [k, color, label] of [
      ["deep", "#3b2bb8", "Profond"],
      ["light", "#8b7cff", "Léger"],
      ["rem", "#2fb4ff", "Paradoxal"],
      ["awake", "#f2a900", "Éveil"],
    ]) {
      const part = put(bar, "span");
      part.style.flex = String(h.sleep[k] || 0.0001);
      part.style.background = color;
      part.title = label + " " + hm(h.sleep[k]);
    }
    const legend = put(c, "div", "", "legend");
    for (const [label, color] of [
      ["Profond", "#3b2bb8"],
      ["Léger", "#8b7cff"],
      ["Paradoxal", "#2fb4ff"],
      ["Éveil", "#f2a900"],
    ]) {
      const l = put(legend, "span", label);
      l.style.setProperty("--c", color);
    }
    void total;
  }
  for (const [name, minutes, start] of h.workouts || []) {
    const r = put(c, "div", "", "workout");
    badge(r, "walk", "var(--orange)");
    put(r, "span", name + " · " + minutes + " min");
    put(r, "small", shortTime(start));
  }
  if (st.morning)
    put(
      c,
      "small",
      "Prochaine lecture du matin " + when(st.morning) + " (au réveil, sinon à 9 h)",
      "muted",
    );
  if (st.android >= 35 && st.background === false) {
    const w = put(c, "div", "", "warn wake-warn");
    put(
      w,
      "span",
      "Lecture en arrière-plan non autorisée : les scores du matin ne seront lus qu’à l’ouverture de Yellow.",
    );
    btn(w, "Autoriser", healthConnect, "text");
  }
  const foot = put(c, "small", healthAge(h), "muted");
  foot.id = "health-age";
  foot.classList.add("foot");
  if (h.missing?.length) {
    const r = put(c, "div", "", "actions");
    put(r, "small", "Non autorisé : " + h.missing.join(", "), "muted");
    btn(r, "Gérer", () => Device.healthSettings(), "text");
  }
}
// Tuile d’accueil MT5 : solde du compte, puis positions en cours (latent et nombre).
// Compte réel : bloc « compte » de /reel.json du tableau ClaudeV10 (RealRules.java), affiché en
// priorité sur la tuile, la carte MT5, le widget et le briefing.
function realAccount() {
  const r = accts.v10?.configured ? accts.v10.real : null;
  return r && Number.isFinite(r.bal) && r.t > 0 ? r : null;
}
function realPos(r) {
  return Number.isFinite(r.pos) ? r.pos : r.open ? 1 : 0;
}
function mt5Tile(m) {
  const q = realAccount();
  if (q) {
    const value = money(q.bal, q.cur),
      pos = realPos(q);
    if (q.alert) return { value, sub: "⚠ " + q.alert, tone: "neg" };
    if (!Number.isFinite(q.open))
      return Number.isFinite(q.week)
        ? { value, sub: "Semaine " + signed(q.week, q.cur), tone: q.week >= 0 ? "pos" : "neg" }
        : { value, sub: "Compte réel", tone: "" };
    if (!pos) return { value, sub: "Aucune position en cours", tone: "" };
    return {
      value,
      sub: "En cours " + signed(q.open, q.cur) + " · " + pos + " pos.",
      tone: q.open >= 0 ? "pos" : "neg",
    };
  }
  const r = m?.auto;
  if (!m) return { value: "Relier", sub: "Solde et positions", tone: "" };
  let bal, pos, open, openText;
  if (r) {
    bal = r.balText || (r.bal != null ? money(r.bal, r.cur) : r.eqText || "–");
    pos = r.pos || 0;
    open = r.open || 0;
    openText = r.openText || signed(open, r.cur);
  } else {
    const [b, , o, p] = m.values;
    const v = parseFloat(
      String(o || "")
        .replace(/[^\d.,-]/g, "")
        .replace(",", "."),
    );
    bal = b || "–";
    pos = Number(p) || (o ? 1 : 0);
    open = isNaN(v) ? 0 : v;
    openText = o || "";
  }
  if (!pos) return { value: bal, sub: "Aucune position en cours", tone: "" };
  return {
    value: bal,
    sub: "En cours " + openText + " · " + pos + " pos.",
    tone: open >= 0 ? "pos" : "neg",
  };
}
// Heartbeat de l’EA de plus de 10 minutes (seuil d’alerte du tableau ClaudeV10).
function hbLate(s) {
  const m = /il y a (\d+) (min|h|j)/.exec(s || "");
  return !!m && (m[2] !== "min" || +m[1] > 10);
}
// Détail repliable sous le résumé (choix retenu).
function mt5Details(c) {
  const t = btn(
    c,
    db.mt5Details ? "Masquer le détail" : "Voir le détail",
    () => {
      db.mt5Details = !db.mt5Details;
      save();
      render();
    },
    "text",
  );
  t.setAttribute("aria-expanded", String(!!db.mt5Details));
  return !!db.mt5Details;
}
// Heure serveur MT5 : UTC+3 pendant l’heure d’été américaine, UTC+2 sinon, comme le tableau
// ClaudeV10 (et Glance.serverOffset pour le widget).
function serverOffset(ms) {
  const y = new Date(ms).getUTCFullYear();
  const sunday = (month, n, h) => {
    const d = new Date(Date.UTC(y, month - 1, 1, h));
    return d.getTime() + (((7 - d.getUTCDay()) % 7) + 7 * (n - 1)) * 86400000;
  };
  return ms >= sunday(3, 2, 7) && ms < sunday(11, 1, 6) ? 3 : 2;
}
// Jour de bourse (aaaa-mm-jj, heure serveur) d’un instant en secondes.
function tradingDay(t) {
  const ms = t * 1000;
  return new Date(ms + serverOffset(ms) * 3600000).toISOString().slice(0, 10);
}
// Lundi (aaaa-mm-jj) de la semaine de bourse d’un instant en secondes.
function tradingWeek(t) {
  const d = new Date(tradingDay(t) + "T00:00:00Z");
  d.setUTCDate(d.getUTCDate() - ((d.getUTCDay() + 6) % 7));
  return d.toISOString().slice(0, 10);
}
const cents = (v) => Math.round(v * 100) / 100;
// Résultats clôturés du jour et de la semaine : total, panier et Claude V10 (undefined : inconnu).
// D’abord le compte entier affiché par le tableau ClaudeV10 (solde du compte suivi par le tableau :
// panier = « Hors V10 »), sinon le bilan YellowBrief reçu par ntfy, qui lit le compte entier
// (panier = compte − Claude V10) ou, si separate, le compte du panier seul (total = panier +
// Claude V10). Le PNL total du jour suit la même règle que Glance.total (widget).
function mt5Totals(v10, relay, separate) {
  const ok = (x, k) => !!x && Number.isFinite(x[k]) && x.t > 0;
  const out = { day: {}, week: {}, cur: v10 ? v10.cur || "$" : relay?.cur || "" };
  if (!v10) {
    if (ok(relay, "day")) out.day.total = relay.day;
    if (ok(relay, "week")) out.week.total = relay.week;
    return out;
  }
  const usd = ["USD", "$"].includes(relay?.cur);
  for (const [k, period, acct, rest] of [
    ["day", tradingDay, "acctDay", "basketDay"],
    ["week", tradingWeek, "acctWeek", "basketWeek"],
  ]) {
    if (!ok(v10, k)) continue;
    const o = out[k];
    o.v10 = v10[k];
    if (Number.isFinite(v10[acct])) {
      o.total = v10[acct];
      o.basket = Number.isFinite(v10[rest]) ? v10[rest] : cents(v10[acct] - v10[k]);
    } else if (usd && ok(relay, k) && period(relay.t) === period(v10.t)) {
      o.basket = separate ? relay[k] : cents(relay[k] - v10[k]);
      o.total = separate ? cents(relay[k] + v10[k]) : relay[k];
    }
  }
  return out;
}
// Solde total : les deux comptes si YellowBrief lit le compte du panier seul, sinon le bilan le
// plus récent du compte (comme Glance.balance).
function mt5Balance(v10, relay, separate) {
  const ok = (x) => !!x && Number.isFinite(x.bal) && x.t > 0;
  if (ok(v10) && ok(relay))
    return separate ? v10.bal + relay.bal : relay.t > v10.t ? relay.bal : v10.bal;
  return ok(v10) ? v10.bal : ok(relay) ? relay.bal : null;
}
// Récapitulatif : solde total, puis gains et pertes clôturés du jour et de la semaine (total,
// panier et Claude V10 si le tableau est relié).
function mt5Recap(c, v10, relay) {
  const t = mt5Totals(v10, relay, db.relayBasket);
  const bal = mt5Balance(v10, relay, db.relayBasket);
  const head = put(c, "div", "", "recap-bal");
  put(head, "small", "Solde total");
  put(head, "strong", bal == null ? "–" : money(bal, t.cur));
  const table = put(c, "table", "", "recap");
  const top = put(put(table, "thead"), "tr");
  put(top, "th", "PNL").scope = "col";
  put(top, "th", "Jour").scope = "col";
  put(top, "th", "Semaine").scope = "col";
  const body = put(table, "tbody");
  const rows = [["Total", "total"]];
  if (v10) rows.push(["Panier", "basket"], ["Claude V10", "v10"]);
  for (const [label, k] of rows) {
    const tr = put(body, "tr", "", k === "total" ? "total" : "");
    put(tr, "th", label).scope = "row";
    for (const p of ["day", "week"]) {
      const v = t[p][k];
      put(tr, "td", v == null ? "–" : signed(v, t.cur), v > 0 ? "pos" : v < 0 ? "neg" : "");
    }
  }
  if (!v10) return t;
  const hint = (text, action) => {
    const n = put(c, "div", "", "recap-hint");
    put(n, "small", text, "muted");
    if (action) btn(n, "Comment", action, "text");
  };
  // Le tableau suit le solde du compte : PNL total = solde − solde à minuit (heure serveur).
  if (t.day.total == null) {
    if (!v10.acctTracked)
      hint(
        "PNL total et panier : mets à jour le tableau ClaudeV10, il suivra le solde.",
        acctWizard,
      );
    else if (/^solde suivi depuis/.test(v10.acctNote || ""))
      hint("PNL total et panier dès minuit, heure serveur (" + v10.acctNote + ").");
    else hint("PNL total du jour inconnu : le tableau ne suivait pas le solde à minuit.");
  } else if (t.week.total == null && v10.acctTracked)
    hint("PNL total de la semaine dès lundi 0 h, heure serveur.");
  return t;
}
// Positions en cours (latent) et équité du compte.
function mt5Live(c, r) {
  const g = put(c, "div", "", "stats mt5-sum");
  const pos = r.pos || 0;
  const a = stat(
    g,
    "Positions en cours",
    pos > 0 ? r.openText || signed(r.open || 0, r.cur) : "Aucune",
    pos > 0 ? pos + (pos > 1 ? " positions ouvertes" : " position ouverte") : "",
  );
  if (pos > 0) a.querySelector("strong").className = (r.open || 0) >= 0 ? "pos" : "neg";
  const eq = r.eqText || (Number.isFinite(r.eq) ? money(r.eq, r.cur) : "");
  if (eq) stat(g, "Équité", eq);
}
const V10_LATE_MS = 20 * 60000;
// Relève du tableau demandée à la main (bouton « Relever »).
function mt5Retry() {
  lastMt5 = 0;
  mt5Syncing = false;
  mt5Now();
  toast("Relève du tableau…");
}
// Alertes : relève en échec, bilans trop anciens.
function mt5Warnings(c, v10, relay) {
  if (v10?.pause) put(c, "p", "Pause : " + v10.pause, "warn");
  if (v10 && hbLate(v10.hbAge))
    put(
      c,
      "p",
      "Heartbeat de l’EA " + v10.hbAge + " : vérifie que MetaTrader 5 tourne sur le VPS.",
      "warn",
    );
  if (v10 && accts.v10.error) put(c, "p", accts.v10.error, "warn");
  // Yellow relève le tableau chaque minute à l’écran : au-delà de 20 min, les chiffres affichés
  // sont anciens, on le dit et on propose de relever tout de suite.
  if (v10 && Date.now() - v10.t * 1000 > V10_LATE_MS) {
    const w = put(c, "div", "", "warn recap-hint late");
    const when = ago(v10.t * 1000).replace(/ (min|h|j)$/, "\u00a0$1");
    put(w, "span", "Chiffres du tableau relevés " + when + " : peut-être dépassés.");
    btn(w, "Relever", mt5Retry, "text");
  }
  if (accts.relay.paired && accts.relay.error)
    put(c, "p", "YellowBrief : " + accts.relay.error + ".", "warn");
  else if (relay && Date.now() - relay.t * 1000 > (v10 ? 45 * 60000 : 3 * 3600000))
    put(
      c,
      "p",
      "Aucun bilan YellowBrief depuis " +
        ago(relay.t * 1000).replace("il y a ", "") +
        " : vérifie que l’EA tourne sur MetaTrader 5.",
      "warn",
    );
}
// Compte réel en tête de la carte MT5 : solde, alerte d’arrêt, positions en cours, clôturé du
// jour et de la semaine, équité.
function realSection(c, r) {
  const box = put(c, "div", "", "real-account");
  const head = put(box, "div", "", "real-head");
  put(head, "strong", "Compte réel");
  put(head, "span", money(r.bal, r.cur), "real-bal");
  if (r.alert) put(box, "p", "⚠ Arrêt : " + r.alert, "warn");
  const g = put(box, "div", "", "stats");
  const pos = realPos(r);
  if (Number.isFinite(r.open))
    stat(g, "En cours", pos ? signed(r.open, r.cur) : "aucune", pos ? pos + " pos." : "");
  if (Number.isFinite(r.day)) stat(g, "Clôturé du jour", signed(r.day, r.cur));
  if (Number.isFinite(r.week)) stat(g, "Semaine", signed(r.week, r.cur));
  if (Number.isFinite(r.eq)) stat(g, "Équité", money(r.eq, r.cur));
  put(
    box,
    "small",
    (r.partial
      ? "Solde d’après les trades clos (/reel.json sans bloc « compte » : positions en cours inconnues) · "
      : "") +
      (r.server ? r.server + " · " : "") +
      "relevé " +
      ago(r.t * 1000),
    "muted",
  );
  if (accts.v10?.realError) put(box, "p", accts.v10.realError, "warn");
}
function v10Card(c, r) {
  const relay = accts.relay.report;
  mt5Recap(c, r, relay);
  mt5Live(c, r);
  mt5Warnings(c, r, relay);
  put(c, "small", mt5Age(), "muted").id = "mt5-age";
  if (!mt5Details(c)) return;
  if (r.pos > 0 && r.dayLiveText) put(c, "p", "Jour + latent : " + r.dayLiveText, "live");
  const g = put(c, "div", "", "stats");
  if (r.gainDay) stat(g, "Gain du jour", r.gainDay, r.gainWeek ? "semaine " + r.gainWeek : "");
  if (r.dd) stat(g, "Creux du jour", r.dd);
  if (r.balText) stat(g, "Solde ClaudeV10", r.balText);
  if (relay && Number.isFinite(relay.bal))
    stat(g, "Solde YellowBrief", money(relay.bal, relay.cur), "reçu " + ago(relay.t * 1000));
  put(
    c,
    "small",
    "ClaudeV10" +
      (r.broker ? " · " + r.broker : "") +
      (r.hbAge ? " · heartbeat " + r.hbAge : "") +
      " · relevé " +
      ago(r.t * 1000),
    "muted foot",
  );
}
// Raccourci de la carte MT5 : relance de Tailscale, seul chemin vers le tableau ClaudeV10.
let tsBusy = false,
  tsCheck = false;
function tailscaleChip(c) {
  const lost = /Tailscale|injoignable/.test(accts.v10?.error || "");
  const b = ibtn(
    c.querySelector("h2"),
    "refresh",
    "Tailscale",
    tailscaleRestart,
    "chip ts" + (tsBusy ? " spin" : "") + (lost ? " alert" : ""),
  );
  b.setAttribute("aria-label", "Relancer la connexion Tailscale");
  b.title = "Relancer la connexion Tailscale";
}
function tailscaleRestart() {
  if (tsBusy) return;
  let r = "";
  try {
    r = Device.tailscaleRestart?.() || "";
  } catch {}
  if (r === "absent") return toast("Tailscale n’est pas installé sur ce téléphone");
  if (r !== "ok") return toast("Relance de Tailscale impossible");
  tsBusy = true;
  toast("Relance de Tailscale…");
  render();
  // Déconnexion puis reconnexion (environ 3 s), puis nouvelle relève du tableau.
  setTimeout(() => {
    tsBusy = false;
    tsCheck = true;
    lastMt5 = 0;
    mt5Syncing = false;
    mt5Now();
    if (!$("dialog").open) render();
  }, 9000);
}
function mt5Card() {
  const m = db.metrics.MT5;
  const c = card("MetaTrader 5", "theme-mt5", "trend", "var(--blue)");
  c.id = "mt5";
  if (accts.v10?.configured) tailscaleChip(c);
  const r = m?.auto;
  const q = realAccount();
  if (q) realSection(c, q);
  else if (accts.v10?.realError) put(c, "p", accts.v10.realError, "warn");
  if (r && r.src === "v10") {
    if (q) put(c, "h3", "Claude V10" + (r.broker ? " · " + r.broker : ""), "real-sub");
    return v10Card(c, r);
  }
  if (q) return;
  if (r) {
    mt5Recap(c, null, r);
    mt5Live(c, r);
    mt5Warnings(c, null, r);
    put(c, "small", mt5Age(), "muted").id = "mt5-age";
    if (!mt5Details(c)) return;
    const g = put(c, "div", "", "stats");
    stat(g, "Latent", signed(r.open, r.cur));
    stat(g, "Positions", String(r.pos));
    put(c, "small", (r.broker ? r.broker + " · " : "") + "reçu " + ago(r.t * 1000), "muted foot");
    return;
  }
  if (m) {
    const g = put(c, "div", "", "stats");
    ["Solde", "Clôturé", "Latent", "Positions"].forEach(
      (l, i) => m.values[i] && stat(g, l, m.values[i]),
    );
    put(c, "small", "Saisie manuelle · " + pretty(m.time), "muted foot");
  } else
    put(
      c,
      "p",
      "Reçois automatiquement le résultat du jour, la semaine et les positions ouvertes depuis ton tableau ClaudeV10.",
    );
  if (accts.v10.error) put(c, "p", accts.v10.error, "warn");
  const a = put(c, "div", "", "actions");
  ibtn(a, "link", "Relier MT5", mt5Link, "primary");
  btn(a, "Saisir à la main", () => configureMetrics("MT5"), "text");
}
function briefingInfo() {
  try {
    return JSON.parse(Device.briefingInfo() || "{}");
  } catch {
    return {};
  }
}
// « 07:05 » → « 7 h 05 », « 07:00 » → « 7 h ».
const hh = (time) =>
  time
    .replace(/^0(\d)/, "$1")
    .replace(":", " h ")
    .replace(/ h 00$/, " h");
// « demain à 6 h 30 », « lundi à 7 h » : moment d’un réveil ou d’un envoi proche.
function when(t) {
  const d = new Date(t),
    today = new Date();
  const days = Math.round(
    (new Date(d.getFullYear(), d.getMonth(), d.getDate()) -
      new Date(today.getFullYear(), today.getMonth(), today.getDate())) /
      86400000,
  );
  const at = hh(hour(t));
  if (days === 0) return "aujourd’hui à " + at;
  if (days === 1) return "demain à " + at;
  return d.toLocaleDateString("fr-FR", { weekday: "long" }) + " à " + at;
}
function briefingCard(p) {
  const c = p || card("Briefing du matin", "theme-wake", "bell", "var(--accent-ink)");
  const info = briefingInfo();
  const time = info.time ?? Device.briefingTime();
  if (!time)
    put(
      c,
      "p",
      "Reçois chaque matin une notification avec ta journée : météo, rendez-vous, mails, priorités, MT5 et santé.",
    );
  else {
    put(
      c,
      "p",
      info.alarm
        ? "Au réveil Yellow : " + when(info.alarm) + "."
        : "Au réveil Yellow. Aucun réveil Yellow programmé : envoi à " + hh(time) + ".",
    );
    put(
      c,
      "small",
      "Mails, MT5 et santé sont relevés 20 minutes avant." +
        (info.next ? " Prochain briefing " + when(info.next) + "." : ""),
      "muted",
    );
  }
  const a = put(c, "div", "", "actions");
  btn(a, time ? "Modifier" : "Activer", briefingSettings, time ? "" : "primary");
  if (!p) btn(a, "Podcasts", () => go("Réveil"));
  if (time)
    btn(a, "Voir maintenant", () => {
      sendSnapshot();
      Device.briefingNow();
      toast("Briefing envoyé dans les notifications");
    });
}
function briefingSettings() {
  const info = briefingInfo();
  const current = info.time ?? Device.briefingTime();
  const f = openBox("Briefing du matin");
  put(
    f,
    "p",
    "Le briefing part quand ton réveil Yellow du matin sonne" +
      (info.alarm ? " (" + when(info.alarm) + ")" : "") +
      ". Yellow relève mails, MT5 et santé 20 minutes avant pour qu’il soit à jour.",
    "muted",
  );
  const time = field(f, "Heure s’il n’y a pas de réveil Yellow", current || "07:30", "time");
  put(
    f,
    "small",
    "Android peut décaler légèrement l’envoi de secours pour économiser la batterie.",
    "muted",
  );
  const a = put(f, "div", "", "actions");
  btn(
    a,
    "Enregistrer",
    () => {
      const [h, m] = time.value.split(":").map(Number);
      if (!(h >= 0 && h < 24)) return time.focus();
      sendSnapshot();
      Device.briefingSet(h, m || 0, true);
      finish();
      toast("Briefing programmé au réveil Yellow");
    },
    "primary",
  );
  if (current)
    btn(a, "Désactiver", () => {
      Device.briefingSet(-1, 0, false);
      finish();
    });
  btn(a, "Fermer", closeBox, "text");
}
// Jours au format d’Android (1 = dimanche … 7 = samedi), affichés du lundi au dimanche.
const WEEK = [
  [2, "L", "lundi"],
  [3, "M", "mardi"],
  [4, "M", "mercredi"],
  [5, "J", "jeudi"],
  [6, "V", "vendredi"],
  [7, "S", "samedi"],
  [1, "D", "dimanche"],
];
function alarmPage() {
  wakeCard();
  newsCard();
  weatherCard();
  routineCard();
  briefingCard(card("Briefing au réveil", "", "bell", "var(--accent-ink)"));
}
// Réveil Yellow : il sonne lui-même et, quand on l’arrête, lance les actualités choisies (dernier
// épisode d’un podcast, ou une radio en direct). Réglage tenu par Android (Radio.java).
const NEWS_IDEAS = [
  ["Europe 1", "Europe 1 journal"],
  ["France Inter", "France Inter journal"],
  ["franceinfo", "franceinfo journal"],
  ["RTL", "RTL journal"],
];
let newsToken = "",
  newsPending = null,
  wakeDraft = null;
const pad2 = (n) => String(n).padStart(2, "0");
function wakeInfo() {
  try {
    return JSON.parse(Device.wake() || "{}");
  } catch {
    return {};
  }
}
// Actualités à l’arrêt du réveil Yellow : la source (journal d’Europe 1 par défaut).
function newsCard() {
  const w = wakeInfo();
  const c = card("Actualités à l’arrêt du réveil", "", "headphones", "var(--green)");
  c.id = "news";
  const n = put(c, "div", "", "wake-news");
  badge(n, "headphones", "var(--green)");
  const t = put(n, "span", "", "grow");
  put(t, "strong", w.feedName || "Journal d’Europe 1");
  put(t, "small", "Le dernier épisode est lu dès l’arrêt du réveil", "muted");
  round(
    n,
    "play",
    "Écouter maintenant",
    () => toast(Device.newsPlay("", "") || "Lecture du dernier épisode…"),
    "play",
  );
  const a = put(c, "div", "", "actions");
  btn(a, "Changer d’émission", () => newsForm("card"));
  btn(a, "Arrêter la lecture", () => Device.newsStop(), "text");
}
// Réveils Yellow : plusieurs (semaine, week-end…), chacun avec ses jours, ses actualités et sa
// durée de répétition. Android ne programme que le plus proche (Radio.java).
const SNOOZES = [5, 9, 10, 15, 20, 30];
function wakeCard() {
  const w = wakeInfo();
  const list = w.alarms || [];
  const c = card("Réveils Yellow", "hero", "alarm", "var(--orange)");
  c.id = "wake";
  // Prochaine sonnerie (répétition en cours comprise).
  const next = w.snooze > Date.now() && (!w.next || w.snooze < w.next) ? w.snooze : w.next;
  const k = put(c, "div", "", "kpi");
  put(k, "small", "Prochain réveil");
  put(k, "strong", next ? hh(hour(next)) : "Aucun");
  if (next) put(c, "p", when(next)[0].toUpperCase() + when(next).slice(1), "muted");
  if (!list.length) {
    put(
      c,
      "p",
      "Yellow sonne lui-même, envoie le briefing du matin et, quand tu l’arrêtes, lance les actualités du jour : le journal d’Europe 1, de France Inter…",
    );
    const a = put(c, "div", "", "actions");
    ibtn(a, "plus", "Programmer le réveil Yellow", () => wakeForm(null, w), "primary");
    return;
  }
  for (const x of list) {
    const r = put(c, "div", "", "wake-row");
    const time = hh(pad2(x.hour) + ":" + pad2(x.minute));
    const b = btn(r, "", () => wakeForm(x, w), "wake-main");
    b.setAttribute("aria-label", "Modifier le réveil de " + time);
    const top = put(b, "span", "", "wake-head");
    put(top, "strong", time, "wake-time" + (x.on ? "" : " off"));
    if (x.label) put(top, "span", x.label, "wake-label");
    put(
      b,
      "small",
      (x.days.length ? daysText(x.days) : "Une seule fois") +
        (!x.on ? " · désactivé" : x.next ? " · " + when(x.next) : ""),
      "muted",
    );
    put(
      b,
      "small",
      (x.news ? "À l’arrêt : " + (w.feedName || "Journal d’Europe 1") : "Sans actualités") +
        " · répéter " +
        x.snoozeMin +
        " min",
      "wake-then muted",
    );
    const sw = btn(
      r,
      "",
      () => {
        const error = Device.wakeSet(JSON.stringify({ ...x, on: !x.on }));
        toast(
          error || (x.on ? "Réveil de " + time + " désactivé" : "Réveil de " + time + " activé"),
        );
        render();
      },
      "switch" + (x.on ? " on" : ""),
    );
    sw.setAttribute("role", "switch");
    sw.setAttribute("aria-checked", String(!!x.on));
    sw.setAttribute("aria-label", "Réveil de " + time + " activé");
    // Sonnerie ignorée depuis l'annonce 30 min avant (réveil répété) : on peut la rétablir.
    if (x.on && x.skipped > Date.now()) {
      const s = put(c, "div", "", "wake-skip");
      put(s, "small", "Sonnerie " + whenShort(x.skipped) + " ignorée", "muted");
      btn(
        s,
        "Rétablir",
        () => {
          Device.wakeUnskip(x.id);
          toast("Réveil " + when(x.skipped) + " rétabli");
          render();
        },
        "text",
      );
    }
  }
  if (w.snooze > Date.now()) put(c, "p", "Réveil répété à " + hh(hour(w.snooze)) + ".", "live");
  if (w.notifications === false)
    wakeWarn(
      c,
      "Notifications de Yellow bloquées : l’écran du réveil ne peut pas s’afficher.",
      "notifications",
    );
  if (w.exact === false)
    wakeWarn(c, "Réveils à l’heure exacte refusés : le réveil Yellow ne peut pas sonner.", "exact");
  if (w.fullScreen === false)
    wakeWarn(
      c,
      "Écran du réveil en plein écran refusé : il sonnera avec une simple notification.",
      "fullScreen",
    );
  const a = put(c, "div", "", "actions");
  if (list.length < 12) ibtn(a, "plus", "Ajouter un réveil", () => wakeForm(null, w));
  btn(a, "Essayer", () => Device.wakeTest(w.nextId || list[0].id));
  put(
    c,
    "small",
    "Ils sonnent même si Yellow est fermé ou le téléphone en veille. 30 min avant, une notification permet d’ignorer le réveil ou d’écouter tout de suite les actualités." +
      (w.battery ? "" : " Pour plus de sûreté : réglages de Yellow → Batterie → Non restreinte."),
    "muted foot",
  );
  if (!w.battery) btn(c, "Réglages de la batterie", () => Device.wakeAccess("battery"), "text");
}
// « de lundi 6 h 30 », « de demain 6 h 30 » (sonnerie ignorée).
function whenShort(t) {
  return "de " + when(t).replace(" à ", " ");
}
function wakeWarn(c, text, kind) {
  const p = put(c, "div", "", "warn wake-warn");
  put(p, "span", text);
  btn(p, "Autoriser", () => Device.wakeAccess(kind), "text");
}
// x : réveil à modifier, null pour en ajouter un. Un nouveau réveil après celui de la semaine
// propose le week-end à 9 h.
function wakeForm(x = null, w = wakeInfo()) {
  const list = w.alarms || [];
  const used = new Set(list.flatMap((a) => a.days || []));
  const weekend = !x && list.length > 0 && used.has(2) && !used.has(7) && !used.has(1);
  wakeDraft = {
    id: x ? x.id : 0,
    fresh: !x,
    on: true,
    hour: x ? x.hour : weekend ? 9 : 7,
    minute: x ? x.minute : 0,
    days: x ? [...(x.days || [])] : weekend ? [7, 1] : [2, 3, 4, 5, 6],
    news: x ? !!x.news : true,
    snoozeMin: x ? x.snoozeMin || 9 : 9,
    label: x ? x.label || "" : weekend ? "Week-end" : list.length ? "" : "Semaine",
    feedName: w.feedName || "Journal d’Europe 1",
  };
  wakeFormShow();
}
function wakeFormShow() {
  const d = wakeDraft;
  const f = openBox(d.fresh ? "Nouveau réveil Yellow" : "Réveil Yellow", true);
  const time = field(f, "Heure", pad2(d.hour) + ":" + pad2(d.minute), "time");
  const readTime = () => {
    const [h, m] = time.value.split(":").map(Number);
    if (!(h >= 0 && h < 24)) return false;
    d.hour = h;
    d.minute = m || 0;
    return true;
  };
  time.onchange = readTime;
  const label = field(f, "Nom (facultatif)", d.label);
  label.placeholder = "Semaine, Week-end, Sport…";
  label.maxLength = 40;
  label.oninput = () => (d.label = label.value);
  put(f, "p", "Jours", "muted");
  dayPicker(
    f,
    d.days,
    [
      ["En semaine", [2, 3, 4, 5, 6]],
      ["Week-end", [7, 1]],
      ["Tous les jours", [1, 2, 3, 4, 5, 6, 7]],
      ["Une seule fois", []],
    ],
    (s) => (d.days = [...s]),
  );
  const pause = choices(
    f,
    "Répéter le réveil après",
    [...new Set([...SNOOZES, d.snoozeMin])]
      .sort((a, b) => a - b)
      .map((m) => [String(m), m + " minutes"]),
    String(d.snoozeMin),
  );
  pause.onchange = () => (d.snoozeMin = Number(pause.value));
  const news = field(f, " Lancer les actualités quand j’arrête le réveil", d.news, "checkbox");
  news.onchange = () => (d.news = news.checked);
  const src = btn(
    put(f, "div", "", "options"),
    "",
    () => {
      readTime();
      newsForm("wake");
    },
    "option news-source",
  );
  badge(src, "headphones", "var(--green)");
  const st = put(src, "span", "", "grow");
  put(st, "strong", d.feedName);
  put(st, "small", "Son dernier épisode est lu à l’arrêt du réveil · Changer");
  const a = put(f, "div", "", "actions");
  btn(
    a,
    "Enregistrer",
    () => {
      if (!readTime()) return time.focus();
      const o = {
        on: true,
        hour: d.hour,
        minute: d.minute,
        days: d.days,
        news: d.news,
        snoozeMin: d.snoozeMin,
        label: d.label.trim(),
      };
      if (d.id) o.id = d.id;
      const error = Device.wakeSet(JSON.stringify(o));
      if (error) return toast(error);
      finish();
      const saved = (wakeInfo().alarms || []).find(
        (x) => (d.id ? x.id === d.id : x.hour === d.hour && x.minute === d.minute) && x.next,
      );
      toast(saved ? "Réveil Yellow " + when(saved.next) : "Réveil Yellow enregistré");
    },
    "primary",
  );
  if (!d.fresh)
    btn(a, "Supprimer", () => {
      if (!confirm("Supprimer ce réveil Yellow ?")) return;
      Device.wakeRemove(d.id);
      finish();
    });
  btn(a, "Annuler", closeBox, "text");
  put(
    f,
    "small",
    "Il sonne avec la sonnerie d’alarme du téléphone ; « Répéter » le relance après la durée " +
      "choisie. Le briefing « au réveil » part à son heure.",
    "muted",
  );
}
let newsBack = "card";
// back : "wake" (retour au réglage du réveil Yellow) ou "card" (fermeture du volet).
function newsForm(back = newsBack) {
  newsBack = back;
  const f = openBox("Actualités du réveil", true);
  put(f, "p", "Cherche l’émission par son nom : Yellow lira son dernier épisode.", "muted");
  const chips = put(f, "div", "", "chips");
  const q = field(f, "Émission", "");
  q.placeholder = "Europe 1 journal, France Inter…";
  q.enterKeyHint = "search";
  q.autocomplete = "off";
  const list = put(f, "div", "", "options news-found");
  const search = () => {
    const v = q.value.trim();
    if (v.length < 2) return q.focus();
    newsToken = "s" + Date.now();
    list.replaceChildren();
    put(list, "p", "Recherche…", "muted");
    Device.newsSearch(v, newsToken);
  };
  for (const [label, term] of NEWS_IDEAS)
    btn(
      chips,
      label,
      () => {
        q.value = term;
        search();
      },
      "chip",
    );
  q.onkeydown = (e) => {
    if (e.key === "Enter") {
      e.preventDefault();
      search();
    }
  };
  const a = put(f, "div", "", "actions");
  btn(a, "Rechercher", search, "primary");
  btn(a, newsBack === "wake" ? "Retour" : "Fermer", newsDone, "text");
  put(
    f,
    "p",
    "Ou colle le lien du flux (RSS), d’Apple Podcasts ou d’une radio en direct.",
    "muted",
  );
  const link = pasteField(f, "Lien", "", "url");
  link.placeholder = "https://…";
  btn(put(f, "div", "", "actions"), "Utiliser ce lien", () => {
    const u = firstLink(link.value) || link.value.trim();
    if (!/^https?:\/\/\S+$/.test(u)) {
      toast("Colle un lien qui commence par https://");
      return link.focus();
    }
    newsPick(u, "");
  });
  if (wakeInfo().custom)
    btn(
      f,
      "Revenir au journal d’Europe 1",
      () => {
        Device.newsSet("", "");
        if (wakeDraft) wakeDraft.feedName = "Journal d’Europe 1";
        toast("Actualités : journal d’Europe 1");
        newsDone();
      },
      "text",
    );
  put(
    f,
    "small",
    "La recherche passe par l’annuaire Apple Podcasts : seul le nom cherché est envoyé.",
    "muted",
  );
}
function newsDone() {
  if (newsBack === "wake" && wakeDraft) wakeFormShow();
  else {
    closeBox();
    render();
  }
}
function newsFound(t, json, error) {
  const list = $("form").querySelector(".news-found");
  if (t !== newsToken || !$("dialog").open || !list) return;
  list.replaceChildren();
  if (error) return put(list, "p", error, "muted");
  const found = JSON.parse(json);
  if (!found.length) return put(list, "p", "Aucune émission trouvée.", "muted");
  for (const p of found) {
    const o = btn(list, "", () => newsPick(p.feed, p.name), "option");
    badge(o, "headphones", "var(--green)");
    const tx = put(o, "span", "", "grow");
    put(tx, "strong", p.name);
    if (p.author) put(tx, "small", p.author);
  }
}
function newsPick(url, name) {
  newsToken = "c" + Date.now();
  newsPending = { url, name };
  const f = openBox("Actualités du réveil", true);
  put(f, "p", "Lecture du flux" + (name ? " de « " + name + " »" : "") + "…", "muted");
  Device.newsCheck(url, newsToken);
}
function newsChecked(t, json) {
  if (t !== newsToken || !$("dialog").open) return;
  let r;
  try {
    r = JSON.parse(json);
  } catch {
    r = { error: "Lecture impossible" };
  }
  const f = openBox("Actualités du réveil", true);
  const a = () => put(f, "div", "", "actions");
  if (r.error) {
    put(f, "p", r.error, "warn");
    const b = a();
    btn(b, "Chercher une autre émission", () => newsForm(), "primary");
    btn(b, "Retour", newsDone, "text");
    return;
  }
  const name = newsPending?.name || r.name || "Radio en direct";
  const o = put(f, "div", "", "option news-pick");
  badge(o, "headphones", "var(--green)");
  const tx = put(o, "span", "", "grow");
  put(tx, "strong", name);
  put(
    tx,
    "small",
    r.live
      ? "Radio en direct"
      : "Dernier épisode : " +
          (r.episode || "sans titre") +
          (r.date
            ? " · " +
              new Date(r.date).toLocaleDateString("fr-FR", {
                weekday: "long",
                day: "numeric",
                month: "long",
              }) +
              " à " +
              hh(hour(r.date))
            : ""),
  );
  if (r.date && Date.now() - r.date > 3 * 86400000)
    put(
      f,
      "p",
      "Cette émission n’a pas publié depuis plusieurs jours : choisis plutôt un journal quotidien.",
      "warn",
    );
  const b = a();
  btn(
    b,
    "Choisir",
    () => {
      const error = Device.newsSet(r.feed, name);
      if (error) return toast(error);
      if (wakeDraft) Object.assign(wakeDraft, { feedName: name, news: true });
      toast("Actualités choisies : " + name);
      newsDone();
    },
    "primary",
  );
  btn(b, "Écouter", () => toast(Device.newsPlay(r.feed, name) || "Lecture du dernier épisode…"));
  btn(b, "Autre émission", () => newsForm(), "text");
}
// Météo (Open-Meteo, relevée par Android) : la ville choisie, aujourd’hui et 1 ou 2 semaines.
const WMO = {
  0: ["Ciel dégagé", "☀️"],
  1: ["Plutôt ensoleillé", "🌤️"],
  2: ["Éclaircies", "⛅"],
  3: ["Couvert", "☁️"],
  45: ["Brouillard", "🌫️"],
  48: ["Brouillard givrant", "🌫️"],
  51: ["Bruine", "🌦️"],
  53: ["Bruine", "🌦️"],
  55: ["Bruine", "🌦️"],
  56: ["Pluie verglaçante", "🌧️"],
  57: ["Pluie verglaçante", "🌧️"],
  61: ["Pluie faible", "🌦️"],
  63: ["Pluie", "🌧️"],
  65: ["Forte pluie", "🌧️"],
  66: ["Pluie verglaçante", "🌧️"],
  67: ["Pluie verglaçante", "🌧️"],
  71: ["Neige faible", "🌨️"],
  73: ["Neige", "🌨️"],
  75: ["Forte neige", "🌨️"],
  77: ["Grains de neige", "🌨️"],
  80: ["Averses", "🌦️"],
  81: ["Averses", "🌦️"],
  82: ["Fortes averses", "🌧️"],
  85: ["Averses de neige", "🌨️"],
  86: ["Averses de neige", "🌨️"],
  95: ["Orage", "⛈️"],
  96: ["Orage et grêle", "⛈️"],
  99: ["Orage et grêle", "⛈️"],
};
function wmo(code, night = false) {
  const [label, emoji] = WMO[code] || ["Temps variable", "🌡️"];
  return [label, night && code <= 1 ? "🌙" : emoji];
}
const deg = (t) => (t == null || isNaN(t) ? "–" : Math.round(t) + "°");
const isoDay = (d) =>
  d.getFullYear() +
  "-" +
  String(d.getMonth() + 1).padStart(2, "0") +
  "-" +
  String(d.getDate()).padStart(2, "0");
let meteo = {},
  meteoToken = "",
  meteoManual = false,
  meteoAsked = 0;
function meteoLoad() {
  try {
    meteo = JSON.parse(Device.weather()) || {};
  } catch (e) {
    meteo = {};
  }
  return meteo;
}
// Météo de la position actuelle (demande l’autorisation de position la première fois).
function meteoLocate(manual) {
  meteoToken = "l" + Date.now();
  meteoManual = manual;
  meteoAsked = Date.now();
  Device.weatherLocate(meteoToken);
  if (manual) toast("Localisation…");
}
function meteoRefresh(manual) {
  meteoToken = "r" + Date.now();
  meteoManual = manual;
  meteoAsked = Date.now();
  Device.weatherRefresh(meteoToken);
  if (manual) toast("Relève de la météo…");
}
// Jours des prévisions, à partir d’aujourd’hui.
function meteoDays(d) {
  const x = d.daily,
    today = isoDay(new Date());
  return (x.time || [])
    .map((t, i) => ({
      t,
      code: x.weather_code?.[i],
      max: x.temperature_2m_max?.[i],
      min: x.temperature_2m_min?.[i],
      rain: x.precipitation_probability_max?.[i],
      mm: x.precipitation_sum?.[i],
      wind: x.wind_speed_10m_max?.[i],
      rise: x.sunrise?.[i],
      set: x.sunset?.[i],
    }))
    .filter((x) => x.t >= today);
}
function dayName(t, i) {
  if (i === 0) return "Aujourd’hui";
  if (i === 1) return "Demain";
  const d = new Date(t + "T12:00");
  return d.toLocaleDateString("fr-FR", { weekday: "short", day: "numeric" });
}
function weatherCard() {
  const w = meteoLoad();
  const c = card(w.place ? "Météo · " + w.place.name : "Météo du jour", "", "sun", "var(--orange)");
  c.id = "meteo";
  const gps = w.place?.mode === "gps";
  // Par défaut, la météo suit la position actuelle : autorisation demandée une seule fois.
  if (!db.locAsked && !gps) {
    db.locAsked = true;
    save();
    meteoLocate(false);
  }
  if (!w.place) {
    put(
      c,
      "p",
      "Météo du jour et prévisions sur une ou deux semaines, là où tu es ou dans la ville de ton choix. Elle apparaît aussi dans le briefing du réveil.",
    );
    const a = put(c, "div", "", "actions");
    ibtn(a, "pin", "Utiliser ma position", () => meteoLocate(true), "primary");
    btn(a, "Choisir une ville", weatherForm);
    return;
  }
  // Position de plus de 3 heures (Yellow ouvert) ou prévisions de plus d’une heure : nouvelle
  // relève, au plus une demande par minute.
  if (Date.now() - meteoAsked > 60000) {
    if (gps && Device.locationAllowed() && Date.now() - (w.place.located || 0) > 3 * 3600000)
      meteoLocate(false);
    else if (Date.now() - (w.t || 0) > 3600000) meteoRefresh(false);
  }
  const days = w.data?.daily ? meteoDays(w.data) : [];
  if (!days.length) {
    put(c, "p", w.error || "Relève des prévisions en cours…", "muted");
  } else {
    const t0 = days[0],
      cur = w.data.current;
    const fresh = cur && Date.now() - (w.t || 0) < 3 * 3600000;
    const [label, emoji] = wmo(fresh ? cur.weather_code : t0.code, fresh && cur.is_day === 0);
    const now = put(c, "div", "", "wx-now");
    put(now, "span", emoji, "wx-emoji");
    const n = put(now, "div", "", "grow");
    put(n, "strong", fresh ? deg(cur.temperature_2m) : deg(t0.max), "wx-temp");
    put(n, "span", label);
    if (fresh)
      put(
        n,
        "small",
        "Ressenti " +
          deg(cur.apparent_temperature) +
          " · vent " +
          Math.round(cur.wind_speed_10m) +
          " km/h",
        "muted",
      );
    const g = put(c, "div", "", "stats wx-stats");
    stat(g, "Aujourd’hui", deg(t0.min) + " / " + deg(t0.max), wmo(t0.code)[0]);
    stat(
      g,
      "Pluie",
      t0.rain == null ? "–" : t0.rain + " %",
      t0.mm ? String(t0.mm).replace(".", ",") + " mm" : "Sec",
    );
    if (t0.rise && t0.set)
      stat(g, "Soleil", t0.rise.slice(11, 16) + " – " + t0.set.slice(11, 16), "Lever – coucher");
    if (t0.wind != null) stat(g, "Vent max", Math.round(t0.wind) + " km/h");
    // Heure par heure (toutes les 3 heures, sur 24 heures)
    const h = w.data.hourly;
    if (h?.time) {
      const from = Date.now() - 3600000;
      const hours = h.time
        .map((t, i) => [t, i])
        .filter(([t]) => new Date(t).getTime() >= from)
        .filter((x, k) => k % 3 === 0)
        .slice(0, 8);
      if (hours.length > 1) {
        const strip = put(c, "div", "", "wx-hours");
        for (const [t, i] of hours) {
          const s = put(strip, "div", "", "wx-hour");
          put(s, "small", t.slice(11, 13) + " h", "muted");
          const hr = Number(t.slice(11, 13));
          put(s, "span", wmo(h.weather_code?.[i], hr < 7 || hr >= 19)[1], "wx-icon");
          put(s, "strong", deg(h.temperature_2m?.[i]));
          const p = h.precipitation_probability?.[i];
          put(s, "small", p >= 20 ? p + " %" : "", "wx-rain");
        }
      }
    }
    // 1 ou 2 semaines
    const seg = put(c, "div", "", "segmented wx-seg");
    for (const [n, l] of [
      [7, "1 semaine"],
      [14, "2 semaines"],
    ])
      btn(
        seg,
        l,
        () => {
          db.meteoDays = n;
          save();
          render();
        },
        db.meteoDays === n ? "active" : "",
      );
    const shown = days.slice(0, db.meteoDays === 14 ? 14 : 7);
    const lo = Math.min(...shown.map((x) => x.min)),
      hi = Math.max(...shown.map((x) => x.max)),
      span = hi - lo || 1;
    const list = put(c, "div", "", "wx-days");
    shown.forEach((x, i) => {
      const r = put(list, "div", "", "wx-day");
      const name = put(r, "div", "", "wx-name");
      put(name, "strong", dayName(x.t, i));
      put(name, "small", wmo(x.code)[0], "muted");
      put(r, "span", wmo(x.code)[1], "wx-icon");
      put(r, "small", x.rain >= 20 ? x.rain + " %" : "", "wx-rain");
      put(r, "span", deg(x.min), "wx-min");
      const bar = put(r, "span", "", "wx-bar");
      const fill = put(bar, "span");
      fill.style.left = ((x.min - lo) / span) * 100 + "%";
      fill.style.width = Math.max(4, ((x.max - x.min) / span) * 100) + "%";
      put(r, "span", deg(x.max), "wx-max");
    });
  }
  put(
    c,
    "small",
    (gps ? "Position actuelle (à 1 km près). " : "") +
      (w.t ? "Prévisions Open-Meteo, relevées " + ago(w.t) + "." : "Prévisions Open-Meteo.") +
      (w.error && days.length ? " " + w.error + "." : ""),
    "muted foot",
  );
  const a = put(c, "div", "", "actions");
  ibtn(a, "refresh", "Actualiser", () => (gps ? meteoLocate(true) : meteoRefresh(true)));
  ibtn(a, "pin", "Changer de lieu", weatherForm);
}
function weatherForm() {
  const f = openBox("Ville de la météo");
  const favorites = (db.weatherFavorites ||= []);
  const favs = put(f, "div", "", "options");
  put(favs, "strong", "Villes préférées");
  const same = (a, b) => Math.abs(a.lat - b.lat) < 0.001 && Math.abs(a.lon - b.lon) < 0.001;
  if (meteo.place && meteo.place.mode !== "gps" && !favorites.some((p) => same(p, meteo.place)))
    btn(favs, "Ajouter " + meteo.place.name + " aux préférées", () => {
      favorites.push({ ...meteo.place });
      save();
      weatherForm();
    });
  for (const place of favorites) {
    const r = row(favs);
    btn(r, place.name, () => useWeatherCity(place));
    round(r, "trash", "Retirer " + place.name, () => {
      db.weatherFavorites = favorites.filter((p) => p !== place);
      save();
      weatherForm();
    });
  }
  const here = btn(
    put(f, "div", "", "options"),
    "",
    () => {
      const box = openBox("Ville de la météo", true);
      put(box, "p", "Localisation et relève des prévisions…", "muted");
      meteoLocate(true);
    },
    "option",
  );
  badge(here, "pin", "var(--blue)");
  const ht = put(here, "span", "", "grow");
  put(ht, "strong", "Ma position actuelle");
  put(
    ht,
    "small",
    "La météo suit le téléphone (à 1 km près) : au réveil Yellow et à l’ouverture de l’appli.",
  );
  put(f, "p", "Ou tape le nom d’une ville ou son code postal.", "muted");
  const q = field(f, "Ville", "");
  q.placeholder = "Lyon, 69003, Annecy…";
  q.enterKeyHint = "search";
  q.autocomplete = "off";
  const list = put(f, "div", "", "options wx-found");
  const search = () => {
    const v = q.value.trim();
    if (v.length < 2) return q.focus();
    meteoToken = "s" + Date.now();
    list.replaceChildren();
    put(list, "p", "Recherche…", "muted");
    Device.weatherSearch(v, meteoToken);
  };
  q.onkeydown = (e) => {
    if (e.key === "Enter") {
      e.preventDefault();
      search();
    }
  };
  const a = put(f, "div", "", "actions");
  btn(a, "Rechercher", search, "primary");
  if (meteo.place)
    btn(a, "Retirer la météo", () => {
      if (!confirm("Retirer la météo de " + meteo.place.name + " ?")) return;
      Device.weatherRemove();
      finish();
    });
  btn(a, "Annuler", closeBox, "text");
  put(
    f,
    "small",
    "Seules les coordonnées du lieu (arrondies à 1 km) sont envoyées au service Open-Meteo.",
    "muted",
  );
  setTimeout(() => q.focus(), 50);
}
function useWeatherCity(p) {
  meteoToken = "c" + Date.now();
  meteoManual = true;
  const f = openBox("Ville de la météo", true);
  put(f, "p", "Relève des prévisions pour " + p.name + "…", "muted");
  Device.weatherSet(p.name, p.lat, p.lon, meteoToken);
}
function weatherFound(t, json, error) {
  const list = $("form").querySelector(".wx-found");
  if (t !== meteoToken || !$("dialog").open || !list) return;
  list.replaceChildren();
  if (error) return put(list, "p", error, "muted");
  const found = JSON.parse(json);
  if (!found.length)
    return put(list, "p", "Aucune ville trouvée. Essaie avec le code postal.", "muted");
  for (const p of found) {
    const o = btn(list, "", () => useWeatherCity(p), "option");
    badge(o, "pin", "var(--orange)");
    const tx = put(o, "span", "", "grow");
    put(tx, "strong", p.name);
    put(tx, "small", p.detail);
    const favs = (db.weatherFavorites ||= []);
    if (!favs.some((v) => v.lat === p.lat && v.lon === p.lon))
      btn(list, "☆ Ajouter " + p.name + " aux préférées", (e) => {
        favs.push({ ...p });
        save();
        e.currentTarget.disabled = true;
        toast("Ville enregistrée");
      });
  }
}
function weatherReady(t, error) {
  if (t !== meteoToken) return;
  const manual = meteoManual;
  meteoManual = false;
  if ($("dialog").open && $("form").querySelector("h2")?.textContent === "Ville de la météo")
    closeBox();
  if (manual) toast(error || "Météo à jour");
  if (page === "Aujourd’hui" || (page === "Réveil" && !sub)) render();
}

// Jours à cocher (format Android) avec des raccourcis ; change() suit chaque modification.
function dayPicker(f, initial, presets, change = () => {}) {
  const g = put(f, "div", "", "days");
  const days = new Set(initial);
  const show = () => {
    WEEK.forEach(([v], i) => {
      g.children[i].classList.toggle("active", days.has(v));
      g.children[i].setAttribute("aria-pressed", days.has(v));
    });
    change(days);
  };
  for (const [v, l, name] of WEEK) {
    const b = btn(
      g,
      l,
      () => {
        days.has(v) ? days.delete(v) : days.add(v);
        show();
      },
      "day",
    );
    b.setAttribute("aria-label", name);
  }
  const chips = put(f, "div", "", "chips");
  for (const [l, set] of presets)
    btn(
      chips,
      l,
      () => {
        days.clear();
        set.forEach((d) => days.add(d));
        show();
      },
      "chip",
    );
  show();
  return days;
}

// Routine du matin : podcasts ouverts depuis la notification du briefing et l’accueil.
const PODCASTS = [
  [/(^|\.)spotify\.(com|link)$/, "Spotify", "var(--green)"],
  [/(^|\.)deezer\.(com|page\.link)$|^dzr\.page\.link$/, "Deezer", "var(--violet)"],
  [/^podcasts\.apple\.com$/, "Apple Podcasts", "var(--violet)"],
  [
    /(^|\.)(radiofrance|franceinter|franceculture|franceinfo|francemusique|fip|mouv)\.fr$/,
    "Radio France",
    "var(--blue)",
  ],
  [/(^|\.)youtube\.com$|^youtu\.be$/, "YouTube", "var(--pink)"],
  [/^music\.amazon\.[a-z.]+$/, "Amazon Music", "var(--blue)"],
  [/(^|\.)audible\.[a-z.]+$/, "Audible", "var(--orange)"],
  [/(^|\.)podcastaddict\.com$/, "Podcast Addict", "var(--orange)"],
  [/(^|\.)castbox\.fm$/, "Castbox", "var(--orange)"],
  [/(^|\.)pocketcasts\.com$|^pca\.st$/, "Pocket Casts", "var(--pink)"],
  [/(^|\.)(ausha\.co|acast\.com|podcastics\.com|soundcloud\.com)$/, "Podcast", "var(--orange)"],
  [/(^|\.)(rtl|europe1|rfi|arteradio)\.(fr|com)$|^rmc\.bfmtv\.com$/, "Radio", "var(--blue)"],
];
function podHost(url) {
  try {
    return new URL(url).hostname.toLowerCase().replace(/^www\./, "");
  } catch (e) {
    return "";
  }
}
// Service reconnu d’après le lien ; sinon le domaine (ou "" si fallback est faux).
function podService(url, fallback = true) {
  const h = podHost(url),
    s = PODCASTS.find(([re]) => re.test(h));
  return s ? s[1] : fallback ? h : "";
}
function podColor(url) {
  const h = podHost(url);
  return (PODCASTS.find(([re]) => re.test(h)) || [])[2] || "var(--accent-ink)";
}
// Lien https sans identifiants (même règle que Routine.httpsLink côté Android).
function validLink(url) {
  try {
    const u = new URL(url);
    return u.protocol === "https:" && !u.username && !u.password && u.hostname.includes(".");
  } catch (e) {
    return false;
  }
}
function firstLink(text) {
  const m = String(text || "").match(/https:\/\/[^\s<>"'«»]+/i);
  return m ? m[0].replace(/[.,;:!?)\]]+$/, "") : "";
}
// Nom proposé pour un lien partagé : l’objet du partage, sinon le texte qui précède le lien.
function podName(body, title, link) {
  for (const s of [title, String(body || "").split(link)[0]]) {
    const t = String(s || "")
      .replace(/https?:\/\/\S+/g, "")
      .replace(/^\s*(écoute|ecoute|listen to)\s+/i, "")
      .replace(/\s+(sur|on)\s+(spotify|deezer|youtube|apple podcasts|radio france)\b.*$/i, "")
      .replace(/[\s:\-–—|]+$/, "")
      .trim();
    if (t.length > 1 && t.length <= 80) return t;
  }
  return "";
}
function daysText(days) {
  const s = [...new Set(days)].sort((a, b) => ((a + 5) % 7) - ((b + 5) % 7));
  if (!s.length || s.length === 7) return "Tous les jours";
  if (s.join() === "2,3,4,5,6") return "En semaine";
  if (s.join() === "7,1") return "Week-end";
  return s.map((d) => WEEK.find(([v]) => v === d)[2].slice(0, 3) + ".").join(" ");
}
function todayPodcasts() {
  const today = new Date().getDay() + 1;
  return db.podcasts.filter((p) => !p.days.length || p.days.includes(today));
}
function playPodcast(p) {
  const error = Device.openMedia(p.url);
  if (error) toast(error);
}
function podRow(c, p, i = -1) {
  const r = put(c, "div", "", "pod");
  const b = btn(r, "", () => podcastForm(p), "pod-main");
  b.setAttribute("aria-label", "Modifier « " + p.name + " »");
  badge(b, "headphones", podColor(p.url));
  const t = put(b, "span", "", "grow");
  put(t, "strong", p.name);
  put(t, "small", podService(p.url) + " · " + daysText(p.days), "muted");
  if (i > 0)
    round(r, "up", "Monter « " + p.name + " »", () => {
      db.podcasts.splice(i - 1, 0, db.podcasts.splice(i, 1)[0]);
      save();
      render();
    });
  round(r, "play", "Écouter « " + p.name + " »", () => playPodcast(p), "play");
}
const SHORT_SHOWS = [
  ["France", "Le vrai ou faux"],
  ["Monde", "franceinfo monde"],
  ["Sport", "Journal des sports · RFI"],
  ["Éco", "Le décryptage éco"],
  ["Actualité", "AP NewsWatch"],
  ["Sport", "Sports News Minute"],
  ["Technologie", "BBC Technology"],
  ["À la une", "franceinfo"],
  ["Top headlines", "BBC News"],
];
let shortTicket = 0,
  newsCategory = 7;
function appShortcut(parent, id, label, asset = id) {
  const b = btn(
    parent,
    "",
    () => {
      const result = Device.openApp(id);
      if (result === "store") toast(label + " est disponible sur le Play Store.");
      else if (result) toast(result);
    },
    "app-shortcut",
  );
  const img = put(b, "img");
  img.alt = "";
  img.src = asset + ".png";
  put(b, "span", label);
}
function podcastShortcuts(parent) {
  const media = put(parent, "div", "", "shortcut-pair");
  appShortcut(media, "deezer", "Deezer");
  appShortcut(media, "redtv", "RED TV");
  const languages = put(parent, "div", "", "shortcut-pair");
  appShortcut(languages, "gymglish", "Gymglish");
  appShortcut(languages, "duocards", "DuoCards");
}
function shortShows(category = 7) {
  const view = openBox("Podcasts et actualités");
  const english = [4, 5, 6, 8].includes(category);
  newsCategory = category;
  const langs = row(view);
  btn(langs, "Français", () => shortShows(7), english ? "" : "primary");
  btn(langs, "English", () => shortShows(8), english ? "primary" : "");
  const bar = put(view, "div", "", "chips wrap");
  for (const i of english ? [8, 4, 5, 6] : [7, 0, 1, 2, 3])
    btn(bar, SHORT_SHOWS[i][0], () => shortShows(i), category === i ? "primary" : "");
  put(view, "h3", SHORT_SHOWS[category][1]);
  const list = put(view, "div", "Chargement…");
  list.id = "short-episodes";
  $("dialog").addEventListener("close", () => Device.stopNews(), { once: true });
  Device.shortEpisodes(category, ++shortTicket);
  btn(view, "Fermer", closeBox);
}
function shortEpisodesReady(ticket, episodes) {
  const list = $("short-episodes");
  if (ticket !== shortTicket || !list || !$("dialog").open) return;
  list.replaceChildren();
  const headlines = newsCategory >= 6;
  if (!episodes || !episodes.length) {
    list.textContent = !episodes
      ? "Flux indisponible. Vérifie ta connexion puis réessaie."
      : headlines
        ? "Aucun titre publié aujourd’hui dans ce flux."
        : "Aucun épisode de moins de trois minutes dans ce flux.";
    return;
  }
  if (headlines) {
    const english = newsCategory !== 7;
    const actions = row(list);
    btn(
      actions,
      "Écouter les titres",
      () => Device.readNews(episodes.map((e) => e[0]).join(". "), english),
      "primary",
    );
    btn(actions, "Arrêter", () => Device.stopNews());
    for (const [title, date, url, summary] of episodes) {
      const entry = put(list, "article", "", "entry");
      put(
        entry,
        "small",
        new Date(date).toLocaleTimeString("fr-FR", { hour: "2-digit", minute: "2-digit" }),
        "muted",
      );
      put(entry, "h4", title);
      if (summary && summary !== title) put(entry, "p", summary);
      btn(entry, "Écouter la brève", () =>
        Device.readNews([title, summary].filter(Boolean).join(". ").slice(0, 1200), english),
      );
      btn(entry, "Lire l’article", () => {
        const error = Device.openMedia(url);
        if (error) toast(error);
      });
    }
    return;
  }
  for (const [title, seconds, url] of episodes) {
    const label = Math.floor(seconds / 60) + " min " + String(seconds % 60).padStart(2, "0") + " s";
    ibtn(list, "play", title + " · " + label, () => Device.playEpisode(url, title));
  }
}
function routineCard() {
  const c = card("Routine du matin", "", "headphones", "var(--green)");
  c.id = "routine";
  samsungScores(c);
  btn(c, "Podcasts et titres du jour", () => shortShows(), "primary");
  podcastShortcuts(c);
  if (!db.podcasts.length)
    put(
      c,
      "p",
      "Programme tes podcasts du matin : ils s’ouvrent d’une touche depuis la notification du briefing et depuis l’accueil.",
    );
  db.podcasts.forEach((p, i) => podRow(c, p, i));
  const a = put(c, "div", "", "actions");
  ibtn(a, "plus", "Ajouter un podcast", () => podcastForm(), db.podcasts.length ? "" : "primary");
  put(
    c,
    "small",
    (briefingInfo().time ?? Device.briefingTime())
      ? "Les trois premiers du jour ont leur bouton « Écouter » dans la notification du briefing."
      : "Active le briefing ci-dessous pour les retrouver dans la notification du réveil.",
    "muted foot",
  );
}
// Sur l’accueil, de 4 h à midi : les podcasts prévus aujourd’hui et, tant qu’ils ne sont pas
// saisis, les scores Samsung Health de la nuit.
function morningCard() {
  const h = new Date().getHours(),
    list = todayPodcasts(),
    m = db.metrics["Samsung Health"],
    entered = m?.day === localDay();
  if (h < 4 || h >= 12 || (!list.length && entered)) return;
  const c = card("Routine du matin", "theme-wake", "headphones", "var(--accent-ink)");
  c.id = "matin";
  for (const p of list) podRow(c, p);
  if (!entered) samsungScores(c);
  else put(c, "small", "Samsung Health · " + scoresText(m.values), "muted");
}
// Jour local aaaa-mm-jj : la ligne du Sheet TurboTracker de la nuit qui finit ce matin.
function localDay(t = Date.now()) {
  const d = new Date(t);
  return d.getFullYear() + "-" + pad2(d.getMonth() + 1) + "-" + pad2(d.getDate());
}
function turboInfo() {
  try {
    return JSON.parse(Device.turbo?.() || "{}");
  } catch {
    return {};
  }
}
const scoreOk = (v) => v === "" || (/^\d{1,3}$/.test(v) && +v <= 100);
const scoresText = (v) =>
  [v[0] && "Sommeil " + v[0], v[1] && "Énergie " + v[1]].filter(Boolean).join(" · ");
// Scores Samsung Health de la nuit, recopiés depuis Samsung Health (Health Connect ne les donne
// pas) : saisie de Yellow (widget, briefing) et ligne du jour du Sheet TurboTracker (Turbo.java).
function samsungScores(c) {
  const day = localDay();
  const m = db.metrics["Samsung Health"];
  const mine = m?.day === day ? m.values : null;
  const t = turboInfo();
  const box = put(c, "div", "", "samsung-scores");
  put(box, "strong", "Scores Samsung Health de la nuit");
  const g = put(box, "div", "", "scores-form");
  const inputs = ["Sommeil", "Énergie"].map((l, i) => {
    const x = field(g, l, mine?.[i] || "", "number");
    x.inputMode = "numeric";
    x.min = "0";
    x.max = "100";
    x.placeholder = "—";
    return x;
  });
  btn(g, mine ? "Mettre à jour" : "Enregistrer", () => saveSamsungScores(day, inputs), "primary");
  const s = put(box, "div", "", "scores-status");
  const pending = (t.pending || []).includes(day);
  const text = !t.configured
    ? (mine ? "Enregistrés dans Yellow. " : "") + "Sheet TurboTracker non relié."
    : pending
      ? "Envoi au Sheet TurboTracker en attente" + (t.error ? " : " + t.error : ".")
      : t.sent?.date === day
        ? "Envoyés au Sheet TurboTracker à " + hh(hour(t.sent.at)) + "."
        : "Recopie-les depuis Samsung Health : ils vont sur la ligne du jour du Sheet TurboTracker.";
  put(s, "small", text, "muted");
  if (!t.configured) btn(s, "Relier", turboWizard, "text");
  else if (pending && mine)
    btn(s, "Réessayer", () => Device.turboScores(day, mine[0], mine[1], ""), "text");
}
function saveSamsungScores(day, inputs) {
  const v = inputs.map((i) => i.value.trim());
  const bad = v.findIndex((x) => !scoreOk(x));
  if (bad >= 0 || inputs.some((i) => i.validity?.badInput)) {
    toast("Scores de 0 à 100");
    return inputs[Math.max(0, bad)].focus();
  }
  if (!v[0] && !v[1]) {
    toast("Saisis au moins un score");
    return inputs[0].focus();
  }
  db.metrics["Samsung Health"] = { values: v, time: Date.now(), day };
  save();
  Device.turboScores(day, v[0], v[1], "");
  render();
}
function turboSent(t, error) {
  const configured = turboInfo().configured;
  render();
  if (!configured) return toast("Scores enregistrés dans Yellow");
  toast(error ? "Scores enregistrés · Sheet : " + error : "Scores envoyés au Sheet TurboTracker");
}
function podcastForm(p, shared) {
  const f = openBox(p ? "Modifier le podcast" : "Ajouter un podcast");
  if (!p)
    put(
      f,
      "p",
      "Dans ton application (Spotify, Deezer, Radio France, YouTube…), ouvre l’émission puis Partager → Copier le lien. Tu peux aussi la partager directement vers Yellow.",
      "muted",
    );
  const url = pasteField(f, "Lien", p?.url || shared?.url || "", "url");
  url.placeholder = "https://open.spotify.com/show/…";
  const service = put(f, "small", "", "muted");
  const name = field(f, "Nom", p?.name || shared?.name || "");
  name.placeholder = "Le 7/9, Les Échos, Journal de 8 h…";
  url.oninput = () => {
    const text = url.value,
      link = firstLink(text);
    if (link && link !== text.trim()) {
      url.value = link;
      if (!name.value.trim()) name.value = podName(text, "", link);
    }
    const v = url.value.trim();
    service.textContent = !v
      ? ""
      : validLink(v)
        ? "Ouvert avec " + podService(v)
        : "Le lien doit commencer par https://";
  };
  url.oninput();
  put(f, "p", "Jours d’écoute", "muted");
  const summary = put(f, "small", "", "muted");
  const days = dayPicker(
    f,
    p?.days.length ? p.days : [1, 2, 3, 4, 5, 6, 7],
    [
      ["Tous les jours", [1, 2, 3, 4, 5, 6, 7]],
      ["En semaine", [2, 3, 4, 5, 6]],
      ["Week-end", [7, 1]],
    ],
    (d) => (summary.textContent = daysText([...d])),
  );
  const a = put(f, "div", "", "actions");
  btn(
    a,
    "Enregistrer",
    () => {
      const link = url.value.trim();
      if (!validLink(link)) {
        toast("Colle le lien https de l’émission");
        return url.focus();
      }
      const title = name.value.trim() || podService(link);
      const d = days.size === 7 ? [] : [...days];
      if (p) Object.assign(p, { url: link, name: title, days: d });
      else db.podcasts.push({ id: "p" + db.next++, url: link, name: title, days: d });
      finish();
      toast(p ? "Podcast modifié" : "Ajouté à ta routine du matin");
    },
    "primary",
  );
  if (p) {
    btn(a, "Écouter", () => playPodcast(p));
    btn(a, "Supprimer", () => {
      if (!confirm("Retirer « " + p.name + " » de la routine ?")) return;
      db.podcasts.splice(db.podcasts.indexOf(p), 1);
      finish();
    });
  }
  if (shared) btn(a, "Importer le texte", () => receive(shared.body, shared.title, true), "text");
  btn(a, "Annuler", closeBox, "text");
}

// Résumé transmis à Android pour composer le briefing sans ouvrir l’application.
function sendSnapshot() {
  const open = db.items.filter((x) => !x.done && !x.trash && (x.kind === "task" || x.task));
  const priorities = open
    .filter((x) => x.important || x.urgent)
    .sort((a, b) => 2 * b.important + b.urgent - (2 * a.important + a.urgent))
    .map((x) => x.title)
    .slice(0, 10);
  const horizon = Date.now() + 14 * 86400000;
  const reminders = open
    .filter((x) => x.reminder)
    .map((x) => [new Date(x.reminder).getTime(), x.title, x.repeat || ""])
    .filter(([t, , rule]) => rule || (t > Date.now() - 86400000 && t < horizon))
    .sort((a, b) => a[0] - b[0])
    .slice(0, 30);
  const mt5 = db.metrics.MT5;
  const health = db.metrics["Samsung Health"];
  const line = (name, labels, m) =>
    m
      ? name +
        " · " +
        m.values
          .map((v, i) => (v ? labels[i] + " " + v : ""))
          .filter(Boolean)
          .join(" · ")
      : "";
  Device.snapshot(
    JSON.stringify({
      priorities,
      reminders,
      fresh: db.items.filter((x) => x.fresh && !x.done && !x.trash && x.kind !== "mail").length,
      mailSeq: db.mailSeq || 0,
      mt5: line("MT5", ["Solde", "Clôturé", "Latent", "Positions"], mt5),
      health: line("Santé", ["Sommeil", "Énergie"], health),
      podcasts: db.podcasts.filter((p) => validLink(p.url)).map((p) => [p.name, p.url, p.days]),
    }),
  );
}
let calendarDay = new Date();
function monthlyCalendar() {
  const d = calendarDay,
    year = d.getFullYear(),
    month = d.getMonth();
  const dayAt = (n) => new Date(year, month, n);
  const c = card(d.toLocaleDateString("fr-FR", { month: "long", year: "numeric" }), "", "calendar");
  const calendars = JSON.parse(Device.calendars());
  if (!calendars) {
    btn(c, "Autoriser l’agenda", () => Device.access("calendar"));
    return;
  }
  const nav = row(c);
  function select(date) {
    calendarDay = date;
    render();
  }
  btn(nav, "‹ Mois", () => select(new Date(year, month - 1, 1)));
  btn(nav, "Aujourd’hui", () => select(new Date()));
  btn(nav, "Mois ›", () => select(new Date(year, month + 1, 1)));
  btn(c, "Agendas affichés", () => {
    const f = openBox("Agendas affichés");
    if (!calendars.length) put(f, "p", "Aucun agenda synchronisé sur ce téléphone.");
    const choices = [];
    for (const [id, name, account, shown] of calendars) {
      const box = field(f, [name, account].filter(Boolean).join(" · "), shown, "checkbox");
      choices.push([id, box]);
    }
    btn(
      f,
      "Appliquer",
      () => {
        const selection = Object.fromEntries(choices.map(([id, box]) => [id, box.checked]));
        if (!Device.saveCalendarVisibility(JSON.stringify(selection))) {
          toast("Impossible d’enregistrer la sélection.");
          return;
        }
        closeBox();
        render();
      },
      "primary",
    );
    btn(f, "Annuler", closeBox);
  });
  const start = dayAt(1),
    end = dayAt(1);
  end.setMonth(month + 1);
  const data = JSON.parse(Device.monthEvents(+start - 86400000, +end + 86400000));
  if (!data) {
    put(c, "p", "Agenda indisponible.");
    return;
  }
  function dayEvents(n) {
    return data.filter(([, a, account, , b, all]) => {
      if (!visible({ space: db.accounts["cal " + account] || "Perso" })) return false;
      const lo = all ? Date.UTC(year, month, n) : +dayAt(n);
      const hi = all ? Date.UTC(year, month, n + 1) : +dayAt(n + 1);
      return a < hi && Math.max(a + 1, b) > lo;
    });
  }
  const grid = put(c, "div", "", "month-grid");
  for (const name of ["Lu", "Ma", "Me", "Je", "Ve", "Sa", "Di"]) put(grid, "small", name);
  for (let i = 0; i < (start.getDay() + 6) % 7; i++) put(grid, "span");
  for (let n = 1; n <= new Date(year, month + 1, 0).getDate(); n++) {
    const b = btn(grid, String(n), () => select(dayAt(n)), n === d.getDate() ? "current" : "");
    if (dayEvents(n).length) b.classList.add("has-events");
  }
  const detail = card(
    d.toLocaleDateString("fr-FR", { weekday: "long", day: "numeric", month: "long" }),
  );
  const events = dayEvents(d.getDate());
  for (const [title, a, name, , b, all] of events) {
    const line = put(detail, "div", "", "entry");
    put(line, "strong", title || "Rendez-vous");
    put(line, "small", (all ? "Toute la journée" : hour(a) + " – " + hour(b)) + " · " + name);
  }
  if (!events.length) put(detail, "p", "Aucun rendez-vous.", "muted");
  btn(detail, "Ajouter un rendez-vous", () =>
    Device.addEventOn(+new Date(year, month, d.getDate(), 9)),
  );
}
function agenda() {
  const c = card("Agenda · 24 h", "", "calendar", "var(--orange)");
  c.id = "agenda";
  btn(c, "Calendrier mensuel", () => go("Agenda"));
  const a = JSON.parse(Device.agenda());
  if (a === null) {
    put(c, "p", "Affiche ici les rendez-vous des agendas du téléphone (Google, Samsung…).");
    ibtn(c, "calendar", "Autoriser l’agenda", () => Device.access("calendar"), "primary");
    return;
  }
  let count = 0;
  for (const [t, time, account] of a) {
    const space = db.accounts["cal " + account] || "Perso";
    if (!visible({ space })) continue;
    count++;
    const r = put(c, "div", "", "event");
    put(r, "strong", hour(time), "event-time");
    const b = put(r, "div", "", "grow");
    put(b, "span", t);
    put(b, "small", account, "muted");
    btn(
      r,
      space,
      () =>
        chooseSpace(space, (next) => {
          db.accounts["cal " + account] = next;
        }),
      "chip",
    );
  }
  if (!count) put(c, "p", "Aucun rendez-vous dans cet espace.", "muted");
  btn(c, "Ajouter un rendez-vous", () => Device.access("event"), "text");
}
function mails() {
  const kind = sub ? "message" : "mail";
  if (!accts.mail.length && !sub) {
    const e = card("Relie ta boîte mail", "hero", "mail", "var(--orange)");
    put(
      e,
      "p",
      "Yellow relève automatiquement tes nouveaux mails (Gmail, Outlook, Orange, Free, SFR, Yahoo…) et met en avant ceux qui comptent.",
    );
    ibtn(e, "plus", "Ajouter une boîte mail", () => mailWizard(), "primary");
  }
  const all = activeItems().filter((x) => x.kind === kind);
  const bar = put($("root"), "div", "", "chips");
  const accounts = ["Tous", ...new Set(all.map((x) => x.account || x.source).filter(Boolean))];
  if (!accounts.includes(filterAccount)) filterAccount = "Tous";
  for (const a of accounts)
    btn(
      bar,
      a,
      () => {
        filterAccount = a;
        render();
      },
      "chip" + (a === filterAccount ? " active" : ""),
    );
  btn(bar, sub ? "Mails" : "Messages partagés", () => go("Mails", sub ? "" : "Messages"), "chip");
  const xs = all.filter(
    (x) => filterAccount === "Tous" || (x.account || x.source) === filterAccount,
  );
  // En tête des puces : reste visible même avec plusieurs boîtes.
  if (xs.length && !picked) {
    const c = btn(bar, "Sélectionner", () => startPicking(), "chip pick-chip");
    c.prepend(icon("check"));
    bar.prepend(c);
  }
  const shown = [];
  if (picked) pickBar(shown);
  for (const [title, values, empty] of [
    ["Importants", xs.filter((x) => x.important), "Rien d’important pour l’instant."],
    ["À lire", xs.filter((x) => !x.important && !x.promo), "Tout est lu."],
    ["Promotions et lettres", xs.filter((x) => !x.important && x.promo), ""],
  ]) {
    if (!values.length && !empty) continue;
    const p = card(title + (values.length ? " · " + values.length : ""), "list");
    if (!values.length) put(p, "p", empty, "muted");
    const boxed = values.filter((x) => x.mailId);
    if (title.startsWith("Promotions") && boxed.length && !picked) {
      const t = put(p, "div", "", "actions");
      ibtn(t, "trash", "Tout mettre à la corbeille", () => {
        if (
          confirm(
            "Mettre " +
              (boxed.length > 1 ? "ces " + boxed.length + " mails" : "ce mail") +
              " à la corbeille de leur boîte ?",
          )
        )
          trashMails(boxed);
      });
    }
    for (const x of values
      .sort((a, b) => (b.time || 0) - (a.time || 0) || b.id - a.id)
      .slice(0, 60)) {
      shown.push(x.id);
      mailRow(p, x);
    }
  }
  if (picked) {
    // La barre est construite avant la liste : son bouton « Tout » lit les mails affichés.
    for (const k of [...picked]) if (!shown.includes(k)) picked.delete(k);
    pickCount();
  }
  const tools = put($("root"), "div", "", "actions center");
  if (accts.mail.length) ibtn(tools, "refresh", syncing ? "Relève…" : "Relever", () => syncNow());
  ibtn(tools, "plus", "Importer un texte", () => receive("", ""));
}
// Suppression dans les boîtes : les mails vont dans la corbeille du compte (récupérables).
let trashSequence = 0;
const pendingTrash = new Set();
function trashMails(xs) {
  const trashToken = "t" + ++trashSequence;
  pendingTrash.add(trashToken);
  closeBox();
  toast(xs.length > 1 ? "Suppression de " + xs.length + " mails…" : "Suppression…");
  Device.mailDelete(JSON.stringify(xs.map((x) => x.mailId)), trashToken);
}
function mailDeleted(t, json) {
  if (!pendingTrash.delete(t)) return;
  let r;
  try {
    r = JSON.parse(json);
  } catch (e) {
    r = { deleted: [], error: "Suppression impossible" };
  }
  const gone = new Set(r.deleted || []);
  for (const x of db.items) if (x.mailId && gone.has(x.mailId)) x.trash = true;
  if (gone.size) save();
  render();
  toast(
    r.error ||
      (gone.size > 1
        ? gone.size + " mails mis à la corbeille"
        : gone.size
          ? "Mail mis à la corbeille"
          : "Aucun mail supprimé dans la boîte d’origine"),
  );
}
// Sélection multiple : « Sélectionner » ou appui long sur un mail, puis suppression groupée.
let picked = null,
  pressed = false;
function startPicking(x) {
  picked = new Set(x ? [x.id] : []);
  render();
}
function togglePick(x, b) {
  if (pressed) {
    pressed = false;
    return;
  }
  if (picked.has(x.id)) picked.delete(x.id);
  else picked.add(x.id);
  b.classList.toggle("picked", picked.has(x.id));
  b.setAttribute("aria-pressed", String(picked.has(x.id)));
  pickCount();
}
function pickBar(shown) {
  const bar = put($("root"), "div", "", "pick-bar");
  bar.id = "pickbar";
  put(bar, "strong", "", "pick-count");
  const all = btn(
    bar,
    "Tout",
    () => {
      const every = shown.every((k) => picked.has(k));
      picked = new Set(every ? [] : shown);
      render();
    },
    "text pick-all",
  );
  all.dataset.role = "all";
  round(bar, "trash", "Supprimer la sélection", () => deletePicked(), "danger pick-del");
  round(
    bar,
    "close",
    "Annuler la sélection",
    () => {
      picked = null;
      render();
    },
    "pick-cancel",
  );
}
function pickCount() {
  const bar = $("pickbar");
  if (!bar) return;
  const n = picked.size;
  bar.querySelector(".pick-count").textContent = n
    ? n + (n > 1 ? " sélectionnés" : " sélectionné")
    : "Touche les mails à supprimer";
  bar.querySelector(".pick-del").disabled = !n;
  const rows = [...document.querySelectorAll("button.mail.picking")];
  bar.querySelector(".pick-all").textContent =
    rows.length && rows.every((r) => picked.has(+r.dataset.id)) ? "Aucun" : "Tout";
}
function deletePicked() {
  const xs = db.items.filter((x) => picked?.has(x.id) && !x.trash);
  if (!xs.length) return;
  const boxed = xs.filter((x) => x.mailId),
    local = xs.filter((x) => !x.mailId);
  const what = xs.length > 1 ? "ces " + xs.length + " messages" : "ce message";
  if (
    !confirm(
      boxed.length
        ? "Supprimer " +
            what +
            " ? Les mails vont dans la corbeille de leur boîte" +
            (local.length ? ", les autres sont retirés de Yellow." : ".")
        : "Retirer " + what + " de Yellow ?",
    )
  )
    return;
  picked = null;
  for (const x of local) x.trash = true;
  if (local.length) save();
  render();
  if (boxed.length) trashMails(boxed);
  else toast(local.length > 1 ? local.length + " messages retirés" : "Message retiré");
}
// Appui long (≈ 0,5 s sans bouger) ; le clic qui suit est ignoré.
function longPress(el, fn) {
  let timer = 0,
    x0 = 0,
    y0 = 0;
  const stop = () => clearTimeout(timer);
  el.addEventListener("pointerdown", (e) => {
    pressed = false;
    x0 = e.clientX;
    y0 = e.clientY;
    stop();
    timer = setTimeout(() => {
      pressed = true;
      fn();
    }, 500);
  });
  el.addEventListener("pointermove", (e) => {
    if (Math.abs(e.clientX - x0) + Math.abs(e.clientY - y0) > 12) stop();
  });
  for (const k of ["pointerup", "pointercancel", "pointerleave"]) el.addEventListener(k, stop);
  el.addEventListener("contextmenu", (e) => e.preventDefault());
}
function mailRow(p, x) {
  const on = !!picked?.has(x.id);
  const b = btn(
    p,
    "",
    () => (picked ? togglePick(x, b) : showItem(x)),
    "mail" + (x.fresh ? " unread" : "") + (picked ? " picking" : "") + (on ? " picked" : ""),
  );
  if (picked) b.setAttribute("aria-pressed", String(on));
  b.dataset.id = x.id;
  longPress(b, () => {
    if (picked) return;
    startPicking(x);
  });
  const name = x.from || x.source || "?";
  const a = avatar(b, name, colorFor(x.address || name));
  a.append(icon("tick", "pick-tick"));
  const body = put(b, "span", "", "mail-body");
  const top = put(body, "span", "", "mail-top");
  put(top, "strong", name);
  put(top, "small", x.time ? shortTime(x.time) : "");
  put(body, "span", x.title || "Sans objet", "mail-subject");
  const snippet = (x.body || "").replace(/\s+/g, " ").trim();
  if (snippet) put(body, "span", snippet.slice(0, 180), "mail-snippet");
  if (x.urgent || x.task) {
    const t = put(body, "span", "", "row");
    if (x.urgent) put(t, "span", "Urgent", "tag urgent");
    if (x.task) put(t, "span", "Dans mes priorités", "tag important");
  }
  return b;
}
function ruleForm(x) {
  const f = openBox("Classement");
  const sp = select(f, "Espace de ce compte", SPACES, x.space);
  const imp = field(
    f,
    " Toujours classer comme important pour ce titre / expéditeur",
    x.important,
    "checkbox",
  );
  btn(
    f,
    "Appliquer",
    () => {
      db.accounts[x.source + " " + x.account] = sp.value;
      db.rules[JSON.stringify([x.source, x.account, x.title])] = imp.checked;
      for (const a of db.items.filter((v) => v.source === x.source && v.account === x.account)) {
        a.space = sp.value;
        if (a.title === x.title) a.important = imp.checked;
      }
      finish();
    },
    "primary",
  );
  btn(f, "Fermer", closeBox);
}
const NOTE_TYPES = { text: "Note", list: "Liste", sticky: "Post-it", voice: "Note vocale" };

function migrateNotes() {
  let changed = false;
  for (const note of db.notes) {
    if (!note.kind) {
      note.kind = note.sticky ? "sticky" : "text";
      delete note.sticky;
      changed = true;
    }
  }
  if (Array.isArray(db.lists)) {
    const ids = new Set(db.notes.map((n) => n.id));
    for (const list of db.lists) {
      let id = list.id;
      while (id == null || ids.has(id)) id = db.next++;
      ids.add(id);
      db.notes.push({
        id,
        kind: "list",
        space: list.space,
        title: list.title,
        blocks: list.rows.map((it) => ({ type: "case", value: it.title, done: !!it.done })),
      });
    }
    delete db.lists;
    changed = true;
  }
  if (changed) save();
}

function chooseNoteType() {
  const f = openBox("Nouvelle note");
  for (const [kind, label] of Object.entries(NOTE_TYPES))
    btn(f, label, () => {
      closeBox();
      editNote(newNote(scope(), "", "", kind));
    });
  btn(f, "Annuler", closeBox, "text");
}

function newNote(space = scope(), title = "", body = "", kind = "text") {
  const n = {
    id: db.next++,
    space,
    title,
    kind,
    blocks: ["list", "voice"].includes(kind) ? [] : [{ type: "texte", value: body }],
  };
  db.notes.unshift(n);
  save();
  return n;
}
let imageDb;
function photos() {
  return (
    imageDb ||
    (imageDb = new Promise((ok, no) => {
      const r = indexedDB.open("photos", 1);
      r.onupgradeneeded = () => r.result.createObjectStore("images");
      r.onsuccess = () => ok(r.result);
      r.onerror = no;
    }))
  );
}
async function storePhoto(id, file) {
  const dbi = await photos();
  await new Promise((ok, no) => {
    const tx = dbi.transaction("images", "readwrite");
    tx.objectStore("images").put(file, id);
    tx.oncomplete = ok;
    tx.onerror = no;
    tx.onabort = no;
  });
}
async function displayPhoto(p, id) {
  const dbi = await photos();
  const req = dbi.transaction("images").objectStore("images").get(id);
  req.onsuccess = () => {
    if (req.result && p.isConnected) {
      const img = put(p, "img");
      const url = URL.createObjectURL(req.result);
      img.alt = "Image insérée";
      img.onclick = () => {
        const f = openBox("Aperçu de l’image");
        const large = put(f, "img");
        const src = URL.createObjectURL(req.result);
        large.src = src;
        large.onload = large.onerror = () => URL.revokeObjectURL(src);
        btn(f, "Fermer", closeBox);
      };
      img.onload = img.onerror = () => URL.revokeObjectURL(url);
      img.src = url;
    }
  };
}
function editNote(n) {
  noteId = n.id;
  go("Outils", "Note rapide");
}
function drawPad(p, b) {
  const cv = put(p, "canvas");
  cv.width = 900;
  cv.height = 440;
  const ctx = cv.getContext("2d");
  let current = null;
  function redraw() {
    ctx.clearRect(0, 0, 900, 440);
    ctx.strokeStyle = "#1b1b1f";
    ctx.lineWidth = b.type === "manuscrit" ? 3 : 5;
    ctx.lineCap = "round";
    ctx.lineJoin = "round";
    for (const s of b.strokes) {
      if (!s.length) continue;
      ctx.beginPath();
      ctx.moveTo(s[0][0], s[0][1]);
      for (const pt of s) ctx.lineTo(pt[0], pt[1]);
      ctx.lineTo(s.at(-1)[0] + 0.1, s.at(-1)[1]);
      ctx.stroke();
    }
  }
  function point(e) {
    const r = cv.getBoundingClientRect();
    return [
      Math.round(((e.clientX - r.left) * 900) / r.width),
      Math.round(((e.clientY - r.top) * 440) / r.height),
    ];
  }
  cv.onpointerdown = (e) => {
    if (current) return;
    cv.setPointerCapture(e.pointerId);
    current = [point(e)];
    b.strokes.push(current);
    redraw();
  };
  cv.onpointermove = (e) => {
    if (current) {
      current.push(point(e));
      redraw();
    }
  };
  cv.onpointerup = cv.onpointercancel = () => {
    current = null;
    save();
  };
  btn(p, "Annuler le trait", () => {
    b.strokes.pop();
    save();
    redraw();
  });
  redraw();
}
// Texte d’une note, blocs « texte » et cases réunis.
function noteText(n) {
  return n.blocks
    .filter((b) => b.type === "texte" || b.type === "case")
    .map((b) => (b.type === "case" ? (b.done ? "☑ " : "☐ ") + b.value : b.value))
    .filter((v) => v.trim())
    .join("\n");
}
// Post-it lu en entier : titre, tout le texte, cases cochables sur place.
function postIt(p, n) {
  const s = put(p, "article", "", "postit");
  noteHold(s, n);
  s.tabIndex = 0;
  s.setAttribute("role", "button");
  s.setAttribute("aria-label", "Modifier le post-it " + (n.title || ""));
  s.onclick = (e) => {
    if (!e.target.closest("label")) editNote(n);
  };
  s.onkeydown = (e) => e.key === "Enter" && e.target === s && editNote(n);
  if (n.title) put(s, "strong", n.title);
  let shown = 0;
  for (const b of n.blocks) {
    if (b.type === "texte" && b.value.trim()) {
      put(s, "p", b.value);
      shown++;
    } else if (b.type === "case" && b.value.trim()) {
      const box = field(s, " " + b.value, b.done, "checkbox");
      if (b.done) box.parentNode.classList.add("checked");
      box.onchange = () => {
        b.done = box.checked;
        box.parentNode.classList.toggle("checked", b.done);
        save();
      };
      shown++;
    } else if (["image", "dessin", "manuscrit"].includes(b.type)) {
      put(
        s,
        "small",
        b.type === "image" ? "Image" : b.type === "dessin" ? "Dessin" : "Écriture manuscrite",
        "muted",
      );
      shown++;
    }
  }
  if (!shown && !n.title) put(s, "p", "Post-it vide", "muted");
  put(s, "small", n.space, "postit-space");
}
// Zone de texte à la hauteur de son contenu.
function grow(t) {
  const fit = () => {
    t.style.height = "auto";
    t.style.height = t.scrollHeight + t.offsetHeight - t.clientHeight + "px";
  };
  t.addEventListener("input", fit);
  requestAnimationFrame(fit);
  return t;
}
async function exportNote(note, editor) {
  $("print-note")?.remove();
  const sheet = put(document.body, "article");
  sheet.id = "print-note";
  put(sheet, "h1", note.title || NOTE_TYPES[note.kind]);
  put(sheet, "small", note.space);
  const canvases = [...editor.querySelectorAll("canvas")];
  try {
    for (const block of note.blocks) {
      if (block.type === "texte") put(sheet, "p", block.value);
      else if (block.type === "case") put(sheet, "p", (block.done ? "☑ " : "☐ ") + block.value);
      else if (block.type === "audio") put(sheet, "p", "Message vocal");
      else if (block.type === "image") {
        const dbi = await photos();
        const blob = await new Promise((ok, no) => {
          const req = dbi.transaction("images").objectStore("images").get(block.id);
          req.onsuccess = () => ok(req.result);
          req.onerror = no;
        });
        if (!blob) throw Error();
        const url = URL.createObjectURL(blob);
        const image = put(sheet, "img");
        try {
          image.src = url;
          await image.decode();
        } finally {
          URL.revokeObjectURL(url);
        }
      } else {
        const image = put(sheet, "img");
        image.src = canvases.shift().toDataURL();
        await image.decode();
      }
    }
    Device.printNote(note.title || "Note Yellow");
  } catch {
    sheet.remove();
    toast("Export impossible : vérifie les images de la note.");
  }
}
function voiceSaved(noteId, id) {
  const note = db.notes.find(
    (n) => n.id === noteId && ["voice", "text", "sticky"].includes(n.kind),
  );
  if (!note) {
    Device.deleteDoc(id);
    return;
  }
  note.blocks.push({ type: "audio", id });
  if (!save()) {
    note.blocks.pop();
    Device.deleteDoc(id);
    return;
  }
  render();
  toast("Message vocal enregistré");
}
function cleanNoteFiles(blocks) {
  for (const b of blocks) {
    if (
      !["audio", "image"].includes(b.type) ||
      db.notes.some((n) => n.blocks.some((other) => other.type === b.type && other.id === b.id))
    )
      continue;
    if (b.type === "audio") Device.deleteDoc(b.id);
    else
      photos()
        .then((dbi) => dbi.transaction("images", "readwrite").objectStore("images").delete(b.id))
        .catch(() => toast("Nettoyage de l’image indisponible"));
  }
}
function blockTrash(parent, n, b) {
  const label =
    {
      audio: "le message vocal",
      texte: "le texte",
      dessin: "le dessin",
      manuscrit: "l’écriture manuscrite",
      case: "la case",
      image: "l’image",
    }[b.type] || "cet élément";
  round(parent, "trash", "Supprimer " + label, () => {
    const f = openBox("Supprimer " + label + " ?");
    btn(f, "Annuler", closeBox);
    btn(
      f,
      "Supprimer",
      () => {
        const original = n.blocks;
        n.blocks = original.filter((block) => block !== b);
        if (!save()) {
          n.blocks = original;
          return;
        }
        cleanNoteFiles([b]);
        closeBox();
        render();
      },
      "primary",
    );
  });
}
function deleteNote(n) {
  const f = openBox("Supprimer la note ?");
  put(f, "p", n.title || NOTE_TYPES[n.kind]);
  btn(f, "Annuler", closeBox);
  btn(
    f,
    "Supprimer",
    () => {
      const before = db.notes;
      db.notes = before.filter((note) => note.id !== n.id);
      if (!save()) {
        db.notes = before;
        return;
      }
      cleanNoteFiles(n.blocks);
      closeBox();
      go("Outils", "Notes");
    },
    "primary",
  );
}

function noteHold(card, note) {
  let held = false;
  card.addEventListener("pointerdown", () => {
    held = false;
  });
  card.addEventListener(
    "click",
    (e) => {
      if (held) {
        e.preventDefault();
        e.stopImmediatePropagation();
        held = false;
      }
    },
    true,
  );
  longPress(card, () => {
    held = true;
    pressed = false;
    deleteNote(note);
  });
}

function noteEditor() {
  const n = db.notes.find((x) => x.id === noteId);
  if (!n) return go("Outils", "Notes");
  $("heading").textContent = NOTE_TYPES[n.kind];
  const c = card(n.title || "Sans titre", n.kind === "sticky" ? "sun" : "");
  btn(c, "‹ Notes", () => go("Outils", "Notes"));
  btn(c, "Exporter en PDF", () => exportNote(n, c));
  round(c, "trash", "Supprimer la note", () => deleteNote(n));
  const title = field(c, "Titre (facultatif)", n.title);
  title.oninput = () => {
    n.title = title.value;
    c.querySelector("h2").textContent = n.title || "Sans titre";
    save();
  };
  select(c, "Espace", SPACES, n.space).onchange = (e) => {
    n.space = e.target.value;
    save();
  };
  if (n.kind === "list") return listItems(c, n);
  if (n.kind === "voice") {
    btn(c, "Enregistrer un message vocal", () => Device.recordVoice(n.id), "primary");
    n.blocks
      .filter((b) => b.type === "audio")
      .forEach((b, i) => {
        const controls = row(c);
        btn(controls, "▶  Message vocal " + (i + 1), () => Device.playVoice(b.id));
        blockTrash(controls, n, b);
      });
    return;
  }
  if (n.kind === "sticky") put(c, "small", "Enregistrement automatique", "muted");
  for (const b of n.blocks) {
    const p = put(c, "div", "", "entry");
    if (b.type === "texte") {
      const i = grow(field(p, "Texte", b.value, "textarea"));
      i.oninput = () => {
        b.value = i.value;
        save();
      };
    } else if (b.type === "case") {
      p.classList.add("note-check");
      const check = put(p, "input");
      check.type = "checkbox";
      check.checked = !!b.done;
      check.setAttribute("aria-label", "Marquer l’élément comme fait");
      check.onchange = (e) => {
        b.done = e.target.checked;
        save();
      };
      const i = put(p, "input");
      i.type = "text";
      i.placeholder = "Élément à cocher";
      i.setAttribute("aria-label", i.placeholder);
      i.value = b.value || "";
      i.oninput = () => {
        b.value = i.value;
        save();
      };
    } else if (b.type === "audio") btn(p, "▶  Message vocal", () => Device.playVoice(b.id));
    else if (b.type === "image") displayPhoto(p, b.id).catch(() => toast("Image indisponible"));
    else drawPad(p, b);
    blockTrash(p, n, b);
  }
  const r = row(c);
  btn(r, "+ Message vocal", () => Device.recordVoice(n.id));
  for (const type of ["texte", "case", "dessin", "manuscrit", "image"])
    btn(r, "+ " + type, () => {
      if (type === "image") {
        const i = document.createElement("input");
        i.type = "file";
        i.accept = "image/*";
        i.onchange = async () => {
          if (!i.files.length) return;
          try {
            const id = db.next++;
            await storePhoto(id, i.files[0]);
            n.blocks.push({ type, id });
            save();
            render();
          } catch {
            toast("Image non enregistrée");
          }
        };
        i.click();
      } else {
        n.blocks.push({ type, value: "", strokes: [] });
        save();
        render();
      }
    });
}
// Rayons proposés au départ : modifiables, supprimables, et l’utilisateur peut en créer.
// Les mots servent à deviner le rayon d’un nouvel article (début de mot).
const DEFAULT_CATS = [
  [
    "boissons",
    "Boissons",
    "eau|jus|soda|coca|bières?|vin(?![a-zé])|sirop|limonade|café|thé(?![a-zé])|tisane",
  ],
  [
    "fruits",
    "Fruits et légumes",
    "pommes?|poires?|bananes?|oranges?|citrons?|fraises?|raisins?|kiwis?|melons?|pêches?|abricots?|cerises?|avocats?|tomates?|salades?|laitue|carottes?|courgettes?|poivrons?|oignons?|ail(?![a-zé])|échalotes?|patates?|concombres?|aubergines?|brocolis?|chou|épinards?|champignons?|poireaux?|radis|haricots? verts?|persil|basilic|coriandre|légumes?|fruits?",
  ],
  [
    "hygiene",
    "Hygiène et beauté",
    "dentifrice|brosse à dents|shampo|après-shampo|savon|gel douche|déodorant|rasoirs?|cotons?|mouchoirs?|papier toilette|couches?|crème solaire|crème hydratante|maquillage",
  ],
  [
    "frais",
    "Frais",
    "lait|beurre|crème|yaourts?|yogourts?|fromages?|œufs?|oeufs?|jambon|lardons?|saucisses?|charcuterie|emmental|comté|mozzarella|skyr|compotes?|pâte feuilletée|pâte brisée",
  ],
  [
    "viande",
    "Boucherie et poisson",
    "viande|bœuf|boeuf|steaks?|poulet|dinde|porc|veau|agneau|haché|poissons?|saumon|cabillaud|crevettes?|filets?",
  ],
  ["surgeles", "Surgelés", "surgelés?|glaces?|glaçons|frites|pizza surgelée|poêlée"],
  [
    "epicerie",
    "Épicerie",
    "pâtes|pates|riz|farine|sucre|sel(?![a-zé])|poivre|huile|vinaigre|moutarde|ketchup|mayonnaise|conserves?|thon|sauce|céréales?|biscuits?|chocolat|confiture|miel|pain|semoule|lentilles?|épices?|gâteaux?|chips|olives?|levure",
  ],
  [
    "maison",
    "Maison",
    "lessive|liquide vaisselle|éponges?|sacs? poubelle|essuie-tout|nettoyant|javel|ampoules?|piles?|papier alu|film|désodorisant|pastilles lave",
  ],
];
if (!Array.isArray(db.cats)) db.cats = DEFAULT_CATS.map(([id, name]) => ({ id, name }));
const CAT_WORDS = DEFAULT_CATS.map(([id, , words]) => [
  id,
  new RegExp("(^|[\\s'’-])(" + words + ")", "i"),
]);
// Rayon d’un article : celui déjà choisi pour le même article, sinon deviné, sinon aucun.
function guessCat(title) {
  const v = title.trim().toLocaleLowerCase();
  const known = db.goods.find((x) => x.title.toLocaleLowerCase() === v && x.cat !== undefined);
  if (known) return known.cat;
  const hit = CAT_WORDS.find(([id, re]) => re.test(v) && db.cats.some((c) => c.id === id));
  return hit ? hit[0] : "";
}
const catName = (id) => db.cats.find((c) => c.id === id)?.name || "Sans rayon";
function addGood(title, space, cat) {
  const v = title.trim();
  if (!v) return;
  const x = db.goods.find(
    (x) => x.space === space && x.title.toLocaleLowerCase() === v.toLocaleLowerCase(),
  );
  const c = cat ?? guessCat(v);
  if (x) Object.assign(x, { bought: false, cat: c });
  else db.goods.push({ id: db.next++, title: v, space, bought: false, times: 0, cat: c });
}
// Articles groupés par rayon, dans l’ordre des rayons ; « Sans rayon » à la fin.
function byCat(goods) {
  const order = [...db.cats.map((c) => c.id), ""];
  const groups = new Map(order.map((id) => [id, []]));
  for (const x of goods) {
    if (x.cat === undefined || !groups.has(x.cat)) x.cat = guessCat(x.title);
    groups.get(groups.has(x.cat) ? x.cat : "").push(x);
  }
  return [...groups].filter(([, xs]) => xs.length);
}
function removeGood(x) {
  if (!confirm("Supprimer « " + x.title + " » des courses et des suggestions " + x.space + " ?"))
    return;
  db.goods = db.goods.filter((item) => item !== x);
  finish();
}
let manageGoods = false;
function shopping() {
  const c = card("Ma liste de courses", "", "cart", "var(--green)");
  const input = field(c, "Article");
  input.placeholder = "Lait, pommes, lessive…";
  const r = put(c, "div", "", "row two");
  const cat = choices(r, "Rayon", [...db.cats.map((x) => [x.id, x.name]), ["", "Sans rayon"]], "");
  const sp = select(r, "Espace", SPACES, scope());
  let chosen = false;
  cat.onchange = () => (chosen = true);
  input.oninput = () => {
    if (!chosen) cat.value = guessCat(input.value);
  };
  const add = () => {
    if (!input.value.trim()) return input.focus();
    addGood(input.value, sp.value, cat.value);
    save();
    render();
    $("root").querySelector("input")?.focus();
  };
  input.onkeydown = (e) => e.key === "Enter" && add();
  const a = put(c, "div", "", "actions");
  ibtn(a, "plus", "Ajouter", add, "primary");
  ibtn(a, "tag", "Rayons", catsBox);
  btn(a, manageGoods ? "Terminé" : "Gérer", () => {
    manageGoods = !manageGoods;
    render();
  });
  const todo = db.goods.filter((x) => visible(x) && !x.bought);
  if (!todo.length) put(c, "p", "Liste vide.", "muted");
  for (const [id, xs] of byCat(todo)) {
    const g = put($("root"), "section", "", "aisle");
    const h = put(g, "h3");
    h.append(document.createTextNode(catName(id)));
    put(h, "small", String(xs.length), "count");
    for (const x of xs) {
      const line = put(g, "div", "", "item");
      const box = field(line, " " + x.title, false, "checkbox");
      box.parentNode.classList.add("grow");
      if (db.filter === "Tout") put(box.parentNode, "small", x.space, "muted");
      box.onchange = () => {
        x.bought = true;
        x.times++;
        finish();
      };
      round(line, "tag", "Rayon de « " + x.title + " »", () => goodBox(x));
      if (manageGoods) round(line, "trash", "Supprimer « " + x.title + " »", () => removeGood(x));
    }
  }
  const s = card("Déjà achetés", "", "refresh", "#475569");
  const suggestions = db.goods
    .filter((x) => visible(x) && x.bought)
    .sort((a, b) => b.times - a.times);
  if (!suggestions.length) put(s, "small", "Les articles cochés seront proposés ici.", "muted");
  for (const [id, xs] of byCat(suggestions)) {
    put(s, "small", catName(id), "muted group");
    const chips = put(s, "div", "", "chips wrap");
    for (const x of xs) {
      const pair = put(chips, "div", "", "chip-pair");
      btn(
        pair,
        "+ " + x.title,
        () => {
          x.bought = false;
          finish();
        },
        "chip",
      );
      if (manageGoods) round(pair, "trash", "Supprimer « " + x.title + " »", () => removeGood(x));
    }
  }
  const checkout = card("En caisse", "", "cart", "var(--green)");
  for (const [name, code, brand] of [
    ["Lidl Plus", db.lidlQr, "lidl"],
    ["Franprix", db.franprixBarcode, "franprix"],
  ]) {
    if (!/^data:image\/png;base64,/.test(code || "")) {
      if (brand === "lidl") appShortcut(checkout, "lidl", "Ouvrir Lidl Plus");
      continue;
    }
    const toggle = btn(checkout, "", () => show(!expanded), "store-card " + brand);
    const logo = put(toggle, "img", "", "store-logo");
    logo.src = brand + ".png";
    logo.alt = name;
    const scan = put(
      toggle,
      "img",
      "",
      "loyalty-qr " + (brand === "franprix" ? "franprix-barcode" : ""),
    );
    scan.src = code;
    scan.alt = "Carte " + name;
    let expanded = false;
    function show(open) {
      expanded = open;
      logo.hidden = open;
      scan.hidden = !open;
      toggle.classList.toggle("expanded", open);
      toggle.setAttribute("aria-expanded", String(open));
      toggle.setAttribute("aria-label", (open ? "Replier" : "Afficher") + " la carte " + name);
    }
    show(false);
    if (brand === "lidl") appShortcut(checkout, "lidl", "Ouvrir Lidl Plus");
  }
  ibtn(
    checkout,
    "open",
    "Google Pay · Wallet",
    () => {
      const result = Device.openApp("wallet");
      if (result === "store") toast("Google Wallet est disponible sur le Play Store.");
      else if (result) toast(result);
    },
    "primary",
  );
  save();
}
function goodBox(x) {
  const f = openBox(x.title);
  put(f, "p", "Rayon", "muted");
  const g = put(f, "div", "", "chips wrap");
  for (const c of [...db.cats, { id: "", name: "Sans rayon" }])
    btn(
      g,
      c.name,
      () => {
        for (const y of db.goods)
          if (y.title.toLocaleLowerCase() === x.title.toLocaleLowerCase()) y.cat = c.id;
        finish();
      },
      "chip" + ((x.cat || "") === c.id ? " active" : ""),
    );
  const a = put(f, "div", "", "actions");
  btn(a, "Gérer les rayons", catsBox);
  btn(a, "Oublier l’article", () => removeGood(x), "text");
  btn(a, "Fermer", closeBox, "text");
}
function catsBox() {
  const f = openBox("Rayons");
  put(f, "p", "Range-les dans l’ordre de ton magasin : la liste suivra cet ordre.", "muted");
  db.cats.forEach((c, i) => {
    const r = put(f, "div", "", "cat");
    const name = put(r, "input");
    name.value = c.name;
    name.setAttribute("aria-label", "Nom du rayon " + c.name);
    name.onchange = () => {
      const v = name.value.trim();
      if (v) c.name = v;
      else name.value = c.name;
      save();
    };
    const move = (to) => {
      if (to < 0 || to >= db.cats.length) return;
      db.cats.splice(to, 0, db.cats.splice(i, 1)[0]);
      save();
      catsBox();
    };
    round(r, "up", "Monter « " + c.name + " »", () => move(i - 1));
    round(r, "down", "Descendre « " + c.name + " »", () => move(i + 1));
    round(r, "trash", "Supprimer « " + c.name + " »", () => {
      if (
        !confirm(
          "Supprimer le rayon « " + c.name + " » ? Ses articles passent dans « Sans rayon ».",
        )
      )
        return;
      db.cats.splice(i, 1);
      for (const x of db.goods) if (x.cat === c.id) x.cat = "";
      save();
      catsBox();
    });
  });
  const n = field(f, "Nouveau rayon");
  n.placeholder = "Bio, Bébé, Animaux…";
  const a = put(f, "div", "", "actions");
  btn(
    a,
    "Ajouter le rayon",
    () => {
      const v = n.value.trim();
      if (!v) return n.focus();
      if (db.cats.some((c) => c.name.toLocaleLowerCase() === v.toLocaleLowerCase()))
        return toast("Ce rayon existe déjà");
      db.cats.push({ id: "c" + db.next++, name: v });
      save();
      catsBox();
    },
    "primary",
  );
  btn(a, "Terminé", finish, "text");
}
function listItems(p, x) {
  put(p, "small", "Enregistrement automatique", "muted");
  const copy = btn(p, "Copier des lignes…", () => {
    const dialog = openBox("Copier des éléments");
    const items = x.blocks.filter((it) => it.value.trim());
    const rows = items.map((it) => field(dialog, it.value, false, "checkbox"));
    const confirmCopy = btn(
      dialog,
      "Copier",
      () => {
        Device.copy(
          items
            .filter((_, i) => rows[i].checked)
            .map((it) => it.value)
            .join("\n"),
        );
        closeBox();
      },
      "primary",
    );
    confirmCopy.disabled = true;
    for (const checkbox of rows)
      checkbox.onchange = () => {
        confirmCopy.disabled = !rows.some((row) => row.checked);
      };
    btn(dialog, "Annuler", closeBox);
  });
  copy.disabled = !x.blocks.length;
  for (const it of x.blocks) {
    const box = field(p, " " + it.value, it.done, "checkbox");
    box.onchange = () => {
      it.done = box.checked;
      save();
    };
    const label = box.parentNode;
    let held = false;
    label.onpointerdown = () => {
      held = false;
    };
    label.addEventListener(
      "click",
      (e) => {
        if (held) {
          e.preventDefault();
          e.stopPropagation();
        }
      },
      true,
    );
    longPress(label, () => {
      held = true;
      const f = openBox("Modifier l’élément");
      const edit = field(f, "Texte", it.value);
      edit.oninput = () => {
        if (edit.value.trim()) {
          it.value = edit.value.trim();
          save();
          label.firstChild.textContent = " " + it.value;
        }
      };
      btn(f, "Copier cette ligne", () => {
        Device.copy(it.value);
        closeBox();
      });
      btn(f, "Supprimer", () => {
        if (confirm("Supprimer cet élément ?")) {
          x.blocks = x.blocks.filter((v) => v !== it);
          finish();
        }
      });
      btn(f, "Fermer", finish);
    });
  }
  const i = field(p, "Nouvel élément");
  i.id = "new-list-item";
  let draft;
  i.oninput = () => {
    const title = i.value.trim();
    if (!title) {
      if (draft) x.blocks = x.blocks.filter((it) => it !== draft);
      draft = null;
    } else {
      if (!draft) {
        draft = { type: "case", value: title, done: false };
        x.blocks.push(draft);
      }
      draft.value = title;
    }
    copy.disabled = !x.blocks.length;
    save();
  };
  const next = () => {
    if (draft) {
      render();
      $("new-list-item")?.focus();
    }
  };
  i.onkeydown = (e) => {
    if (e.key === "Enter") {
      e.preventDefault();
      next();
    }
  };
  btn(p, "Ligne suivante", next);
}
function documentAdded(id, name, space) {
  if (!db.docs.some((x) => x.id === id)) db.docs.unshift({ id, name, space });
  finish();
  toast("Document enregistré");
}
function documents() {
  const c = card("Mes documents");
  const s = select(c, "Ranger dans", SPACES, scope());
  btn(c, "+ Enregistrer un document", () => Device.pickDoc(s.value), "primary");
  for (const d of db.docs.filter(visible)) {
    const r = put(c, "div", "", "entry");
    btn(r, d.name, () => Device.openDoc(d.id));
    btn(r, d.space, () =>
      chooseSpace(d.space, (next) => {
        d.space = next;
      }),
    );
    btn(r, "Supprimer", () => {
      if (!confirm("Supprimer « " + d.name + " » de l’application ?")) return;
      Device.deleteDoc(d.id);
      db.docs = db.docs.filter((x) => x !== d);
      finish();
    });
  }
}
// Chrono : chronomètre (tenu par la page : heure de départ et temps cumulé, gardés dans
// localStorage, il continue Yellow fermé) et minuteur (tenu par Android, Countdown.java : il sonne
// même Yellow fermé, sans compter comme prochain réveil du téléphone).
let chronoMode = "Chronomètre",
  chronoFrame = 0,
  timerLate = 0;
function chronoState() {
  try {
    const s = JSON.parse(localStorage.getItem("chrono") || "{}");
    return { start: +s.start || 0, acc: +s.acc || 0, laps: Array.isArray(s.laps) ? s.laps : [] };
  } catch {
    return { start: 0, acc: 0, laps: [] };
  }
}
function chronoSave(s) {
  try {
    localStorage.setItem("chrono", JSON.stringify(s));
  } catch {
    toast("Stockage plein : chronomètre non enregistré");
  }
  render();
}
const chronoElapsed = (s) => s.acc + (s.start ? Date.now() - s.start : 0);
// « 02:03,45 » (centièmes) ou « 1:02:03 » ; sans centièmes, « 2:03 ».
function clockText(ms, cents = true) {
  ms = Math.max(0, Math.floor(ms));
  const h = Math.floor(ms / 3600000),
    m = Math.floor(ms / 60000) % 60,
    s = Math.floor(ms / 1000) % 60;
  return (
    (h ? h + ":" + pad2(m) : cents ? pad2(m) : String(m)) +
    ":" +
    pad2(s) +
    (cents ? "," + pad2(Math.floor(ms / 10) % 100) : "")
  );
}
function timerInfo() {
  try {
    return JSON.parse(Device.timer() || "{}");
  } catch {
    return {};
  }
}
function chronoPage() {
  const c = card(chronoMode, "", chronoMode === "Minuteur" ? "bell" : "timer", "var(--blue)");
  c.id = "chrono";
  const seg = put(c, "div", "", "segmented");
  for (const m of ["Chronomètre", "Minuteur"])
    btn(
      seg,
      m,
      () => {
        chronoMode = m;
        render();
      },
      chronoMode === m ? "active" : "",
    );
  cancelAnimationFrame(chronoFrame);
  clearTimeout(timerLate);
  if (chronoMode === "Minuteur") timerCard(c);
  else stopwatchCard(c);
}
// Écart entre deux tours : « +1,23 s », « −0,45 s », « +1:02,30 » au-delà d’une minute.
function gapText(ms) {
  const sign = ms > 0 ? "+" : ms < 0 ? "−" : "±",
    a = Math.abs(ms);
  return (
    sign +
    (a >= 60000 ? clockText(a).replace(/^0/, "") : (a / 1000).toFixed(2).replace(".", ",") + " s")
  );
}
// Tours et splits copiés en texte (un tour par ligne).
function copyLaps(marks) {
  const lines = marks.map((v, i) => {
    const t = v - (i ? marks[i - 1] : 0);
    return "Tour " + (i + 1) + " · " + clockText(t) + " · split " + clockText(v);
  });
  Device.copy(lines.join("\n"));
  toast("Temps copiés");
}
function stopwatchCard(c) {
  const s = chronoState();
  const t = put(c, "strong", clockText(chronoElapsed(s)), "chrono-time");
  t.setAttribute("role", "timer");
  const a = put(c, "div", "", "actions chrono-actions");
  if (s.start) {
    btn(a, "Tour", () => {
      const x = chronoState();
      x.laps.push(chronoElapsed(x));
      chronoSave(x);
    });
    btn(
      a,
      "Pause",
      () => {
        const x = chronoState();
        chronoSave({ ...x, acc: chronoElapsed(x), start: 0 });
      },
      "primary",
    );
  } else if (s.acc) {
    btn(a, "Réinitialiser", () => chronoSave({ start: 0, acc: 0, laps: [] }));
    btn(a, "Reprendre", () => chronoSave({ ...chronoState(), start: Date.now() }), "primary");
  } else
    ibtn(
      a,
      "play",
      "Démarrer",
      () => chronoSave({ start: Date.now(), acc: 0, laps: [] }),
      "primary",
    );
  // Tours : temps du tour, écart avec le tour précédent et split (temps cumulé au tour).
  let lap = null,
    split = null;
  if (s.laps.length) {
    const box = put(c, "div", "", "chrono-laps");
    box.setAttribute("role", "table");
    const laps = s.laps.map((v, i) => v - (i ? s.laps[i - 1] : 0));
    const many = laps.length > 1,
      best = Math.min(...laps),
      worst = Math.max(...laps);
    const row = (cls, cells) => {
      const r = put(box, "div", "", "chrono-lap" + cls);
      r.setAttribute("role", "row");
      return cells.map(([text, k]) => {
        const x = put(r, "span", text, k || "");
        x.setAttribute("role", cls === " head" ? "columnheader" : "cell");
        return x;
      });
    };
    row(" head", [["Tour"], ["Temps du tour"], ["Écart"], ["Split"]]);
    const e = chronoElapsed(s);
    [, lap, , split] = row("", [
      ["Tour " + (s.laps.length + 1)],
      [clockText(e - s.laps.at(-1))],
      ["en cours", "muted"],
      [clockText(e), "muted"],
    ]);
    for (let i = laps.length - 1; i >= 0; i--) {
      const mark = many && laps[i] === best ? " best" : many && laps[i] === worst ? " worst" : "";
      const d = i ? laps[i] - laps[i - 1] : null;
      row(mark, [
        ["Tour " + (i + 1)],
        [clockText(laps[i])],
        [d == null ? "–" : gapText(d), d > 0 ? "slower" : d < 0 ? "faster" : ""],
        [clockText(s.laps[i])],
      ]);
    }
    btn(c, "Copier les temps", () => copyLaps(s.laps), "text");
  }
  if (!s.start) return;
  const step = () => {
    if (!t.isConnected) return;
    const e = chronoElapsed(s);
    t.textContent = clockText(e);
    if (lap) lap.textContent = clockText(e - s.laps.at(-1));
    if (split) split.textContent = clockText(e);
    chronoFrame = requestAnimationFrame(step);
  };
  chronoFrame = requestAnimationFrame(step);
}
const TIMER_PRESETS = [
  ["1 min", 1],
  ["3 min", 3],
  ["5 min", 5],
  ["10 min", 10],
  ["15 min", 15],
  ["20 min", 20],
  ["30 min", 30],
  ["45 min", 45],
  ["1 h", 60],
];
function timerCard(c) {
  const t = timerInfo();
  const now = Date.now();
  if (t.end > now || t.left > 0) {
    const running = t.end > now;
    const leftNow = () => (running ? t.end - Date.now() : t.left);
    const show = (ms) => clockText(Math.ceil(ms / 1000) * 1000, false);
    if (t.label) put(c, "strong", t.label, "chrono-sub");
    const el = put(c, "strong", show(leftNow()), "chrono-time");
    el.setAttribute("role", "timer");
    put(c, "small", running ? "Sonne à " + hh(hour(t.end)) : "En pause", "muted chrono-sub");
    const fill = put(put(c, "div", "", "timer-bar"), "span");
    const width = () =>
      Math.max(0, Math.min(100, (100 * leftNow()) / (t.total || leftNow()))) + "%";
    fill.style.width = width();
    const a = put(c, "div", "", "actions chrono-actions");
    btn(a, "Annuler", () => {
      Device.timerCancel();
      render();
    });
    if (running) {
      btn(a, "+1 min", () => {
        const error = Device.timerStart(
          JSON.stringify({ ms: t.end - Date.now() + 60000, label: t.label || "" }),
        );
        if (error) toast(error);
        render();
      });
      btn(
        a,
        "Pause",
        () => {
          Device.timerPause();
          render();
        },
        "primary",
      );
      const step = () => {
        if (!el.isConnected) return;
        const left = leftNow();
        if (left <= 0) {
          el.textContent = "0:00";
          timerLate = setTimeout(() => el.isConnected && render(), 1500);
          return;
        }
        el.textContent = show(left);
        fill.style.width = width();
        chronoFrame = requestAnimationFrame(step);
      };
      chronoFrame = requestAnimationFrame(step);
    } else
      btn(
        a,
        "Reprendre",
        () => {
          Device.timerResume();
          render();
        },
        "primary",
      );
  } else {
    put(
      c,
      "p",
      "Il sonne même si Yellow est fermé, avec la sonnerie d’alarme du téléphone.",
      "muted",
    );
    const total = t.total > 0 ? Math.round(t.total / 1000) * 1000 : 300000;
    const chips = put(c, "div", "", "chips");
    const box = put(c, "div", "", "timer-fields");
    const h = field(box, "Heures", Math.floor(total / 3600000), "number"),
      m = field(box, "Minutes", Math.floor(total / 60000) % 60, "number"),
      s = field(box, "Secondes", Math.floor(total / 1000) % 60, "number");
    for (const [i, max] of [
      [h, 23],
      [m, 59],
      [s, 59],
    ])
      Object.assign(i, { min: 0, max, inputMode: "numeric" });
    for (const [l, min] of TIMER_PRESETS)
      btn(
        chips,
        l,
        () => {
          h.value = Math.floor(min / 60);
          m.value = min % 60;
          s.value = 0;
        },
        "chip",
      );
    const label = field(c, "Nom (facultatif)", t.label || "");
    label.placeholder = "Pâtes, lessive, sieste…";
    label.maxLength = 40;
    const a = put(c, "div", "", "actions");
    ibtn(
      a,
      "play",
      "Démarrer",
      () => {
        const ms = ((+h.value || 0) * 3600 + (+m.value || 0) * 60 + (+s.value || 0)) * 1000;
        if (!(ms >= 1000)) return toast("Choisis une durée");
        const error = Device.timerStart(JSON.stringify({ ms, label: label.value.trim() }));
        if (error) return toast(error);
        toast("Minuteur lancé : " + clockText(ms, false));
        render();
      },
      "primary",
    );
  }
  if (t.exact === false)
    wakeWarn(c, "Alarmes exactes refusées : le minuteur peut sonner en retard.", "exact");
  if (t.notifications === false)
    wakeWarn(
      c,
      "Notifications de Yellow bloquées : l’écran du minuteur ne peut pas s’afficher.",
      "notifications",
    );
}
// Onglet Outils : courses, notes, documents, coffre, temps d’écran, sauvegarde, comptes.
function tools() {
  if (sub === "Note rapide") return noteEditor();
  if (sub === "Courses") return shopping();
  if (sub === "Documents") return documents();
  if (sub === "Sauvegarde") return backupPage();
  if (sub === "Notes") return notesPage();
  if (sub === "Temps d’écran") return activity();
  const h = card("Mes outils", "", "list", "var(--blue)");
  const g = put(h, "div", "", "tools");
  for (const [l, ic, color, fn, theme] of [
    ["Courses", "cart", "var(--green)", () => go("Outils", "Courses")],
    ["Notes", "note", "var(--accent-ink)", () => go("Outils", "Notes")],
    ["Documents", "doc", "var(--orange)", () => go("Outils", "Documents")],
    ["Coffre", "lock", "#475569", () => Device.vault()],
    ["Chrono", "timer", "var(--blue)", () => go("Réveil", "Chrono")],
    ["Temps d’écran", "chart", "var(--blue)", () => go("Outils", "Temps d’écran")],
    ["Sauvegarde", "cloud", "var(--violet)", () => go("Outils", "Sauvegarde")],
    ["Comptes", "link", "var(--pink)", () => go("Comptes")],
  ]) {
    const t = btn(g, "", fn, theme ? "tool theme-" + theme : "tool");
    badge(t, ic, color);
    put(t, "span", l);
  }
}
function notesPage() {
  const c = card("Mes notes", "", "note", "var(--accent-ink)");
  ibtn(c, "plus", "Nouvelle note", chooseNoteType, "primary");
  const notes = db.notes.filter(visible);
  const wall = put(c, "div", "", "notes-feed");
  for (const n of notes) {
    if (n.kind === "sticky") {
      postIt(wall, n);
      continue;
    }
    const b = btn(wall, "", () => editNote(n), "note-row");
    noteHold(b, n);
    put(b, "strong", n.title || "Sans titre");
    const text =
      n.kind === "list"
        ? n.blocks.filter((it) => it.done).length + " / " + n.blocks.length + " cochés"
        : noteText(n);
    if (text) put(b, "span", text, "note-preview");
    put(b, "small", NOTE_TYPES[n.kind] + " · " + n.space, "muted");
  }
  if (!notes.length) put(c, "p", "Aucune note.", "muted");
}
// Onglet Agenda : les tâches, puis le calendrier du mois (rendez-vous des agendas du téléphone,
// dont les tâches datées écrites dans Google Agenda).
function agendaPage() {
  tasksCard();
  monthlyCalendar();
}
function tasksCard() {
  const c = card("Mes tâches", "", "check", "var(--violet)");
  ibtn(c, "plus", "Nouvelle tâche", () => taskForm(), "primary");
  const xs = activeItems()
    .filter((x) => x.kind === "task" || x.task)
    .sort((a, b) => 2 * b.important + b.urgent - (2 * a.important + a.urgent) || b.id - a.id);
  for (const x of xs) {
    const r = put(c, "div", "", "task");
    round(r, "circle", "Terminer « " + x.title + " »", () => done(x), "tick");
    const b = btn(r, "", () => openTask(x.id), "task-body");
    put(b, "span", x.title || "Sans titre");
    const meta = put(b, "span", "", "row");
    put(meta, "span", x.space, "tag");
    if (x.urgent) put(meta, "span", "Urgent", "tag urgent");
    if (x.important) put(meta, "span", "Important", "tag important");
    if (x.reminder)
      put(
        meta,
        "small",
        pretty(x.reminder) + (x.repeat ? " · " + repeatLabel(x.repeat) : ""),
        "muted",
      );
  }
  if (!xs.length) put(c, "p", "Aucune tâche en cours.", "muted");
  if (gcalOn())
    put(c, "small", "Tâches datées aussi dans « " + (gcal.name || "Agenda") + " »", "muted");
  else btn(c, "Mettre mes tâches datées dans Google Agenda", gcalSetup, "text");
  const completed = db.items.filter((x) => x.done && visible(x));
  if (completed.length) {
    const p = card("Terminées · " + completed.length, "", "done", "var(--green)");
    for (const x of completed.slice(-15).reverse())
      btn(
        p,
        "Rouvrir · " + x.title,
        () => {
          x.done = false;
          x.reminder = "";
          x.repeat = "";
          finish();
        },
        "text",
      );
  }
}
function activity() {
  const c = card("Temps d’écran", "", "chart", "var(--blue)");
  const seg = put(c, "div", "", "segmented");
  for (const n of [1, 7])
    btn(
      seg,
      n === 1 ? "Aujourd’hui" : "7 jours",
      () => {
        period = n;
        render();
      },
      n === period ? "active" : "",
    );
  const usage = JSON.parse(Device.usage(period));
  if (!usage) {
    put(c, "p", "Autorise Yellow à consulter les statistiques d’utilisation d’Android.");
    ibtn(c, "link", "Ouvrir les réglages", () => Device.access("usage"), "primary");
    return;
  }
  usage.sort((a, b) => b[1] - a[1]);
  const total = usage.reduce((t, x) => t + x[1], 0);
  const k = put(c, "div", "", "kpi");
  put(k, "small", period === 1 ? "Aujourd’hui" : "Sur 7 jours");
  put(k, "strong", hm(total / 60000));
  for (const [title, ms] of usage.slice(0, 15)) {
    const r = put(c, "div", "", "usage");
    const top = put(r, "div", "", "row spread");
    put(top, "span", title);
    put(top, "small", Math.round(ms / 60000) + " min", "muted");
    meter(r, ms / usage[0][1], "var(--blue)");
  }
}
const QUOTES = [
  "Un petit pas aujourd’hui ouvre un chemin pour demain.",
  "Le temps consacré à l’essentiel se retrouve dans la journée.",
  "Une idée prend forme dès le premier geste.",
  "Laisse une place à ce qui te rend curieux.",
  "Commence là où tu es, avec ce que tu as.",
  "La patience donne de la force aux petites habitudes.",
  "Aujourd’hui, une seule chose bien faite peut suffire.",
  "Le progrès se mesure aussi aux efforts discrets.",
  "Accorde à ton prochain pas toute ton attention.",
  "Une pause éclaire parfois la prochaine décision.",
  "Choisis ce qui compte, puis donne-lui du temps.",
  "Une question simple peut ouvrir une nouvelle voie.",
  "Chaque journée offre une occasion d’apprendre.",
  "Garde de la place pour les bonnes surprises.",
];
// Fonds légers par thème (mêmes valeurs que --wake-bg, --mail-bg… dans style.css).
const THEME_BG = { wake: "#fff6d9", mt5: "#e9f1ff", health: "#e6f5eb", mail: "#fff0e2" };
function render() {
  gcalInfo();
  advanceRepeats();
  accts = accounts();
  $("root").replaceChildren();
  // Pages à thème : Réveil sur fond jaune léger, Mails sur fond orange léger, barre d’état assortie.
  const theme = page === "Réveil" && !sub ? "wake" : page === "Mails" ? "mail" : "";
  const html = document.documentElement;
  if (html.dataset.theme !== theme) {
    html.dataset.theme = theme;
    html.classList.toggle("wake-tab", theme === "wake");
    html.classList.toggle("mail-tab", theme === "mail");
    try {
      Device.statusColor?.(THEME_BG[theme] || "#f4f4f6");
    } catch {}
  }
  $("filter").replaceChildren();
  $("nav").replaceChildren();
  $("back").replaceChildren();
  $("actions").replaceChildren();
  const now = new Date();
  $("date").textContent = now.toLocaleDateString("fr-FR", {
    weekday: "long",
    day: "numeric",
    month: "long",
  });
  const greeting = now.getHours() >= 18 || now.getHours() < 4 ? "Bonsoir" : "Bonjour";
  const homePage = !sub && page === "Aujourd’hui";
  $("heading").textContent = sub || (homePage ? greeting + " Julien" : page);
  const day = Math.floor(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()) / 86400000);
  $("quote").hidden = !homePage;
  $("quote").textContent = homePage ? QUOTES[day % QUOTES.length] : "";
  if (sub || page === "Comptes") round($("back"), "back", "Retour", back);
  if (page === "Aujourd’hui" || page === "Mails") {
    if (accts.mail.length || accts.relay.paired || accts.v10.configured)
      round($("actions"), "refresh", "Tout relever", () => syncNow(), syncing ? "spin" : "");
    const k = round($("actions"), "link", "Comptes connectés", () => go("Comptes"));
    if (accts.mail.some((a) => a.error) || accts.v10.error) k.classList.add("dot");
  }
  // Filtre Tout / Pro / Perso, là où il y a des tâches, des mails, des notes, des courses ou des
  // documents à trier. Onglet Réveil : réveils ou chrono.
  if (page === "Réveil") {
    const seg = put($("filter"), "div", "", "segmented");
    for (const [label, s] of [
      ["Réveils", ""],
      ["Chrono et minuteur", "Chrono"],
    ])
      btn(seg, label, () => go("Réveil", s), sub === s ? "active" : "");
  } else if (
    ["Aujourd’hui", "Agenda", "Mails"].includes(page) ||
    (page === "Outils" && ["Courses", "Notes", "Documents"].includes(sub))
  ) {
    const seg = put($("filter"), "div", "", "segmented");
    for (const v of ["Tout", ...SPACES])
      btn(
        seg,
        v,
        () => {
          db.filter = v;
          save();
          render();
        },
        db.filter === v ? "active" : "",
      );
  }
  for (const [p, ic] of PAGES) {
    const b = btn($("nav"), "", () => go(p), page === p ? "active" : "");
    const pill = put(b, "span", "", "pill");
    pill.append(icon(ic));
    put(b, "span", p === "Aujourd’hui" ? "Accueil" : p);
  }
  if (page === "Aujourd’hui") home();
  else if (page === "Mails") mails();
  else if (page === "Agenda") agendaPage();
  else if (page === "Réveil") sub === "Chrono" ? chronoPage() : alarmPage();
  else if (page === "Comptes") accountsPage();
  else tools();
}
// Barre du bas : Accueil, Agenda (tâches et calendrier), Mails, Réveil (réveils, chrono et
// minuteur), Outils (courses, notes, documents, coffre, temps d’écran, sauvegarde, comptes).
const PAGES = [
  ["Aujourd’hui", "home"],
  ["Agenda", "calendar"],
  ["Mails", "mail"],
  ["Réveil", "alarm"],
  ["Outils", "list"],
];
function backupPage() {
  const c = card("Sauvegarde chiffrée");
  put(
    c,
    "p",
    "Exporte tes tâches, mails importés, notes, photos, listes et documents dans un fichier " +
      "protégé par un mot de passe. Range-le hors du téléphone (Drive, ordinateur) : il permet " +
      "de tout retrouver après une réinstallation ou sur un nouveau téléphone.",
  );
  put(
    c,
    "small",
    db.lastBackup
      ? "Dernière sauvegarde : " + new Date(db.lastBackup).toLocaleDateString("fr-FR")
      : "Aucune sauvegarde pour l’instant.",
  );
  btn(c, "Exporter une sauvegarde", exportBackup, "primary");
  btn(c, "Importer une sauvegarde (.yab)", () => importBackup());
  const n = card("Non inclus");
  put(
    n,
    "p",
    "Le coffre (lié à la sécurité de ce téléphone) et les clés API (Claude, Muse) ne sont pas sauvegardés. " +
      "Sans le mot de passe, la sauvegarde est illisible : personne ne peut le retrouver.",
  );
}
function exportBackup() {
  const f = openBox("Exporter une sauvegarde");
  const pw = field(f, "Mot de passe (8 caractères minimum)", "", "password");
  const again = field(f, "Confirme le mot de passe", "", "password");
  btn(
    f,
    "Choisir où enregistrer",
    async () => {
      if (pw.value.length < 8) return toast("Mot de passe de 8 caractères minimum");
      if (pw.value !== again.value) return toast("Les mots de passe diffèrent");
      try {
        const payload = {
          app: "yellow-assistant",
          version: 1,
          exported: new Date().toISOString(),
          db,
          photos: await exportPhotos(),
        };
        Device.backup(
          pw.value,
          JSON.stringify(payload),
          JSON.stringify([
            ...new Set([
              ...db.docs.map((d) => d.id),
              ...db.notes.flatMap((n) =>
                n.blocks.filter((b) => b.type === "audio").map((b) => b.id),
              ),
            ]),
          ]),
        );
        closeBox();
        toast("Chiffrement en cours…");
      } catch {
        toast("Préparation de la sauvegarde impossible");
      }
    },
    "primary",
  );
  btn(f, "Annuler", closeBox);
}
function backupDone(ok, message) {
  if (ok) {
    db.lastBackup = Date.now();
    save();
    render();
    toast("Sauvegarde enregistrée");
  } else if (message) toast(message);
}
function importBackup(sharedName = "") {
  const f = openBox("Restaurer une sauvegarde");
  put(f, "p", "Les données actuelles de l’application seront remplacées par celles du fichier.");
  if (sharedName) put(f, "p", sharedName);
  const pw = field(f, "Mot de passe de la sauvegarde", "", "password");
  btn(
    f,
    sharedName ? "Importer et remplacer" : "Choisir le fichier .yab",
    () => {
      if (!pw.value) return pw.focus();
      if (sharedName) Device.restoreShared(pw.value);
      else Device.restore(pw.value);
      closeBox();
      toast("Déchiffrement en cours…");
    },
    "primary",
  );
  btn(f, "Annuler", closeBox);
}
function restoreFailed(message) {
  if (message) toast(message);
}
async function restoreReady() {
  try {
    const payload = JSON.parse(Device.restoredData());
    if (payload.app !== "yellow-assistant" || !payload.db || !Array.isArray(payload.db.items))
      throw 0;
    await importPhotos(payload.photos || []);
    localStorage.setItem("jour-v1", JSON.stringify(payload.db));
    for (const x of payload.db.items)
      if (x.reminder && !x.done && !x.trash) {
        let when = new Date(x.reminder);
        if (x.repeat && when <= new Date()) when = nextOccurrence(when, x.repeat);
        if (when > new Date()) Device.alarm(x.id, when.getTime(), x.title, x.repeat || "");
      }
    location.reload();
  } catch {
    toast("Sauvegarde illisible : rien n’a été modifié");
  }
}
async function exportPhotos() {
  const dbi = await photos();
  const [keys, blobs] = await Promise.all(
    ["getAllKeys", "getAll"].map(
      (method) =>
        new Promise((ok, no) => {
          const req = dbi.transaction("images").objectStore("images")[method]();
          req.onsuccess = () => ok(req.result);
          req.onerror = no;
        }),
    ),
  );
  const out = [];
  for (let i = 0; i < keys.length; i++)
    out.push({
      id: keys[i],
      data: await new Promise((ok, no) => {
        const reader = new FileReader();
        reader.onload = () => ok(reader.result);
        reader.onerror = no;
        reader.readAsDataURL(blobs[i]);
      }),
    });
  return out;
}
async function importPhotos(list) {
  const dbi = await photos();
  await new Promise((ok, no) => {
    const tx = dbi.transaction("images", "readwrite");
    const store = tx.objectStore("images");
    store.clear();
    for (const { id, data } of list) {
      const [head, body] = String(data).split(",");
      const type = (head.match(/^data:([^;,]*)/) || [])[1] || "application/octet-stream";
      const bin = atob(body || "");
      const bytes = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
      store.put(new Blob([bytes], { type }), id);
    }
    tx.oncomplete = ok;
    tx.onerror = no;
    tx.onabort = no;
  });
}
// ---- Comptes connectés et relève automatique ------------------------------------------
let accts = { mail: [], relay: {}, v10: {}, health: {}, calendar: false, claude: false };
let healthData = null,
  healthAsked = 0,
  syncing = false,
  syncQuiet = false,
  lastSync = 0,
  syncToken = "";
function accounts() {
  try {
    const a = JSON.parse(Device.accounts() || "{}");
    return {
      mail: a.mail || [],
      relay: a.relay || {},
      v10: a.v10 || {},
      health: a.health || {},
      calendar: !!a.calendar,
      claude: !!a.claude,
      background: a.background,
    };
  } catch {
    return { mail: [], relay: {}, v10: {}, health: {}, calendar: false, claude: false };
  }
}
// Importe dans Yellow les mails relevés, le dernier bilan MT5 et les données de santé.
function pull() {
  let changed = false;
  try {
    const list = JSON.parse(Device.mails(db.mailSeq || 0) || "[]");
    if (list.length) {
      const top = Math.max(...list.map((m) => m.seq));
      // Numéros remis à zéro (sauvegarde restaurée sur un autre téléphone) : on repart du haut.
      db.mailSeq = list.some((m) => m.seq <= (db.mailSeq || 0))
        ? top
        : Math.max(db.mailSeq || 0, top);
      changed = true;
    }
    for (const m of list) {
      if (db.items.some((x) => x.mailId === m.id)) continue;
      const x = {
        id: db.next++,
        kind: "mail",
        mailId: m.id,
        source: m.provider,
        account: m.email,
        space: db.accounts[m.provider + " " + m.email] || m.space || "Perso",
        title: m.subject,
        from: m.from,
        address: m.address,
        body: m.snippet,
        fresh: !m.seen,
        time: m.date,
      };
      const s = state(x);
      const rule = db.rules[JSON.stringify([x.source, x.account, x.title])];
      Object.assign(x, s, {
        important: rule !== undefined ? rule : s.important || (m.important && !s.promo),
      });
      db.items.push(x);
    }
    // Les vieux mails sans suite sont oubliés pour garder l’application légère.
    const mailsOnly = db.items.filter((x) => x.mailId && !x.task && !x.important);
    if (mailsOnly.length > 400) {
      const drop = new Set(
        mailsOnly.sort((a, b) => a.time - b.time).slice(0, mailsOnly.length - 400),
      );
      db.items = db.items.filter((x) => !drop.has(x));
    }
  } catch {}
  try {
    const r = JSON.parse(Device.mt5() || "null");
    if (r && r.t && (!db.metrics.MT5 || db.metrics.MT5.time < r.t * 1000)) {
      db.metrics.MT5 = {
        auto: r,
        time: r.t * 1000,
        source: r.src === "v10" ? "MT5 · ClaudeV10" : "MT5 · automatique",
        values:
          r.src === "v10"
            ? [r.balText || r.eqText || "", r.dayText || "", r.openText || "", String(r.pos || 0)]
            : [money(r.bal, r.cur), signed(r.day, r.cur), signed(r.open, r.cur), String(r.pos)],
      };
      changed = true;
    }
  } catch {}
  try {
    healthData = JSON.parse(Device.health() || "null");
  } catch {}
  if (changed) save();
  else syncWidget();
}
// Santé : nouvelle lecture de Health Connect si la dernière a plus de maxAge (Yellow à l’écran).
function healthNow(maxAge) {
  const now = Date.now();
  if (!accts.health?.granted || now - healthAsked < 60000) return;
  if (healthData && now - healthData.read < maxAge) return;
  healthAsked = now;
  Device.healthRefresh("");
}
// Ce que montre la carte Santé (l’heure de lecture mise à part).
function healthShown() {
  return healthData ? JSON.stringify({ ...healthData, read: 0 }) : "";
}
function syncNow(quiet) {
  if (syncing) return;
  syncing = true;
  syncQuiet = !!quiet;
  lastSync = Date.now();
  syncToken = String(Date.now());
  Device.sync(syncToken);
  if (!quiet) healthNow(0);
  if (!quiet) {
    toast("Relève en cours…");
    render();
  }
}
// Bilan MT5 seul, sans attendre les mails : à l’ouverture puis chaque minute, Yellow à l’écran.
let mt5Syncing = false,
  lastMt5 = 0,
  mt5Token = "";
function mt5Now() {
  const now = Date.now();
  if (mt5Syncing && now - lastMt5 < 90000) return;
  if (!accts.relay?.paired && !accts.v10?.configured) return;
  if (!Device.mt5Sync) return;
  mt5Syncing = true;
  lastMt5 = now;
  mt5Token = "m" + now;
  Device.mt5Sync(mt5Token);
}
// Ce que montrent la tuile et la carte MT5 (l’heure de relève mise à part) : bilan principal et,
// sans tableau, bilan YellowBrief reçu par ntfy.
function mt5Shown() {
  const r = db.metrics.MT5?.auto;
  const y = accts.relay?.report;
  const q = realAccount();
  if (!r && !y && !q) return "";
  const late = (x, ms) => !!x && Date.now() - x.t * 1000 > ms;
  return JSON.stringify([
    ...(r ? [r.pos, r.open, r.openText, r.day, r.dayText, r.bal, r.balText, r.eq, r.eqText] : []),
    ...(r ? [r.week, r.weekText, r.dayLiveText, r.gainDay, r.dd, r.pause, hbLate(r.hbAge)] : []),
    ...(r ? [r.acctDay, r.acctWeek, r.basketDay, r.basketWeek, r.acctTracked, r.acctNote] : []),
    ...(y ? [y.t, y.day, y.week, y.bal, y.eq, y.open, y.pos] : []),
    ...(q ? [q.t, q.bal, q.eq, q.open, q.pos, q.day, q.week, q.alert, q.server] : []),
    accts.v10?.realError,
    late(r, V10_LATE_MS),
    late(y, 45 * 60000),
    accts.v10?.error,
    accts.relay?.error,
  ]);
}
// Âge des bilans : « Mis à jour il y a 2 min », ou par source si YellowBrief complète ClaudeV10.
function mt5Age() {
  const r = db.metrics.MT5?.auto;
  if (!r) return "";
  if (r.src === "v10" && (r.acctTracked || Number.isFinite(r.acctDay)))
    return "Mis à jour " + ago(r.t * 1000);
  const y = r.src === "v10" ? accts.relay?.report : null;
  if (!y) return "Mis à jour " + ago(r.t * 1000);
  return "Claude V10 relevé " + ago(r.t * 1000) + " · YellowBrief " + ago(y.t * 1000);
}
function mt5Synced(t) {
  if (t !== mt5Token) return;
  mt5Syncing = false;
  const before = mt5Shown();
  pull();
  accts = accounts();
  if (tsCheck) {
    tsCheck = false;
    toast(
      accts.v10?.error
        ? "Tableau toujours injoignable : ouvre Tailscale pour vérifier"
        : "Tableau ClaudeV10 joignable",
    );
  }
  if (mt5Shown() === before) {
    if ($("mt5-age")) $("mt5-age").textContent = mt5Age();
    return;
  }
  // Pas de redessin pendant une saisie ni volet ouvert : la page suivante l’affichera.
  const el = document.activeElement;
  const typing = el && /^(INPUT|TEXTAREA|SELECT)$/.test(el.tagName);
  if (page === "Aujourd’hui" && !$("dialog").open && !typing) render();
}
function synced(t) {
  if (t !== syncToken) return;
  syncing = false;
  pull();
  if (!$("dialog").open) render();
  const errors = accounts().mail.filter((a) => a.error);
  if (errors.length && !syncQuiet) toast(errors[0].email + " : " + errors[0].error);
  else if (!syncQuiet) toast("Relève terminée");
}
function healthReady(t, error) {
  // Relève automatique (t vide) : silencieuse, et la page n’est redessinée que si les données
  // affichées changent (jamais pendant une saisie ni volet ouvert).
  if (error && t) toast(error);
  const before = healthShown();
  try {
    healthData = JSON.parse(Device.health() || "null");
  } catch {}
  if (t) {
    if (!$("dialog").open) render();
    return;
  }
  if (healthShown() === before) {
    if ($("health-age") && healthData) $("health-age").textContent = healthAge(healthData);
    return;
  }
  const el = document.activeElement;
  const typing = el && /^(INPUT|TEXTAREA|SELECT)$/.test(el.tagName);
  if (page === "Aujourd’hui" && !$("dialog").open && !typing) render();
}
function healthAge(h) {
  return (
    "Scores calculés par Yellow à partir de Health Connect (pas ceux de Samsung) · " + ago(h.read)
  );
}
function accountsPage() {
  const c = card("Boîtes mail", "theme-mail", "mail", "var(--orange)");
  for (const a of accts.mail) {
    const r = put(c, "div", "", "acct");
    avatar(r, a.label, (PROVIDERS.find((p) => p[0] === a.provider) || [])[2]);
    const t = put(r, "div", "", "grow");
    put(t, "strong", a.email);
    put(
      t,
      "small",
      a.error
        ? a.error
        : a.lastSync
          ? a.label + " · relevé " + ago(a.lastSync)
          : a.label + " · première relève en cours",
      a.error ? "bad" : "muted",
    );
    const key = a.label + " " + a.email;
    const space = db.accounts[key] || a.space;
    btn(
      r,
      space,
      () =>
        chooseSpace(space, (next) => {
          db.accounts[key] = next;
          Device.mailSpace(a.id, next);
          for (const x of db.items) if (x.mailId && x.account === a.email) x.space = next;
        }),
      "chip",
    );
    round(r, "trash", "Retirer " + a.email, () => {
      if (
        confirm("Ne plus relever " + a.email + " ? Les mails déjà importés restent dans Yellow.")
      ) {
        Device.mailRemove(a.id);
        render();
      }
    });
  }
  ibtn(c, "plus", "Ajouter une boîte mail", () => mailWizard(), accts.mail.length ? "" : "primary");
  put(
    c,
    "small",
    "Lecture seule : Yellow ne supprime rien et ne marque rien comme lu. Mots de passe chiffrés sur ce téléphone.",
    "muted foot",
  );

  const m = card("MetaTrader 5", "theme-mt5", "trend", "var(--blue)");
  const v = accts.v10;
  const rep = accts.relay.report;
  if (v.configured) {
    const r = put(m, "div", "", "acct");
    avatar(r, "V10", "#1f9d55");
    const t = put(r, "div", "", "grow");
    put(t, "strong", "Tableau ClaudeV10");
    put(
      t,
      "small",
      v.error
        ? v.error
        : v.report
          ? v.address + " · relevé " + ago(v.report.t * 1000)
          : v.address + " · première relève en cours",
      v.error ? "bad" : "muted",
    );
    round(r, "trash", "Délier le tableau ClaudeV10", () => {
      if (!confirm("Ne plus relever le tableau ClaudeV10 ?")) return;
      Device.v10Remove();
      if (db.metrics.MT5?.auto?.src === "v10") delete db.metrics.MT5;
      save();
      render();
    });
    // Compte entier (PNL total et panier) : solde du compte suivi par le tableau lui-même.
    const tracked = !!v.report?.acctTracked;
    const relayOk = accts.relay.paired && rep && !accts.relay.error;
    const y = put(m, "div", "", "acct");
    avatar(y, "Σ", "#2f7bf6");
    const yt = put(y, "div", "", "grow");
    put(yt, "strong", "PNL total et panier");
    put(
      yt,
      "small",
      tracked
        ? "Solde du compte suivi par le tableau" +
            (v.report.acctNote ? " · " + v.report.acctNote : "")
        : relayOk
          ? "Relais ntfy YellowBrief · dernier bilan " + ago(rep.t * 1000)
          : v.report
            ? "Tableau à mettre à jour : il suivra le solde du compte"
            : "En attente de la première relève du tableau",
      tracked || relayOk || !v.report ? "muted" : "bad",
    );
    const a = put(m, "div", "", "actions");
    btn(a, "Modifier l’adresse ou le mot de passe", v10Wizard, "text");
    if (v.report && !tracked) btn(a, "Mettre à jour le tableau", acctWizard);
    // Ancien relais YellowBrief (ntfy) : inutile dès que le tableau suit le solde.
    if (accts.relay.paired && !tracked) btn(a, "Code YellowBrief", mt5Wizard, "text");
    if (accts.relay.paired && !tracked) {
      const mode = choices(
        m,
        "Compte lu par YellowBrief",
        [
          ["account", "Compte commun au panier et à V10"],
          ["basket", "Compte du panier uniquement"],
        ],
        db.relayBasket ? "basket" : "account",
      );
      mode.onchange = () => {
        db.relayBasket = mode.value === "basket";
        save();
        render();
      };
    }
  } else
    put(
      m,
      "p",
      rep
        ? "YellowBrief · dernier bilan " +
            ago(rep.t * 1000) +
            (rep.broker ? " (" + rep.broker + ")" : "")
        : accts.relay.paired
          ? "Code YellowBrief créé : en attente du premier bilan."
          : "Non relié. Le plus simple : ton tableau ClaudeV10, avec la même adresse et le même mot de passe que l’application Tableau V10.",
      rep ? "" : "muted",
    );
  if (!v.configured) {
    const a = put(m, "div", "", "actions");
    ibtn(a, "link", "Tableau ClaudeV10", v10Wizard, "primary");
    btn(a, accts.relay.paired ? "Code YellowBrief" : "Expert Advisor", mt5Wizard, "text");
  }
  // Sans restriction de batterie, Android relève MT5 toutes les 15 minutes pour le widget.
  if ((v.configured || accts.relay.paired) && accts.background === false) {
    const w = put(m, "div", "", "wake-warn");
    put(
      w,
      "small",
      "Widget et relève de fond : dans les réglages de Yellow, Batterie → Non restreinte.",
    );
    btn(w, "Réglages", () => Device.wakeAccess("battery"), "text");
  }

  const s = card("Samsung Health", "theme-health", "heart", "var(--green)");
  const hs = accts.health;
  put(
    s,
    "p",
    !hs.available
      ? "Health Connect nécessite Android 14 ou ultérieur."
      : hs.granted
        ? "Relié via Health Connect · " + hs.granted + " types de données sur " + hs.total + "."
        : "Non relié.",
    hs.granted ? "" : "muted",
  );
  if (hs.available) {
    const a = put(s, "div", "", "actions");
    if (hs.granted < hs.total)
      ibtn(a, "link", "Connecter", healthConnect, hs.granted ? "" : "primary");
    btn(a, "Gérer les autorisations", () => Device.healthSettings(), "text");
    put(
      s,
      "small",
      "Dans Samsung Health : menu ⋮ → Paramètres → Health Connect, autorise Samsung Health à écrire le sommeil, les pas, la fréquence cardiaque et les exercices.",
      "muted foot",
    );
  }

  const tt = card("Sheet TurboTracker", "theme-health", "chart", "var(--green)");
  const ti = turboInfo();
  put(
    tt,
    "p",
    ti.configured
      ? "Relié" +
          (ti.name ? " · " + ti.name : "") +
          " : les scores Samsung Health saisis dans la routine du matin vont sur la ligne du jour."
      : "Envoie les scores Samsung Health du matin (sommeil, énergie) dans ton Sheet TurboTracker.",
    ti.configured ? "" : "muted",
  );
  if (ti.sent?.date) put(tt, "small", "Dernier envoi : " + pretty(ti.sent.at), "muted");
  if (ti.configured && ti.error) put(tt, "p", ti.error, "warn");
  const ta = put(tt, "div", "", "actions");
  if (!ti.configured) ibtn(ta, "link", "Relier le Sheet", turboWizard, "primary");
  else {
    btn(ta, "Relier de nouveau", turboWizard, "text");
    btn(
      ta,
      "Retirer",
      () => {
        if (!confirm("Ne plus envoyer les scores au Sheet TurboTracker ?")) return;
        Device.turboRemove();
        render();
      },
      "text",
    );
  }

  const g = card("Agenda du téléphone", "", "calendar", "var(--orange)");
  put(
    g,
    "p",
    accts.calendar ? "Autorisé : tes rendez-vous s’affichent sur l’accueil." : "Non autorisé.",
    accts.calendar ? "" : "muted",
  );
  if (!accts.calendar) ibtn(g, "calendar", "Autoriser", () => Device.access("calendar"), "primary");
  gcalCard(g);

  const i = card("Assistant IA", "", "sparkle", "var(--violet)");
  put(
    i,
    "p",
    db.ai === "claude" && accts.claude
      ? "Claude · " + db.claudeModel
      : db.ai === "muse" && aiReady()
        ? "Muse (Meta) · " + (db.museModel || "muse-spark-1.3")
        : db.ai === "ollama" && db.endpoint
          ? "Ollama · " + db.model
          : "Moteur local, hors ligne. Ajoute Claude ou Muse pour les demandes longues et les mails.",
    db.ai ? "" : "muted",
  );
  btn(i, "Configurer", modelSettings);

  briefingCard();

  const z = card("Relève automatique", "", "refresh", "#475569");
  put(
    z,
    "p",
    "Environ toutes les 30 minutes quand le réseau est disponible, et à chaque ouverture de Yellow.",
    "muted",
  );
  ibtn(z, "refresh", syncing ? "Relève…" : "Tout relever maintenant", () => syncNow());
}
const PROVIDERS = [
  ["gmail", "Gmail", "#ea4335"],
  ["outlook", "Outlook", "#0a64d6"],
  ["orange", "Orange", "#ff7900"],
  ["free", "Free", "#cd1e25"],
  ["sfr", "SFR", "#e2001a"],
  ["yahoo", "Yahoo", "#6001d2"],
  ["icloud", "iCloud", "#3693f3"],
  ["laposte", "La Poste", "#e5a800"],
  ["other", "Autre", "#6f6f78"],
];
// Fournisseur déduit du domaine de l’adresse.
const DOMAINS = [
  [/^(gmail|googlemail)\.com$/, "gmail"],
  [/^(outlook|hotmail|live|msn)\.[a-z.]+$/, "outlook"],
  [/^(orange|wanadoo)\.fr$/, "orange"],
  [/^free\.fr$/, "free"],
  [/^(sfr|neuf)\.fr$/, "sfr"],
  [/^(yahoo|ymail)\.[a-z.]+$/, "yahoo"],
  [/^(icloud|me|mac)\.com$/, "icloud"],
  [/^laposte\.net$/, "laposte"],
];
const domainOf = (email) => (email.split("@")[1] || "").trim().toLowerCase();
const providerOf = (email) => (DOMAINS.find(([re]) => re.test(domainOf(email))) || [0, "other"])[1];
const providerName = (id) => (PROVIDERS.find((p) => p[0] === id) || [0, "Autre"])[1];
const APP_PASSWORD = {
  gmail: "https://myaccount.google.com/apppasswords",
  yahoo: "https://login.yahoo.com/account/security",
  icloud: "https://account.apple.com",
};
const validEmail = (v) => /^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(v);
function steps(p, lines) {
  const ol = put(p, "ol", "", "steps");
  return lines.map((l) => put(ol, "li", l));
}
function openOption(p, label, url) {
  return ibtn(p, "share", label, () => Device.openLink(url), "wide");
}
function option(p, ic, color, title, text, fn) {
  const o = btn(p, "", fn, "option");
  badge(o, ic, color);
  const t = put(o, "span", "", "grow");
  put(t, "strong", title);
  put(t, "small", text);
  return o;
}
// Assistant d’ajout d’une boîte mail : adresse d’abord, puis les étapes propres au fournisseur.
function mailWizard() {
  wizard(
    "Ajouter une boîte mail",
    { email: "", provider: "", forced: "", space: scope(), password: "", host: "" },
    mailPlan,
  );
}
function mailPlan(d) {
  const p = d.provider || "gmail";
  const list = [STEP_ADDRESS];
  if (p === "gmail") list.push(STEP_2FA, STEP_APP_PASSWORD, STEP_PASSWORD);
  else if (p === "yahoo" || p === "icloud") list.push(STEP_APP_PASSWORD, STEP_PASSWORD);
  else if (p === "other") list.push(STEP_SERVER, STEP_PASSWORD);
  else if (p === "outlook") {
    list.push(STEP_OUTLOOK);
    if (d.outlook === "forward") list.push(STEP_FORWARD, STEP_FORWARD_GMAIL);
    else list.push(STEP_ENTRA, STEP_ENTRA_APP, STEP_ENTRA_ID);
    return list;
  } else list.push(STEP_PASSWORD);
  list.push(STEP_RESULT);
  return list;
}
const STEP_ADDRESS = {
  title: "Ton adresse mail",
  body(f, d) {
    const e = field(f, "Adresse mail", d.email, "email");
    e.autocomplete = "email";
    e.placeholder = "prenom.nom@gmail.com";
    const hint = put(f, "p", "", "muted");
    const show = () => {
      const v = e.value.trim();
      hint.textContent = validEmail(v)
        ? "Fournisseur : " + providerName(d.forced || providerOf(v))
        : "Gmail, Outlook, Hotmail, Orange, Free, SFR, Yahoo, iCloud, La Poste ou autre.";
    };
    e.oninput = () => {
      d.forced = "";
      show();
    };
    show();
    const sp = choices(
      f,
      "Ranger ses mails dans",
      SPACES.map((v) => [v, v]),
      d.space,
    );
    return () => {
      const v = e.value.trim();
      if (!validEmail(v)) {
        toast("Adresse mail incomplète");
        e.focus();
        return false;
      }
      if (v !== d.email) d.host = "";
      d.email = v;
      d.space = sp.value;
      d.provider = d.forced || providerOf(v);
      if (accts.mail.some((a) => a.email.toLowerCase() === v.toLowerCase())) {
        toast(v + " est déjà reliée");
        return false;
      }
    };
  },
};
const STEP_2FA = {
  title: "Validation en deux étapes",
  next: "Elle est activée",
  body(f, d) {
    put(
      f,
      "p",
      "Google n’accepte pas ton mot de passe habituel dans une autre application. Il faut un « mot de passe d’application », qui n’existe que si la validation en deux étapes est activée.",
    );
    steps(f, [
      "Ouvre la page Google ci-dessous, connecté avec " + d.email + ".",
      "Si elle indique « Activée » ou « La validation en deux étapes est activée », passe à la suite.",
      "Sinon, active-la (le téléphone suffit), puis reviens dans Yellow.",
    ]);
    openOption(
      f,
      "Ouvrir la validation en deux étapes",
      "https://myaccount.google.com/signinoptions/twosv",
    );
  },
};
const STEP_APP_PASSWORD = {
  name: "app",
  title: "Créer le mot de passe d’application",
  next: "J’ai copié le mot de passe",
  body(f, d) {
    if (d.provider === "gmail") {
      steps(f, [
        "Ouvre la page Google ci-dessous.",
        "Dans « Nom de l’application », écris Yellow, puis touche Créer.",
        "Google affiche 16 lettres dans un cadre : appuie longuement dessus, puis Copier.",
        "Reviens dans Yellow avec le bouton Retour du téléphone.",
      ]);
      openOption(f, "Ouvrir la page Google", APP_PASSWORD.gmail);
      put(
        f,
        "p",
        "Message « Le paramètre que vous recherchez n’est pas disponible » : la validation en deux étapes n’est pas encore activée (étape précédente), ou le compte est géré par une entreprise ou une école dont l’administrateur doit l’autoriser.",
        "tip",
      );
    } else if (d.provider === "yahoo") {
      steps(f, [
        "Ouvre la sécurité du compte Yahoo ci-dessous et connecte-toi.",
        "Touche « Générer un mot de passe d’application » (ou « Gérer les mots de passe d’application »), nom Yellow, puis Générer.",
        "Copie le mot de passe affiché, puis reviens dans Yellow.",
      ]);
      openOption(f, "Ouvrir la sécurité Yahoo", APP_PASSWORD.yahoo);
    } else {
      steps(f, [
        "Ouvre le compte Apple ci-dessous et connecte-toi.",
        "Connexion et sécurité → Mots de passe pour app → +, nom Yellow, puis Créer.",
        "Copie le mot de passe affiché (xxxx-xxxx-xxxx-xxxx), puis reviens dans Yellow.",
      ]);
      openOption(f, "Ouvrir le compte Apple", APP_PASSWORD.icloud);
    }
  },
};
const STEP_SERVER = {
  name: "server",
  title: "Serveur de messagerie",
  body(f, d, ctx) {
    put(
      f,
      "p",
      "Yellow ne connaît pas le domaine " +
        domainOf(d.email) +
        ". S’il est géré par Google ou Microsoft, choisis-le :",
    );
    const g = put(f, "div", "", "chips");
    for (const [id, label] of [
      ["gmail", "Google (Gmail, Workspace)"],
      ["outlook", "Microsoft (Outlook, 365)"],
    ])
      btn(
        g,
        label,
        () => {
          d.forced = d.provider = id;
          ctx.goTo(1);
        },
        "chip",
      );
    const h = field(f, "Sinon, serveur IMAP", d.host || "imap." + domainOf(d.email));
    h.autocapitalize = "off";
    h.spellcheck = false;
    put(
      f,
      "small",
      "Connexion sécurisée SSL/TLS, port 993. Le nom du serveur figure dans l’aide de ton fournisseur, rubrique IMAP.",
      "muted",
    );
    return () => {
      d.host = h.value.trim().toLowerCase();
      if (!/^[a-z0-9.-]+\.[a-z]{2,}$/.test(d.host)) {
        toast("Serveur invalide, par exemple imap.exemple.fr");
        h.focus();
        return false;
      }
    };
  },
};
const STEP_PASSWORD = {
  name: "password",
  next: "Se connecter",
  title: "Mot de passe",
  body(f, d) {
    const app = !!APP_PASSWORD[d.provider];
    f.querySelector(".wiz-title").textContent = app
      ? "Coller le mot de passe d’application"
      : "Mot de passe de la messagerie";
    put(
      f,
      "p",
      app
        ? "Colle le mot de passe que tu viens de copier (les espaces n’ont pas d’importance)."
        : d.provider === "other"
          ? "Le mot de passe de " + d.email + "."
          : "Le mot de passe que tu utilises pour lire tes mails sur le site " +
            providerName(d.provider) +
            ".",
    );
    const pw = pasteField(
      f,
      app ? "Mot de passe d’application" : "Mot de passe",
      d.password,
      "password",
    );
    const count = put(f, "small", "", "muted");
    const show = () => {
      d.password = pw.value;
      if (d.provider !== "gmail") return;
      const n = pw.value.replace(/\s+/g, "").length;
      count.textContent = !n
        ? "16 lettres attendues"
        : n === 16
          ? "16 lettres : c’est bon"
          : n + " lettres sur 16";
      count.className = n === 16 ? "good" : "muted";
    };
    pw.oninput = show;
    show();
    put(
      f,
      "small",
      "Lecture seule : Yellow ne supprime rien et ne marque rien comme lu. Le mot de passe est vérifié auprès du serveur puis chiffré sur ce téléphone ; il n’est jamais affiché ni sauvegardé.",
      "muted",
    );
    return () => {
      if (!pw.value) {
        pw.focus();
        return false;
      }
      mailConnect(d);
    };
  },
};
function mailConnect(d) {
  d.busy = true;
  d.error = "";
  d.done = false;
  token = "mail" + Date.now();
  const password = APP_PASSWORD[d.provider] ? d.password.replace(/\s+/g, "") : d.password;
  Device.mailAdd(
    d.provider,
    d.email,
    password,
    d.provider === "other" ? d.host : "",
    993,
    d.space,
    token,
  );
}
const STEP_RESULT = {
  name: "result",
  title: "Connexion",
  next: null,
  back: false,
  body(f, d, ctx) {
    const title = f.querySelector(".wiz-title");
    if (d.busy) {
      put(f, "p", "Connexion à " + d.email + "…", "wait");
      put(
        f,
        "small",
        "Yellow vérifie le mot de passe auprès du serveur puis importe les mails des 3 derniers jours.",
        "muted",
      );
      btn(put(f, "div", "", "actions"), "Masquer", closeBox, "text");
      return;
    }
    if (d.done) {
      title.textContent = "Boîte reliée";
      put(f, "p", d.email + " est reliée : ses mails arrivent dans Yellow.", "good");
      put(
        f,
        "small",
        "Yellow la relève ensuite toutes les 30 minutes quand le réseau est disponible.",
        "muted",
      );
      const a = put(f, "div", "", "actions");
      btn(a, "Terminé", finish, "primary");
      btn(a, "Ajouter une autre boîte", mailWizard, "text");
      return;
    }
    title.textContent = "Connexion refusée";
    put(f, "p", d.error, "warn");
    const refused = /refus|Identifiants/i.test(d.error);
    let tips, fix;
    if (refused && d.provider === "gmail") {
      tips = [
        "Utilise un mot de passe d’application de 16 lettres, pas ton mot de passe Google.",
        "Vérifie que " + d.email + " est bien le compte où tu as créé ce mot de passe.",
      ];
      fix = ["Recréer le mot de passe", () => ctx.goTo("app")];
    } else if (refused && APP_PASSWORD[d.provider]) {
      tips = ["Utilise un mot de passe d’application, pas ton mot de passe habituel."];
      fix = ["Recréer le mot de passe", () => ctx.goTo("app")];
    } else if (refused) {
      tips = [
        "Vérifie le mot de passe en te connectant sur le site de ta messagerie.",
        "Vérifie dans ton espace client que l’accès par un logiciel de messagerie (IMAP) est autorisé.",
      ];
      fix = ["Ressaisir le mot de passe", () => ctx.goTo("password")];
    } else if (/serveur/i.test(d.error) && d.provider === "other") {
      tips = ["Vérifie le nom du serveur IMAP dans l’aide de ton fournisseur."];
      fix = ["Vérifier le serveur", () => ctx.goTo("server")];
    } else {
      tips = ["Vérifie que le téléphone est connecté à Internet, puis réessaie."];
      fix = [
        "Réessayer",
        () => {
          mailConnect(d);
          wizShow();
        },
      ];
    }
    steps(f, tips);
    const a = put(f, "div", "", "actions");
    btn(a, fix[0], fix[1], "primary");
    btn(a, "Fermer", closeBox, "text");
  },
};
function mailAdded(t, error) {
  const mine = wiz && t === token && $("dialog").open;
  if (mine && !error) wiz.data.password = "";
  if (mine) {
    Object.assign(wiz.data, { busy: false, error: error || "", done: !error });
    wizShow();
  } else if (error) toast(error);
  if (!error) {
    pull();
    if (!mine) {
      render();
      toast("Boîte reliée : tes mails arrivent");
    }
  }
}
const STEP_OUTLOOK = {
  title: "Outlook et Hotmail",
  next: null,
  body(f, d, ctx) {
    put(
      f,
      "p",
      "Microsoft n’accepte plus les mots de passe dans les autres applications. Deux solutions :",
    );
    const g = put(f, "div", "", "options");
    option(
      g,
      "share",
      "var(--blue)",
      "Transférer vers Gmail · le plus simple",
      "Outlook envoie une copie de chaque mail à ta boîte Gmail, que Yellow relève. 2 minutes.",
      () => {
        d.outlook = "forward";
        ctx.next();
      },
    );
    option(
      g,
      "lock",
      "#475569",
      "Connexion Microsoft · avancé",
      "Déclarer Yellow une fois dans Microsoft Entra (5 minutes), puis te connecter.",
      () => {
        d.outlook = "microsoft";
        ctx.next();
      },
    );
  },
};
const STEP_FORWARD = {
  title: "Activer le transfert",
  next: "C’est fait",
  body(f, d) {
    steps(f, [
      "Ouvre les paramètres de transfert d’Outlook.com, connecté avec " + d.email + ".",
      "Active « Activer le transfert ».",
      "Indique ton adresse Gmail et coche « Conserver une copie des messages transférés ».",
      "Touche Enregistrer, puis reviens dans Yellow.",
    ]);
    openOption(
      f,
      "Ouvrir le transfert Outlook",
      "https://outlook.live.com/mail/0/options/mail/forwarding",
    );
  },
};
const STEP_FORWARD_GMAIL = {
  title: "Relier Gmail",
  get next() {
    return accts.mail.some((a) => a.provider === "gmail") ? "Terminé" : "Relier Gmail";
  },
  then() {
    if (accts.mail.some((a) => a.provider === "gmail")) {
      closeBox();
      toast("Les mails Outlook arriveront avec ceux de Gmail");
    } else mailWizard();
  },
  body(f) {
    const g = accts.mail.find((a) => a.provider === "gmail");
    put(
      f,
      "p",
      g
        ? "Ta boîte Gmail " +
            g.email +
            " est déjà reliée : les mails Outlook y arriveront et Yellow les importera."
        : "Relie maintenant ta boîte Gmail : les mails Outlook transférés arriveront avec les siens.",
    );
  },
};
const STEP_ENTRA = {
  title: "Ouvrir Microsoft Entra",
  body(f, d) {
    steps(f, [
      "Ouvre Microsoft Entra ci-dessous et connecte-toi avec " + d.email + ".",
      "Va dans Inscriptions d’applications, puis Nouvelle inscription.",
    ]);
    openOption(
      f,
      "Ouvrir Microsoft Entra",
      "https://entra.microsoft.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade",
    );
  },
};
const STEP_ENTRA_APP = {
  title: "Inscrire Yellow",
  body(f) {
    steps(f, [
      "Nom : Yellow.",
      "Types de comptes : « Comptes dans un annuaire organisationnel et comptes Microsoft personnels ».",
      "URI de redirection : choisis « Client public/natif (mobile et bureau) », colle l’adresse ci-dessous, puis touche Inscrire.",
    ]);
    const box = put(f, "div", "", "code");
    put(box, "small", "URI de redirection");
    put(box, "strong", "fr.jour.assistant://oauth");
    ibtn(f, "copy", "Copier l’adresse", () => {
      Device.copy("fr.jour.assistant://oauth");
      toast("Adresse copiée");
    });
  },
};
const STEP_ENTRA_ID = {
  title: "Coller l’ID d’application",
  next: "Se connecter avec Microsoft",
  body(f, d) {
    put(f, "p", "Sur la page de l’application créée, copie l’« ID d’application (client) ».");
    const id = pasteField(f, "ID d’application (client)", d.client || db.outlookClient || "");
    id.placeholder = "00000000-0000-0000-0000-000000000000";
    return () => {
      d.client = id.value.trim();
      if (!/^[0-9a-f]{8}-([0-9a-f]{4}-){3}[0-9a-f]{12}$/i.test(d.client)) {
        toast("ID incomplet : 32 caractères avec des tirets");
        id.focus();
        return false;
      }
      const error = Device.outlook(d.email, d.client, d.space);
      if (error) {
        toast(error);
        return false;
      }
      db.outlookClient = d.client;
      save();
      closeBox();
      toast("Connecte-toi dans le navigateur, Yellow se rouvrira ensuite");
      return false;
    };
  },
};
// Assistant pas à pas : une étape par écran, avec sa progression. plan(data) donne la liste
// des étapes, recalculée à chaque écran (elle dépend des réponses déjà données).
let wiz = null;
function wizard(title, data, plan, at = 0) {
  wiz = { title, data, plan, at };
  wizShow();
}
function wizShow() {
  const { title, data, plan } = wiz;
  const steps = plan(data);
  const at = (wiz.at = Math.max(0, Math.min(wiz.at, steps.length - 1)));
  const s = steps[at];
  const f = openBox(title, true);
  const head = put(f, "div", "", "wiz");
  put(head, "small", "Étape " + (at + 1) + " sur " + steps.length);
  meter(head, (at + 1) / steps.length, "var(--accent)");
  put(f, "h3", s.title, "wiz-title");
  const goTo = (i) => {
    wiz.at = typeof i === "number" ? i : steps.findIndex((x) => x.name === i);
    wizShow();
  };
  const ctx = { next: () => goTo(at + 1), back: () => goTo(at - 1), goTo };
  const check = s.body(f, data, ctx);
  const a = put(f, "div", "", "actions");
  if (s.next !== null)
    btn(
      a,
      s.next || "Suivant",
      () => {
        if (check && check() === false) return;
        (s.then || ctx.next)();
      },
      "primary",
    );
  if (at && s.back !== false) btn(a, "Retour", ctx.back, "text");
  else if (s.back !== false) btn(a, "Annuler", closeBox, "text");
  return f;
}
// Champ avec un bouton « Coller » (presse-papiers du téléphone).
function pasteField(p, label, value, type = "text") {
  const i = field(p, label, value, type);
  i.autocomplete = "off";
  i.spellcheck = false;
  const b = btn(
    i.parentNode,
    "Coller",
    () => {
      const t = Device.paste();
      if (!t) return toast("Presse-papiers vide : copie d’abord le texte");
      i.value = t;
      i.dispatchEvent(new Event("input"));
    },
    "chip paste",
  );
  b.setAttribute("aria-label", "Coller dans « " + label + " »");
  return i;
}
function mt5Link() {
  const f = openBox("Relier MetaTrader 5");
  put(f, "p", "Choisis d’où Yellow lit ton bilan.", "muted");
  const g = put(f, "div", "", "options");
  const o1 = btn(g, "", v10Wizard, "option");
  badge(o1, "chart", "var(--green)");
  const t1 = put(o1, "span", "", "grow");
  put(t1, "strong", "Tableau ClaudeV10 · recommandé");
  put(
    t1,
    "small",
    "Même adresse et même mot de passe que l’application Tableau V10. Rien à installer sur le VPS.",
  );
  const o2 = btn(g, "", mt5Wizard, "option");
  badge(o2, "trend", "var(--blue)");
  const t2 = put(o2, "span", "", "grow");
  put(t2, "strong", "Expert Advisor YellowBrief");
  put(t2, "small", "Pour un compte MT5 sans tableau ClaudeV10 : un EA envoie le bilan chiffré.");
  btn(f, "Annuler", closeBox, "text");
}
function v10Wizard() {
  wizard("Tableau ClaudeV10", { address: accts.v10.address || "", password: "" }, () => [
    {
      title: "Active Tailscale",
      body(f) {
        put(
          f,
          "p",
          "Le tableau ClaudeV10 n’est joignable que par ton réseau privé Tailscale, comme dans l’application Tableau V10.",
        );
        const ol = put(f, "ol", "", "steps");
        put(ol, "li", "Ouvre l’application Tailscale sur ce téléphone.");
        put(ol, "li", "Vérifie qu’elle est connectée (interrupteur activé).");
        put(
          f,
          "small",
          "Laisse Tailscale activé : Yellow relève le tableau toutes les 30 minutes.",
          "muted",
        );
      },
    },
    {
      title: "Adresse du tableau",
      body(f, d) {
        put(
          f,
          "p",
          "C’est l’adresse saisie dans l’application Tableau V10. Pour la retrouver : ouvre Tableau V10, touche Retour, puis « Changer l’adresse du tableau » et copie-la.",
        );
        const i = pasteField(f, "Adresse", d.address || "http://100.", "url");
        i.placeholder = "http://100.101.102.103:8765";
        i.oninput = () => (d.address = i.value.trim());
        return () => {
          d.address = i.value.trim();
          if (
            !/^(https?:\/\/)?[a-z0-9.\-]+(:\d+)?(\/.*)?$/i.test(d.address) ||
            /\.$/.test(d.address)
          ) {
            toast("Adresse incomplète, par exemple http://100.101.102.103:8765");
            i.focus();
            return false;
          }
        };
      },
    },
    {
      title: "Mot de passe du tableau",
      next: "Connecter",
      body(f, d) {
        put(f, "p", "Le même que pour ouvrir le tableau dans l’application Tableau V10.");
        const pw = field(f, "Mot de passe", d.password, "password");
        pw.autocomplete = "off";
        pw.oninput = () => (d.password = pw.value);
        put(
          f,
          "small",
          "Vérifié auprès du tableau puis chiffré sur ce téléphone ; jamais affiché ni sauvegardé. Yellow ne fait que lire la page Trades.",
          "muted",
        );
        return () => {
          d.password = pw.value;
          if (!d.password) {
            pw.focus();
            return false;
          }
          d.error = "";
          d.busy = true;
          token = "v10" + Date.now();
          Device.v10Connect(d.address, d.password, token);
        };
      },
    },
    {
      name: "result",
      title: "Connexion",
      next: null,
      back: false,
      body(f, d, ctx) {
        if (d.busy) {
          put(f, "p", "Connexion à " + d.address + "…", "wait");
          btn(put(f, "div", "", "actions"), "Annuler", closeBox, "text");
          return;
        }
        put(f, "p", d.error, "warn");
        const a = put(f, "div", "", "actions");
        if (/mot de passe/i.test(d.error))
          btn(a, "Ressaisir le mot de passe", () => ctx.goTo(2), "primary");
        else if (/injoignable|Tailscale/i.test(d.error)) {
          btn(a, "Revoir Tailscale", () => ctx.goTo(0), "primary");
          btn(a, "Vérifier l’adresse", () => ctx.goTo(1));
        } else btn(a, "Vérifier l’adresse", () => ctx.goTo(1), "primary");
        btn(a, "Fermer", closeBox, "text");
      },
    },
  ]);
}
// Sheet TurboTracker : lien du Sheet, script Apps Script écrit par Yellow, adresse de
// l’application Web vérifiée par Turbo.connect.
const sheetOf = (s) => (/\/spreadsheets\/d\/([\w-]{20,})/.exec(s || "") || [])[1] || "";
const EXEC_URL = /^https:\/\/script\.google\.com\/(a\/macros\/[^/\s]+|macros)\/s\/[\w-]+\/exec$/;
function turboWizard() {
  wizard("Sheet TurboTracker", { sheet: "", url: "" }, () => [
    {
      title: "Lien du Sheet",
      body(f, d) {
        put(
          f,
          "p",
          "Yellow écrit tes scores Samsung Health du matin dans l’onglet « Samsung Health » du mois (colonnes score_sommeil_samsung et score_sante_samsung), sur la ligne du jour. TurboTracker les garde quand il synchronise.",
        );
        const i = pasteField(f, "Lien du Sheet TurboTracker", d.sheet, "url");
        i.placeholder = "https://docs.google.com/spreadsheets/d/…";
        i.oninput = () => (d.sheet = i.value.trim());
        put(
          f,
          "small",
          "Dans Google Sheets : ouvre TurboTracker, puis ⋮ → Partager et exporter → Copier le lien.",
          "muted",
        );
        return () => {
          d.sheet = i.value.trim();
          if (!sheetOf(d.sheet)) {
            toast("Colle le lien du Sheet : docs.google.com/spreadsheets/d/…");
            i.focus();
            return false;
          }
        };
      },
    },
    {
      title: "Script Google",
      body(f, d) {
        put(
          f,
          "p",
          "Un petit script, dans ton compte Google, écrit les deux scores. Il est à part : celui de TurboTracker ne change pas.",
        );
        const ol = put(f, "ol", "", "steps");
        const s1 = put(
          ol,
          "li",
          "Ouvre un nouveau projet Apps Script (plus simple sur ordinateur, ou dans Chrome en « Version pour ordinateur »).",
        );
        btn(s1, "Ouvrir script.new", () => Device.openLink("https://script.new"), "text");
        const s2 = put(
          ol,
          "li",
          "Efface le code proposé et colle le script de Yellow : il contient l’adresse du Sheet et le jeton de ce téléphone.",
        );
        btn(
          s2,
          "Copier le script",
          () => {
            const code = Device.turboScript(d.sheet);
            if (code) Device.copy(code);
            else toast("Script indisponible : vérifie le lien du Sheet");
          },
          "text",
        );
        put(
          ol,
          "li",
          "Enregistre le projet, puis Déployer → Nouveau déploiement → roue dentée → Application Web. Exécuter en tant que : Moi ; Qui a accès : Tout le monde. Déployer.",
        );
        put(
          ol,
          "li",
          "Autorise l’accès : choisis ton compte, puis Paramètres avancés → Accéder au projet (c’est ton propre script).",
        );
        put(ol, "li", "Copie l’URL de l’application Web, qui finit par /exec.");
      },
    },
    {
      title: "Adresse de l’application Web",
      next: "Relier",
      body(f, d) {
        const i = pasteField(f, "URL de l’application Web", d.url, "url");
        i.placeholder = "https://script.google.com/macros/s/…/exec";
        i.oninput = () => (d.url = i.value.trim());
        return () => {
          d.url = i.value.trim();
          if (!EXEC_URL.test(d.url)) {
            toast("L’URL commence par https://script.google.com/macros/s/ et finit par /exec");
            i.focus();
            return false;
          }
          d.error = "";
          d.busy = true;
          token = "tt" + Date.now();
          Device.turboConnect(d.url, d.sheet, token);
        };
      },
    },
    {
      name: "result",
      title: "Vérification",
      next: null,
      back: false,
      body(f, d, ctx) {
        if (d.busy) {
          put(f, "p", "Vérification du script…", "wait");
          btn(put(f, "div", "", "actions"), "Annuler", closeBox, "text");
          return;
        }
        put(f, "p", d.error, "warn");
        const a = put(f, "div", "", "actions");
        const script = /Jeton|script|Sheet/.test(d.error);
        if (script) btn(a, "Revoir le script", () => ctx.goTo(1), "primary");
        btn(a, "Vérifier l’adresse", () => ctx.goTo(2), script ? "" : "primary");
        btn(a, "Fermer", closeBox, "text");
      },
    },
  ]);
}
function turboReady(t, error) {
  if (!wiz || t !== token || !$("dialog").open) {
    if (error) return toast(error);
    render();
    return toast("Sheet TurboTracker relié");
  }
  wiz.data.busy = false;
  if (error) {
    wiz.data.error = error;
    return wizShow();
  }
  closeBox();
  render();
  toast("Sheet TurboTracker relié : les scores du matin y seront envoyés");
}
function v10Ready(t, error) {
  if (!wiz || t !== token || !$("dialog").open) {
    if (error) return toast(error);
    pull();
    render();
    return toast("Tableau ClaudeV10 relié");
  }
  wiz.data.busy = false;
  if (error) {
    wiz.data.error = error;
    wiz.data.password = "";
    return wizShow();
  }
  closeBox();
  pull();
  render();
  toast("Tableau ClaudeV10 relié : bilan MT5 importé");
}
const YB_URL =
  "https://github.com/jdejaune-sys/Yellow-assistant-/raw/claude/v0.2.0/mt5/YellowBrief.mq5";
const TABLE_UPDATE =
  "nssm stop ClaudeV10Tableau ; cd C:\\ClaudeV10Tableau ; git pull ; nssm start ClaudeV10Tableau";
// PNL total et panier avec Claude V10 : le tableau relève lui-même le solde du compte dans le
// heartbeat de l’EA V10 et Yellow le lit par Tailscale. Rien à installer dans MetaTrader 5.
function acctWizard() {
  const f = openBox("PNL total et panier");
  put(
    f,
    "p",
    "Le tableau ClaudeV10 suit le solde du compte, qu’il lit déjà dans le heartbeat de Claude V10 : PNL total = solde − solde à minuit (heure serveur), panier = PNL total − Claude V10. Rien à installer dans MetaTrader 5.",
    "muted",
  );
  const steps = put(f, "ol", "", "steps");
  const s1 = put(steps, "li", "Mets à jour le tableau ClaudeV10 (PowerShell sur le VPS) :");
  put(s1, "code", TABLE_UPDATE);
  btn(s1, "Copier", () => Device.copy(TABLE_UPDATE), "text");
  put(
    steps,
    "li",
    "Le PNL total du jour arrive après le prochain minuit (heure serveur), celui de la semaine après le prochain lundi 0 h.",
  );
  const a = put(f, "div", "", "actions");
  btn(
    a,
    "Vérifier maintenant",
    () => {
      closeBox();
      mt5Retry();
    },
    "primary",
  );
}
function mt5Wizard() {
  const code = Device.relayCode();
  if (!code) return toast("Création du code impossible");
  const f = openBox("Relier MetaTrader 5");
  put(
    f,
    "p",
    "Un petit Expert Advisor en lecture seule envoie ton bilan chiffré à Yellow, sans identifiant ni mot de passe MT5.",
    "muted",
  );
  const box = put(f, "div", "", "code");
  put(box, "small", "Code de jumelage");
  const groups = code.split("-");
  put(box, "strong", groups.slice(0, 4).join("-"));
  put(box, "strong", groups.slice(4).join("-"));
  const r = put(f, "div", "", "actions");
  ibtn(r, "copy", "Copier", () => Device.copy(code));
  ibtn(r, "share", "Envoyer sur mon PC", () =>
    Device.share("Code de jumelage Yellow pour YellowBrief : " + code),
  );
  const steps = put(f, "ol", "", "steps");
  const s1 = put(
    steps,
    "li",
    "Sur le PC ou le VPS où tourne MetaTrader 5, enregistre YellowBrief.mq5 dans Fichier → Ouvrir le dossier des données → MQL5 → Experts, puis compile-le dans MetaEditor.",
  );
  btn(s1, "Télécharger YellowBrief.mq5", () => Device.openLink(YB_URL), "text");
  put(
    steps,
    "li",
    "Dans MT5 : Outils → Options → Expert Advisors, coche « Autoriser WebRequest pour les URL listées » et ajoute https://ntfy.sh",
  );
  put(
    steps,
    "li",
    "Glisse YellowBrief sur un seul graphique du compte et colle le code dans « CodeJumelage ».",
  );
  put(
    steps,
    "li",
    "Le premier bilan arrive en une minute, puis toutes les 30 minutes et après chaque opération.",
  );
  put(
    f,
    "small",
    "Le bilan transite par le service public ntfy.sh, chiffré et signé avec ce code : ntfy ne peut ni le lire ni le modifier.",
    "muted",
  );
  const a = put(f, "div", "", "actions");
  btn(
    a,
    "Vérifier maintenant",
    () => {
      closeBox();
      syncNow();
    },
    "primary",
  );
  btn(
    a,
    "Nouveau code",
    () => {
      if (confirm("Créer un nouveau code ? L’ancien ne fonctionnera plus dans MT5.")) {
        Device.relayReset();
        mt5Wizard();
      }
    },
    "text",
  );
}
// Actions du widget, des raccourcis de l’icône et de la notification du briefing.
function quick(kind) {
  closeBox();
  if (kind === "task") {
    go("Agenda");
    taskForm();
  } else if (kind === "voice") {
    go("Aujourd’hui");
    const a = assistant();
    listen(a.input, a.propose);
  } else if (kind === "buy") {
    go("Outils", "Courses");
    $("root").querySelector("input")?.focus();
  } else if (kind === "note") editNote(newNote());
  else if (kind === "accounts") go("Comptes");
  else if (kind === "wake") {
    go("Réveil");
    $("wake")?.scrollIntoView();
  } else if (kind === "timer") {
    chronoMode = "Minuteur";
    go("Réveil", "Chrono");
  } else go("Aujourd’hui");
}
$("form").onsubmit = (e) => e.preventDefault();
$("dialog").addEventListener("close", () => {
  if ($("dialog").open) return;
  token = "";
  // Mot de passe saisi dans un assistant : oublié dès la fermeture.
  if (wiz) wiz.data.password = "";
});
// Volets : glisser la feuille vers le bas, depuis son haut, la ferme ; un petit geste la remet en place.
function sheetSwipe(d) {
  let x0 = 0,
    y0 = 0,
    t0 = 0,
    dy = 0,
    drag = false,
    undecided = false;
  // Un élément intérieur défilé (zone de texte, liste) garde le geste pour lui.
  const scrolled = (el) => {
    for (; el && el !== d; el = el.parentElement)
      if (el.scrollTop > 0 || el.matches("input[type=range]")) return true;
    return false;
  };
  d.addEventListener(
    "touchstart",
    (e) => {
      drag = false;
      undecided = e.touches.length === 1 && d.scrollTop <= 0 && !scrolled(e.target);
      if (!undecided) return;
      x0 = e.touches[0].clientX;
      y0 = e.touches[0].clientY;
      t0 = Date.now();
      dy = 0;
    },
    { passive: true },
  );
  d.addEventListener(
    "touchmove",
    (e) => {
      if (!undecided && !drag) return;
      const mx = e.touches[0].clientX - x0,
        my = e.touches[0].clientY - y0;
      if (undecided) {
        if (Math.abs(mx) < 6 && Math.abs(my) < 6) return;
        undecided = false;
        drag = my > 0 && my >= Math.abs(mx);
        if (!drag) return;
        d.classList.add("dragging");
      }
      if (e.cancelable) e.preventDefault();
      dy = Math.max(0, my);
      d.style.transform = "translateY(" + dy + "px)";
    },
    { passive: false },
  );
  const end = () => {
    undecided = false;
    if (!drag) return;
    drag = false;
    d.classList.remove("dragging");
    const speed = dy / Math.max(1, Date.now() - t0);
    const away = dy > Math.min(120, d.offsetHeight / 3) || (dy > 40 && speed > 0.6);
    d.style.transition = "transform 0.18s " + (away ? "ease-in" : "ease-out");
    d.style.transform = away ? "translateY(100%)" : "";
    setTimeout(() => {
      if (away) closeBox();
      d.style.transition = d.style.transform = "";
    }, 190);
  };
  d.addEventListener("touchend", end);
  d.addEventListener("touchcancel", end);
}
migrateNotes();
migrateSpaces();
sheetSwipe($("dialog"));
accts = accounts();
pull();
render();
// Relève automatique à l’ouverture puis au retour dans l’application (5 minutes au plus).
function refresh() {
  if (document.hidden) return;
  pull();
  if (!$("dialog").open) render();
  const a = accounts();
  if (syncing && Date.now() - lastSync > 5 * 60000) syncing = false;
  if ((a.mail.length || a.relay.paired || a.v10.configured) && Date.now() - lastSync > 5 * 60000)
    syncNow(true);
  if (Date.now() - lastMt5 > 30000) mt5Now();
  healthNow(20 * 60000);
}
// Yellow à l’écran : bilan MT5 chaque minute, sauf marché fermé le week-end (relevé alors à
// l’ouverture seulement) ; la santé est lue le matin et à l’ouverture.
function mt5Tick() {
  if (!document.hidden && Date.now() - lastMt5 >= 60000 && !Device.marketClosed?.()) mt5Now();
}
setInterval(mt5Tick, 15000);
setTimeout(refresh, 300);
window.addEventListener("focus", refresh);
document.addEventListener("visibilitychange", refresh);
