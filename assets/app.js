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
  dragItem,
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
function card(t, cls = "") {
  const c = put($("root"), "section", "", cls);
  put(c, "h2", t);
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
  const box = put(p, "div", "", "entry");
  btn(box, x.title || "Sans objet", fn);
  badges(row(box), x);
  if (x.source) put(box, "small", [x.source, x.account].filter(Boolean).join(" · "));
  if (x.reminder)
    put(
      box,
      "p",
      "Rappel · " + pretty(x.reminder) + (x.repeat ? " · " + repeatLabel(x.repeat) : ""),
    );
  return box;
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
  const f = openBox(x.title);
  put(f, "small", [x.source, x.account, x.space].filter(Boolean).join(" · "));
  put(f, "p", x.body);
  const r = row(f);
  for (const [t, u, i] of quadrants) btn(r, t, () => classify(x, u, i));
  btn(f, "Demander à l’assistant", () => assistant(x));
  btn(f, "Modifier le rappel", () => taskForm(x));
  btn(f, "Traité", () => done(x));
  btn(f, "Fermer", closeBox);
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
  btn(f, "Proposer une action", fallback, "primary");
  btn(f, "🎤 Dicter", () => listen(q, fallback));
  if (aiReady())
    btn(f, "Analyser avec mon IA", () => {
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
  btn(f, "Configurer mon IA", modelSettings);
  btn(f, "Fermer", closeBox);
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
  const a = activeItems().filter((x) => x.fresh && (x.important || x.task || x.kind !== "mail"));
  const h = card("Nouveau à traiter · " + a.length);
  if (!a.length) put(h, "p", "Aucune nouvelle priorité.");
  for (const x of a.slice(-5).reverse()) line(h, x, () => showItem(x));
  btn(h, "Demander à l’assistant", () => assistant(), "primary");
  btn(h, "+ Note rapide", () => editNote(newNote()));
  for (const key of ["MT5", "Samsung Health"]) {
    const c = card(key, key === "MT5" ? "hero" : "");
    const v = db.metrics[key];
    if (v) {
      const labels =
        key === "MT5"
          ? ["Solde", "Clôturé", "Latent", "Positions ouvertes"]
          : ["Sommeil", "Énergie"];
      v.values.forEach((s, i) => {
        if (s) put(c, "p", labels[i] + " · " + s);
      });
      put(c, "small", (v.source || "Saisie locale") + " · " + pretty(v.time));
    } else put(c, "p", "Aucune donnée renseignée.");
    btn(c, "Saisir le bilan", () => configureMetrics(key));
  }
  const q = card("À traiter");
  btn(
    q,
    "Mails importants · " + activeItems().filter((x) => x.kind === "mail" && x.important).length,
    () => go("Mails"),
  );
  btn(q, "Messages · " + activeItems().filter((x) => x.kind === "message").length, () =>
    go("Mails", "Messages"),
  );
  agenda();
  briefingCard();
}
function briefingCard() {
  const c = card("Briefing du matin");
  const time = Device.briefingTime();
  put(
    c,
    "p",
    time
      ? "Chaque jour à " + time.replace(":", " h ") + " : rendez-vous, priorités et bilans."
      : "Reçois chaque matin une notification avec tes rendez-vous, tes priorités et tes bilans.",
  );
  btn(c, time ? "Modifier l’heure" : "Activer", briefingSettings, time ? "" : "primary");
  if (time)
    btn(c, "Voir maintenant", () => {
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
      fresh: db.items.filter((x) => x.fresh && !x.done && !x.trash).length,
      mt5: line("MT5", ["Solde", "Clôturé", "Latent", "Positions"], mt5),
      health: line("Santé", ["Sommeil", "Énergie"], health),
    }),
  );
}
function agenda() {
  const c = card("Calendrier · prochaines 24 h");
  const a = JSON.parse(Device.agenda());
  if (a === null) btn(c, "Afficher mes rendez-vous", () => Device.access("calendar"));
  else {
    let count = 0;
    for (const [t, time, account] of a) {
      const space = db.accounts["cal " + account] || "Perso";
      if (!visible({ space })) continue;
      count++;
      const r = row(c);
      put(r, "span", pretty(time) + " · " + t);
      btn(r, space, () => {
        db.accounts["cal " + account] = space === "Pro" ? "Perso" : "Pro";
        finish();
      });
    }
    if (!count) put(c, "p", "Aucun rendez-vous dans cet espace.");
  }
  btn(c, "Ajouter un rendez-vous", () => Device.access("event"));
}
function mails() {
  const c = card(sub || "Boîte de réception");
  btn(c, "Importer du texte", () => receive("", ""));
  btn(c, sub ? "Mails" : "Messages", () => go("Mails", sub ? "" : "Messages"));
  put(c, "small", "Partage un texte depuis une autre application ou colle-le ici.");
  const all = activeItems().filter((x) => x.kind === (sub ? "message" : "mail"));
  const accounts = [
    "Tous",
    ...new Set(all.map((x) => [x.source, x.account].filter(Boolean).join(" · "))),
  ];
  if (!accounts.includes(filterAccount)) filterAccount = "Tous";
  select(c, "Compte", accounts, filterAccount).onchange = (e) => {
    filterAccount = e.target.value;
    render();
  };
  const xs = all.filter(
    (x) =>
      filterAccount === "Tous" ||
      [x.source, x.account].filter(Boolean).join(" · ") === filterAccount,
  );
  for (const [title, values] of [
    ["Sujets importants", xs.filter((x) => x.important)],
    ["Proposés à la suppression", xs.filter((x) => !x.important && x.promo)],
    ["Autres", xs.filter((x) => !x.important && !x.promo)],
  ]) {
    const p = card(title);
    if (!values.length) put(p, "small", "Aucun élément.");
    for (const x of values.sort((a, b) => Number(b.urgent) - Number(a.urgent) || b.id - a.id)) {
      const box = line(p, x, () => showItem(x));
      box.draggable = true;
      box.ondragstart = () => (dragItem = x);
      btn(box, "Classer", () => showItem(x));
      btn(box, "Règle", () => ruleForm(x));
      if (x.promo && !x.important)
        btn(box, "Retirer de Jour", () => {
          if (confirm("Retirer cet extrait de l’assistant ? Le mail reste dans ta boîte.")) {
            x.trash = true;
            finish();
          }
        });
    }
  }
  const drop = card("Déposer dans mes priorités");
  for (const [t, u, i] of quadrants) {
    const b = btn(drop, t, () => toast("Ouvre un mail puis choisis son classement."));
    b.ondragover = (e) => e.preventDefault();
    b.ondrop = (e) => {
      e.preventDefault();
      if (dragItem) classify(dragItem, u, i);
      dragItem = null;
    };
  }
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
    ctx.strokeStyle = "#105a52";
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
    const c = card("Notes et post-it");
    btn(c, "+ Note rapide", () => editNote(newNote()));
    btn(c, "+ Post-it", () => editNote(newNote(scope(), "", "", true)));
    for (const n of db.notes.filter(visible)) {
      const r = put(c, "div", "", n.sticky ? "entry sun" : "entry");
      btn(r, n.title || n.blocks.find((b) => b.value)?.value.slice(0, 45) || "Sans titre", () =>
        editNote(n),
      );
      put(r, "small", n.space);
    }
    return;
  }
  const c = card("Mes priorités");
  btn(c, "+ Tâche", () => taskForm(), "primary");
  const xs = activeItems()
    .filter((x) => x.kind === "task" || x.task)
    .sort((a, b) => 2 * b.important + b.urgent - (2 * a.important + a.urgent) || b.id - a.id);
  for (const x of xs) {
    const l = line(c, x, () => openTask(x.id));
    btn(l, "✓ Terminer", () => done(x));
  }
  if (!xs.length) put(c, "p", "Aucune tâche en cours.");
  const h = card("Mes outils");
  for (const l of ["Courses", "Listes", "Notes", "Documents", "Sauvegarde"])
    btn(h, l, () => go("Organiser", l));
  btn(h, "Coffre", () => Device.vault());
  const completed = db.items.filter((x) => x.done && visible(x));
  if (completed.length) {
    const p = card("Terminées");
    for (const x of completed)
      btn(p, "Rouvrir · " + x.title, () => {
        x.done = false;
        x.reminder = "";
        x.repeat = "";
        finish();
      });
  }
}
function activity() {
  const c = card("Temps d’utilisation");
  for (const n of [1, 7])
    btn(
      c,
      n === 1 ? "Aujourd’hui" : "7 jours",
      () => {
        period = n;
        render();
      },
      n === period ? "active" : "",
    );
  const usage = JSON.parse(Device.usage(period));
  if (!usage) {
    put(c, "p", "Autorise Yellow Assistant à consulter les statistiques Android.");
    btn(c, "Ouvrir les réglages", () => Device.access("usage"));
    return;
  }
  usage.sort((a, b) => b[1] - a[1]);
  const total = usage.reduce((t, x) => t + x[1], 0);
  put(c, "h2", Math.round(total / 60000) + " min");
  for (const [title, ms] of usage.slice(0, 20)) {
    put(c, "p", title + " · " + Math.round(ms / 60000) + " min");
    const progress = put(c, "progress");
    progress.max = usage[0][1];
    progress.value = ms;
  }
}
function render() {
  advanceRepeats();
  const pages = ["Aujourd’hui", "Mails", "Organiser", "Activité"];
  $("root").replaceChildren();
  $("filter").replaceChildren();
  $("nav").replaceChildren();
  $("date").textContent = new Date().toLocaleDateString("fr-FR", {
    weekday: "long",
    day: "numeric",
    month: "long",
  });
  $("heading").textContent = sub || page;
  if (page !== "Activité" && sub !== "Note rapide" && sub !== "Sauvegarde")
    for (const v of ["Tout", "Pro", "Perso"])
      btn(
        $("filter"),
        v,
        () => {
          db.filter = v;
          save();
          render();
        },
        db.filter === v ? "active" : "",
      );
  for (const p of pages) btn($("nav"), p, () => go(p), page === p ? "active" : "");
  if (page === pages[0]) home();
  else if (page === pages[1]) mails();
  else if (page === pages[2]) organize();
  else activity();
}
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
  else go("Aujourd’hui");
}
$("form").onsubmit = (e) => e.preventDefault();
$("dialog").addEventListener("close", () => {
  if (!$("dialog").open) token = "";
});
render();
window.addEventListener("focus", () => {
  if (!document.hidden) {
    if (page === "Activité" && !$("dialog").open) render();
  }
});
