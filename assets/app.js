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
  const t = btn(p, "", o.onclick, "tile");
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
    lists: [],
    rules: {},
    accounts: {},
    metrics: {},
    filter: "Tout",
    next: 1,
    endpoint: "",
    model: "",
    ai: "",
    claudeModel: "claude-opus-5-5",
    lastBackup: 0,
  },
  JSON.parse(localStorage.getItem("jour-v1") || "{}"),
);
if (!db.ai && db.endpoint && db.model) db.ai = "ollama";
let snapshotTimer;
let page = "Aujourd’hui",
  sub = "",
  period = 1,
  token = "",
  filterAccount = "Tous",
  noteId = 0;
function save() {
  try {
    localStorage.setItem("jour-v1", JSON.stringify(db));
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
const scope = () => (db.filter === "Pro" ? "Pro" : "Perso"),
  visible = (x) => db.filter === "Tout" || db.filter === x.space;
function openBox(title) {
  const f = $("form");
  f.replaceChildren();
  if ($("dialog").open) $("dialog").close();
  $("dialog").showModal();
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
  page = p;
  sub = s;
  render();
  window.scrollTo(0, 0);
}
function back() {
  if ($("dialog").open) {
    closeBox();
    return true;
  }
  if (sub) {
    go(page);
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
function receive(body, title) {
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
    space = select(f, "Espace", ["Pro", "Perso"], scope());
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
    space = select(f, "Espace", ["Pro", "Perso"], x.space),
    urgent = field(f, " Urgent", x.urgent, "checkbox"),
    imp = field(f, " Important", x.important, "checkbox"),
    rem = field(f, "Rappel (facultatif)", x.reminder || "", "datetime-local"),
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
  if (x.promo && !x.important)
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
          space: /\bpro\b/.test(lower)
            ? "Pro"
            : /\bperso\b/.test(lower)
              ? "Perso"
              : context?.space || scope(),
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
      const host = db.ai === "claude" ? "api.anthropic.com" : new URL(db.endpoint).hostname;
      if (
        !confirm(
          "Transmettre cette demande" + (context ? " et cet extrait" : "") + " à " + host + " ?",
        )
      )
        return;
      token = String(Date.now());
      window.pendingContext = context;
      if (db.ai === "claude") Device.claude(db.claudeModel, prompt, token);
      else Device.model(db.endpoint, db.model, prompt, token);
      toast("Analyse en cours…");
    });
  btn(f, "Configurer mon IA", modelSettings, "text");
  btn(f, "Fermer", closeBox, "text");
  return { input: q, propose: fallback };
}
function aiReady() {
  if (db.ai === "claude") return Device.claudeReady();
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
    space = select(f, "Espace", ["Pro", "Perso"], a.space === "Pro" ? "Pro" : "Perso"),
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
    color: "var(--blue)",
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
    color: "var(--pink)",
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
  // MT5
  const m = db.metrics.MT5;
  const r = m?.auto;
  tile(grid, {
    icon: "trend",
    color: "var(--green)",
    title: "MT5 · jour",
    value: r ? signed(r.day) : m ? m.values[1] || "–" : "Relier",
    tone: r ? (r.day >= 0 ? "pos" : "neg") : "",
    sub: r
      ? "Solde " + money(r.bal, r.cur)
      : m
        ? "Saisie " + shortTime(m.time)
        : "Bilan automatique",
    onclick: () => (m ? $("mt5")?.scrollIntoView({ behavior: "smooth" }) : mt5Wizard()),
  });

  const a = activeItems().filter((x) => x.fresh && (x.important || x.task || x.kind !== "mail"));
  const c = card("À traiter", "", "sparkle", "var(--violet)");
  if (!a.length) put(c, "p", "Aucune nouvelle priorité.", "muted");
  for (const x of a.slice(-5).reverse()) line(c, x, () => showItem(x));
  const actions = put(c, "div", "", "actions trio");
  ibtn(actions, "sparkle", "Assistant", () => assistant(), "primary");
  ibtn(actions, "mic", "Dicter", () => quick("voice"));
  ibtn(actions, "note", "Note", () => editNote(newNote()));
  agenda();
  healthCard();
  mt5Card();
  briefingCard();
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
  const c = card("Santé", "", "heart", "var(--pink)");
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
  const foot = put(
    c,
    "small",
    "Scores calculés par Yellow à partir de Health Connect (pas ceux de Samsung) · " + ago(h.read),
    "muted",
  );
  foot.classList.add("foot");
  if (h.missing?.length) {
    const r = put(c, "div", "", "actions");
    put(r, "small", "Non autorisé : " + h.missing.join(", "), "muted");
    btn(r, "Gérer", () => Device.healthSettings(), "text");
  }
}
function mt5Card() {
  const m = db.metrics.MT5;
  const c = card("MetaTrader 5", "", "trend", "var(--green)");
  c.id = "mt5";
  const r = m?.auto;
  if (r) {
    const k = put(c, "div", "", "kpi");
    put(k, "small", "Résultat du jour");
    put(k, "strong", signed(r.day, r.cur), r.day >= 0 ? "pos" : "neg");
    const g = put(c, "div", "", "stats");
    stat(g, "Solde", money(r.bal, r.cur));
    stat(g, "Équité", money(r.eq, r.cur));
    stat(g, "Latent", signed(r.open, r.cur));
    stat(g, "Positions", String(r.pos));
    put(c, "small", (r.broker ? r.broker + " · " : "") + "reçu " + ago(r.t * 1000), "muted foot");
    if (Date.now() - r.t * 1000 > 3 * 3600000)
      put(
        c,
        "p",
        "Aucun bilan depuis plus de 3 h : vérifie que MetaTrader 5 tourne avec YellowBrief.",
        "warn",
      );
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
      "Reçois automatiquement solde, résultat du jour et positions ouvertes, sans donner tes identifiants MT5.",
    );
  const a = put(c, "div", "", "actions");
  ibtn(a, "link", "Relier MT5", mt5Wizard, "primary");
  btn(a, "Saisir à la main", () => configureMetrics("MT5"), "text");
}
function briefingCard() {
  const c = card("Briefing du matin", "", "bell", "var(--accent-ink)");
  const time = Device.briefingTime();
  put(
    c,
    "p",
    time
      ? "Chaque jour à " +
          time.replace(":", " h ") +
          " : rendez-vous, mails, priorités, MT5 et santé."
      : "Reçois chaque matin une notification avec ta journée : rendez-vous, mails, priorités, MT5 et santé.",
  );
  const a = put(c, "div", "", "actions");
  btn(a, time ? "Modifier l’heure" : "Activer", briefingSettings, time ? "" : "primary");
  if (time)
    btn(a, "Voir maintenant", () => {
      sendSnapshot();
      Device.briefingNow();
      toast("Briefing envoyé dans les notifications");
    });
}
function briefingSettings() {
  const f = openBox("Briefing du matin");
  const time = field(f, "Heure", Device.briefingTime() || "07:30", "time");
  put(f, "small", "Android peut décaler légèrement l’envoi pour économiser la batterie.");
  btn(
    f,
    "Enregistrer",
    () => {
      const [h, m] = time.value.split(":").map(Number);
      if (!(h >= 0 && h < 24)) return time.focus();
      sendSnapshot();
      Device.briefing(h, m || 0);
      finish();
      toast("Briefing programmé");
    },
    "primary",
  );
  if (Device.briefingTime())
    btn(f, "Désactiver", () => {
      Device.briefing(-1, 0);
      finish();
    });
  btn(f, "Fermer", closeBox);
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
    }),
  );
}
function agenda() {
  const c = card("Agenda · 24 h", "", "calendar", "var(--orange)");
  c.id = "agenda";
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
      () => {
        db.accounts["cal " + account] = space === "Pro" ? "Perso" : "Pro";
        finish();
      },
      "chip",
    );
  }
  if (!count) put(c, "p", "Aucun rendez-vous dans cet espace.", "muted");
  btn(c, "Ajouter un rendez-vous", () => Device.access("event"), "text");
}
function mails() {
  const kind = sub ? "message" : "mail";
  if (!accts.mail.length && !sub) {
    const e = card("Relie ta boîte mail", "hero", "mail", "var(--blue)");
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
  for (const [title, values, empty] of [
    ["Importants", xs.filter((x) => x.important), "Rien d’important pour l’instant."],
    ["À lire", xs.filter((x) => !x.important && !x.promo), "Tout est lu."],
    ["Promotions et lettres", xs.filter((x) => !x.important && x.promo), ""],
  ]) {
    if (!values.length && !empty) continue;
    const p = card(title + (values.length ? " · " + values.length : ""), "list");
    if (!values.length) put(p, "p", empty, "muted");
    for (const x of values
      .sort((a, b) => (b.time || 0) - (a.time || 0) || b.id - a.id)
      .slice(0, 60))
      mailRow(p, x);
  }
  const tools = put($("root"), "div", "", "actions center");
  if (accts.mail.length) ibtn(tools, "refresh", syncing ? "Relève…" : "Relever", () => syncNow());
  ibtn(tools, "plus", "Importer un texte", () => receive("", ""));
}
function mailRow(p, x) {
  const b = btn(p, "", () => showItem(x), "mail" + (x.fresh ? " unread" : ""));
  const name = x.from || x.source || "?";
  avatar(b, name, colorFor(x.address || name));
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
  const sp = select(f, "Espace de ce compte", ["Pro", "Perso"], x.space);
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
function newNote(space = scope(), title = "", body = "", sticky = false) {
  const n = { id: db.next++, space, title, sticky, blocks: [{ type: "texte", value: body }] };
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
      img.onload = img.onerror = () => URL.revokeObjectURL(url);
      img.src = url;
    }
  };
}
function editNote(n) {
  noteId = n.id;
  go("Organiser", "Note rapide");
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
function noteEditor() {
  const n = db.notes.find((x) => x.id === noteId);
  if (!n) return go("Organiser");
  const c = card(n.sticky ? "Post-it" : "Note rapide", n.sticky ? "sun" : "");
  btn(c, "‹ Notes", () => go("Organiser", "Notes"));
  const title = field(c, "Titre (facultatif)", n.title);
  title.oninput = () => {
    n.title = title.value;
    save();
  };
  select(c, "Espace", ["Pro", "Perso"], n.space).onchange = (e) => {
    n.space = e.target.value;
    save();
  };
  for (const b of n.blocks) {
    const p = put(c, "div", "", "entry");
    if (b.type === "texte") {
      const i = field(p, "Texte", b.value, "textarea");
      i.oninput = () => {
        b.value = i.value;
        save();
      };
    } else if (b.type === "case") {
      field(p, " Coché", b.done, "checkbox").onchange = (e) => {
        b.done = e.target.checked;
        save();
      };
      const i = field(p, "Libellé", b.value);
      i.oninput = () => {
        b.value = i.value;
        save();
      };
    } else if (b.type === "image") displayPhoto(p, b.id).catch(() => toast("Image indisponible"));
    else drawPad(p, b);
  }
  const r = row(c);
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
function addGood(title, space) {
  const v = title.trim();
  if (!v) return;
  const x = db.goods.find(
    (x) => x.space === space && x.title.toLocaleLowerCase() === v.toLocaleLowerCase(),
  );
  if (x) x.bought = false;
  else db.goods.push({ id: db.next++, title: v, space, bought: false, times: 0 });
}
function shopping() {
  const c = card("Ma liste de courses");
  const input = field(c, "Article");
  const sp = select(c, "Espace", ["Pro", "Perso"], scope());
  btn(
    c,
    "Ajouter",
    () => {
      addGood(input.value, sp.value);
      finish();
    },
    "primary",
  );
  for (const x of db.goods.filter((x) => visible(x) && !x.bought)) {
    const label = field(c, " " + x.title + " · " + x.space, false, "checkbox");
    label.onchange = () => {
      x.bought = true;
      x.times++;
      finish();
    };
  }
  const h = card("Déjà achetés");
  const suggestions = db.goods
    .filter((x) => visible(x) && x.bought)
    .sort((a, b) => b.times - a.times);
  if (!suggestions.length) put(h, "small", "Les articles cochés seront proposés ici.");
  for (const x of suggestions)
    btn(h, "+ " + x.title, () => {
      x.bought = false;
      finish();
    });
}
function lists() {
  const c = card("Mes listes");
  btn(c, "Créer une liste", () => {
    const f = openBox("Nouvelle liste");
    const title = field(f, "Nom"),
      sp = select(f, "Espace", ["Pro", "Perso"], scope());
    btn(
      f,
      "Créer",
      () => {
        if (!title.value.trim()) return;
        db.lists.push({ id: db.next++, title: title.value.trim(), space: sp.value, rows: [] });
        finish();
      },
      "primary",
    );
    btn(f, "Annuler", closeBox);
  });
  for (const x of db.lists.filter(visible)) {
    const p = card(x.title);
    put(p, "small", x.space);
    for (const it of x.rows)
      field(p, " " + it.title, it.done, "checkbox").onchange = (e) => {
        it.done = e.target.checked;
        save();
      };
    const i = field(p, "Nouvel élément");
    btn(p, "Ajouter", () => {
      if (i.value.trim()) x.rows.push({ title: i.value.trim(), done: false });
      finish();
    });
  }
}
function documentAdded(id, name, space) {
  if (!db.docs.some((x) => x.id === id)) db.docs.unshift({ id, name, space });
  finish();
  toast("Document enregistré");
}
function documents() {
  const c = card("Mes documents");
  const s = select(c, "Ranger dans", ["Pro", "Perso"], scope());
  btn(c, "+ Enregistrer un document", () => Device.pickDoc(s.value), "primary");
  for (const d of db.docs.filter(visible)) {
    const r = put(c, "div", "", "entry");
    btn(r, d.name, () => Device.openDoc(d.id));
    btn(r, d.space, () => {
      d.space = d.space === "Pro" ? "Perso" : "Pro";
      finish();
    });
    btn(r, "Supprimer", () => {
      if (!confirm("Supprimer « " + d.name + " » de l’application ?")) return;
      Device.deleteDoc(d.id);
      db.docs = db.docs.filter((x) => x !== d);
      finish();
    });
  }
}
function organize() {
  if (sub === "Note rapide") return noteEditor();
  if (sub === "Courses") return shopping();
  if (sub === "Listes") return lists();
  if (sub === "Documents") return documents();
  if (sub === "Sauvegarde") return backupPage();
  if (sub === "Notes") {
    const c = card("Notes et post-it", "", "note", "var(--accent-ink)");
    const a = put(c, "div", "", "actions");
    ibtn(a, "plus", "Note", () => editNote(newNote()), "primary");
    ibtn(a, "plus", "Post-it", () => editNote(newNote(scope(), "", "", true)));
    for (const n of db.notes.filter(visible)) {
      const r = put(c, "div", "", n.sticky ? "entry sun" : "entry");
      btn(r, n.title || n.blocks.find((b) => b.value)?.value.slice(0, 45) || "Sans titre", () =>
        editNote(n),
      );
      put(r, "small", n.space);
    }
    return;
  }
  const c = card("Mes priorités", "", "check", "var(--violet)");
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
  const h = card("Mes outils", "", "list", "var(--blue)");
  const g = put(h, "div", "", "tools");
  for (const [l, ic, color, fn] of [
    ["Courses", "cart", "var(--green)", () => go("Organiser", "Courses")],
    ["Listes", "list", "var(--blue)", () => go("Organiser", "Listes")],
    ["Notes", "note", "var(--accent-ink)", () => go("Organiser", "Notes")],
    ["Documents", "doc", "var(--orange)", () => go("Organiser", "Documents")],
    ["Sauvegarde", "cloud", "var(--violet)", () => go("Organiser", "Sauvegarde")],
    ["Coffre", "lock", "#475569", () => Device.vault()],
    ["Comptes", "link", "var(--pink)", () => go("Comptes")],
  ]) {
    const t = btn(g, "", fn, "tool");
    badge(t, ic, color);
    put(t, "span", l);
  }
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
function render() {
  advanceRepeats();
  accts = accounts();
  $("root").replaceChildren();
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
  $("heading").textContent = sub || (page === "Aujourd’hui" ? greeting : page);
  if (sub || page === "Comptes") round($("back"), "back", "Retour", back);
  if (page === "Aujourd’hui" || page === "Mails") {
    if (accts.mail.length || accts.relay.paired)
      round($("actions"), "refresh", "Tout relever", () => syncNow(), syncing ? "spin" : "");
    const k = round($("actions"), "link", "Comptes connectés", () => go("Comptes"));
    if (accts.mail.some((a) => a.error)) k.classList.add("dot");
  }
  if (!["Activité", "Comptes"].includes(page) && sub !== "Note rapide" && sub !== "Sauvegarde") {
    const seg = put($("filter"), "div", "", "segmented");
    for (const v of ["Tout", "Pro", "Perso"])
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
  else if (page === "Organiser") organize();
  else if (page === "Comptes") accountsPage();
  else activity();
}
const PAGES = [
  ["Aujourd’hui", "home"],
  ["Mails", "mail"],
  ["Organiser", "check"],
  ["Activité", "chart"],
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
  btn(c, "Restaurer", importBackup);
  const n = card("Non inclus");
  put(
    n,
    "p",
    "Le coffre (lié à la sécurité de ce téléphone) et la clé API Claude ne sont pas sauvegardés. " +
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
        Device.backup(pw.value, JSON.stringify(payload), JSON.stringify(db.docs.map((d) => d.id)));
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
function importBackup() {
  const f = openBox("Restaurer une sauvegarde");
  put(f, "p", "Les données actuelles de l’application seront remplacées par celles du fichier.");
  const pw = field(f, "Mot de passe de la sauvegarde", "", "password");
  btn(
    f,
    "Choisir le fichier",
    () => {
      if (!pw.value) return pw.focus();
      Device.restore(pw.value);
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
let accts = { mail: [], relay: {}, health: {}, calendar: false, claude: false };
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
      health: a.health || {},
      calendar: !!a.calendar,
      claude: !!a.claude,
    };
  } catch {
    return { mail: [], relay: {}, health: {}, calendar: false, claude: false };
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
        source: "MT5 · automatique",
        values: [money(r.bal, r.cur), signed(r.day, r.cur), signed(r.open, r.cur), String(r.pos)],
      };
      changed = true;
    }
  } catch {}
  try {
    healthData = JSON.parse(Device.health() || "null");
  } catch {}
  if (changed) save();
  // Données de santé de plus de 20 minutes : nouvelle lecture (au premier plan).
  const st = accounts().health;
  if (
    st.granted &&
    Date.now() - healthAsked > 20 * 60000 &&
    (!healthData || Date.now() - healthData.read > 20 * 60000)
  ) {
    healthAsked = Date.now();
    Device.healthRefresh("");
  }
}
function syncNow(quiet) {
  if (syncing) return;
  syncing = true;
  syncQuiet = !!quiet;
  lastSync = Date.now();
  syncToken = String(Date.now());
  Device.sync(syncToken);
  if (!quiet) {
    toast("Relève en cours…");
    render();
  }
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
  if (error) toast(error);
  try {
    healthData = JSON.parse(Device.health() || "null");
  } catch {}
  if (!$("dialog").open) render();
}
function accountsPage() {
  const c = card("Boîtes mail", "", "mail", "var(--blue)");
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
      () => {
        const next = space === "Pro" ? "Perso" : "Pro";
        db.accounts[key] = next;
        Device.mailSpace(a.id, next);
        for (const x of db.items) if (x.mailId && x.account === a.email) x.space = next;
        finish();
      },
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

  const m = card("MetaTrader 5", "", "trend", "var(--green)");
  const rep = accts.relay.report;
  put(
    m,
    "p",
    rep
      ? "Relié · dernier bilan " + ago(rep.t * 1000) + (rep.broker ? " (" + rep.broker + ")" : "")
      : accts.relay.paired
        ? "Code créé : en attente du premier bilan de YellowBrief."
        : "Non relié. Le bilan arrive tout seul une fois l’Expert Advisor installé.",
    rep ? "" : "muted",
  );
  ibtn(
    m,
    "link",
    accts.relay.paired ? "Code et installation" : "Relier MT5",
    mt5Wizard,
    accts.relay.paired ? "" : "primary",
  );

  const s = card("Samsung Health", "", "heart", "var(--pink)");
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

  const g = card("Agenda du téléphone", "", "calendar", "var(--orange)");
  put(
    g,
    "p",
    accts.calendar ? "Autorisé : tes rendez-vous s’affichent sur l’accueil." : "Non autorisé.",
    accts.calendar ? "" : "muted",
  );
  if (!accts.calendar) ibtn(g, "calendar", "Autoriser", () => Device.access("calendar"), "primary");

  const i = card("Assistant IA", "", "sparkle", "var(--violet)");
  put(
    i,
    "p",
    db.ai === "claude" && accts.claude
      ? "Claude · " + db.claudeModel
      : db.ai === "ollama" && db.endpoint
        ? "Ollama · " + db.model
        : "Moteur local, hors ligne. Ajoute Claude pour les demandes longues et les mails.",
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
function mailWizard(id) {
  if (!id) {
    const f = openBox("Ajouter une boîte mail");
    put(f, "p", "Choisis ton fournisseur de messagerie.", "muted");
    const g = put(f, "div", "", "providers");
    for (const [pid, name, color] of PROVIDERS) {
      const b = btn(g, "", () => mailWizard(pid), "provider");
      avatar(b, name, color);
      put(b, "span", name);
    }
    btn(f, "Annuler", closeBox, "text");
    return;
  }
  if (id === "outlook") return outlookWizard();
  const name = PROVIDERS.find((p) => p[0] === id)[1];
  const f = openBox(name);
  const steps = put(f, "ol", "", "steps");
  const appPassword = {
    gmail: "https://myaccount.google.com/apppasswords",
    yahoo: "https://login.yahoo.com/account/security",
    icloud: "https://account.apple.com",
  }[id];
  if (id === "gmail") {
    put(
      steps,
      "li",
      "Google demande un « mot de passe d’application » (16 lettres) à la place de ton mot de passe. La validation en deux étapes doit être activée sur ton compte.",
    );
    const li = put(steps, "li", "Crée-le avec le nom « Yellow » puis copie-le.");
    btn(li, "Créer le mot de passe d’application", () => Device.openLink(appPassword), "text");
    put(steps, "li", "Colle-le ci-dessous, avec ou sans espaces.");
  } else if (id === "yahoo" || id === "icloud") {
    put(
      steps,
      "li",
      (id === "yahoo" ? "Yahoo" : "Apple") +
        " demande un « mot de passe d’application » à la place de ton mot de passe habituel.",
    );
    const li = put(
      steps,
      "li",
      id === "yahoo"
        ? "Sécurité du compte → Générer un mot de passe d’application, nom « Yellow »."
        : "Connexion et sécurité → Mots de passe pour app, nom « Yellow ».",
    );
    btn(li, "Ouvrir la page", () => Device.openLink(appPassword), "text");
    put(steps, "li", "Colle-le ci-dessous.");
  } else if (id === "other") {
    put(
      steps,
      "li",
      "Indique le serveur IMAP de ton fournisseur (connexion sécurisée, port 993), ton adresse et ton mot de passe.",
    );
  } else {
    put(steps, "li", "Utilise ton adresse et ton mot de passe de messagerie habituels.");
    put(
      steps,
      "li",
      "Si la connexion est refusée, vérifie dans ton espace client que l’accès par un logiciel de messagerie (IMAP) est autorisé.",
    );
  }
  const email = field(f, "Adresse mail", "", "email");
  const host = id === "other" ? field(f, "Serveur IMAP", "") : null;
  if (host) host.placeholder = "imap.exemple.fr";
  const pw = field(f, appPassword ? "Mot de passe d’application" : "Mot de passe", "", "password");
  const space = choices(
    f,
    "Espace",
    [
      ["Perso", "Perso"],
      ["Pro", "Pro"],
    ],
    scope(),
  );
  put(
    f,
    "small",
    "Lecture seule. Le mot de passe est vérifié auprès du serveur puis chiffré sur ce téléphone ; il n’est jamais affiché ni sauvegardé.",
    "muted",
  );
  const a = put(f, "div", "", "actions");
  const connect = btn(
    a,
    "Connecter",
    () => {
      if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email.value.trim())) return email.focus();
      if (host && !host.value.trim()) return host.focus();
      if (!pw.value) return pw.focus();
      connect.disabled = true;
      connect.textContent = "Connexion…";
      token = String(Date.now());
      const password = appPassword ? pw.value.replace(/\s+/g, "") : pw.value;
      Device.mailAdd(
        id,
        email.value.trim(),
        password,
        host ? host.value.trim() : "",
        993,
        space.value,
        token,
      );
      pw.value = "";
    },
    "primary",
  );
  btn(a, "Retour", () => mailWizard(), "text");
}
function mailAdded(t, error) {
  if (error) {
    if (t === token && $("dialog").open) {
      const b = $("form").querySelector("button.primary");
      if (b) {
        b.disabled = false;
        b.textContent = "Connecter";
      }
    }
    return toast(error);
  }
  if (t === token) closeBox();
  pull();
  render();
  toast("Boîte reliée : tes mails arrivent");
}
function outlookWizard() {
  const f = openBox("Outlook / Hotmail");
  put(
    f,
    "p",
    "Microsoft n’accepte plus les mots de passe : Yellow utilise la connexion Microsoft officielle. Une seule fois, déclare Yellow dans ton compte Microsoft (environ 5 minutes).",
  );
  const steps = put(f, "ol", "", "steps");
  const s1 = put(
    steps,
    "li",
    "Ouvre Microsoft Entra avec ton compte Microsoft, puis Inscriptions d’applications → Nouvelle inscription.",
  );
  btn(
    s1,
    "Ouvrir Microsoft Entra",
    () =>
      Device.openLink(
        "https://entra.microsoft.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade",
      ),
    "text",
  );
  put(
    steps,
    "li",
    "Nom : Yellow. Types de comptes : « comptes dans un annuaire organisationnel et comptes Microsoft personnels ».",
  );
  const s3 = put(
    steps,
    "li",
    "URI de redirection : plateforme « Client public/natif (mobile et bureau) », adresse fr.jour.assistant://oauth, puis Inscrire.",
  );
  btn(s3, "Copier l’adresse", () => Device.copy("fr.jour.assistant://oauth"), "text");
  put(steps, "li", "Copie l’« ID d’application (client) » et colle-le ci-dessous.");
  const email = field(f, "Adresse Outlook ou Hotmail", "", "email");
  const client = field(f, "ID d’application (client)", db.outlookClient || "");
  client.placeholder = "00000000-0000-0000-0000-000000000000";
  const space = choices(
    f,
    "Espace",
    [
      ["Perso", "Perso"],
      ["Pro", "Pro"],
    ],
    scope(),
  );
  const a = put(f, "div", "", "actions");
  btn(
    a,
    "Se connecter avec Microsoft",
    () => {
      const error = Device.outlook(email.value.trim(), client.value.trim(), space.value);
      if (error) return toast(error);
      db.outlookClient = client.value.trim();
      save();
      closeBox();
      toast("Connecte-toi dans le navigateur, Yellow se rouvrira ensuite");
    },
    "primary",
  );
  btn(a, "Retour", () => mailWizard(), "text");
  put(
    f,
    "small",
    "Plus simple si tu as Gmail : dans Outlook.com → Paramètres → Courrier → Transfert, transfère tes mails vers Gmail et relie seulement Gmail.",
    "muted",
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
  btn(
    s1,
    "Télécharger YellowBrief.mq5",
    () =>
      Device.openLink(
        "https://github.com/jdejaune-sys/Yellow-assistant-/raw/main/mt5/YellowBrief.mq5",
      ),
    "text",
  );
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
    go("Organiser");
    taskForm();
  } else if (kind === "voice") {
    go("Aujourd’hui");
    const a = assistant();
    listen(a.input, a.propose);
  } else if (kind === "buy") {
    go("Organiser", "Courses");
    $("root").querySelector("input")?.focus();
  } else if (kind === "note") editNote(newNote());
  else if (kind === "accounts") go("Comptes");
  else go("Aujourd’hui");
}
$("form").onsubmit = (e) => e.preventDefault();
$("dialog").addEventListener("close", () => {
  if (!$("dialog").open) token = "";
});
accts = accounts();
pull();
render();
// Relève automatique à l’ouverture puis au retour dans l’application (5 minutes au plus).
function refresh() {
  if (document.hidden) return;
  pull();
  if (!$("dialog").open) render();
  const a = accounts();
  if ((a.mail.length || a.relay.paired) && Date.now() - lastSync > 5 * 60000) syncNow(true);
}
setTimeout(refresh, 300);
window.addEventListener("focus", refresh);
document.addEventListener("visibilitychange", refresh);
