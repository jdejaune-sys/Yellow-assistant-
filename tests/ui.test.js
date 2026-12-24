const { chromium } = require("playwright");
const fs = require("fs");
const path = require("path");
const ASSETS = path.join(__dirname, "..", "assets");
const OUT = require("os").tmpdir();
const mock = `
window.calls = [];
const rec = (name) => (...args) => { window.calls.push([name, ...args]); };
let briefing = "", claudeKey = false, restored = null;
const pad = (n) => String(n).padStart(2, "0");
const isoLocal = (d) => d.getFullYear() + "-" + pad(d.getMonth() + 1) + "-" + pad(d.getDate());
function forecast(name, lat, lon) {
  const days = [], hours = [], now = new Date();
  for (let i = 0; i < 14; i++) days.push(isoLocal(new Date(now.getFullYear(), now.getMonth(), now.getDate() + i)));
  const h0 = new Date(now.getFullYear(), now.getMonth(), now.getDate(), now.getHours());
  for (let i = 0; i < 24; i++) { const d = new Date(h0.getTime() + i * 3600000); hours.push(isoLocal(d) + "T" + pad(d.getHours()) + ":00"); }
  const codes = [61, 3, 2, 0, 80, 95, 71, 1, 45, 63, 2, 0, 3, 81];
  return { place: { name, lat, lon }, t: Date.now(), error: "", data: {
    current: { temperature_2m: 6.4, apparent_temperature: 3.1, weather_code: 61, wind_speed_10m: 14.2, is_day: 1 },
    hourly: { time: hours, temperature_2m: hours.map((x, i) => 4 + (i % 12) / 2), weather_code: hours.map((x, i) => codes[i % 14]), precipitation_probability: hours.map((x, i) => (i * 7) % 90) },
    daily: { time: days, weather_code: codes, temperature_2m_max: days.map((x, i) => 8 + (i % 5)), temperature_2m_min: days.map((x, i) => -1 + (i % 4)), precipitation_probability_max: days.map((x, i) => (i * 13) % 100), precipitation_sum: days.map((x, i) => (i % 3) * 1.5), wind_speed_10m_max: days.map(() => 22), sunrise: days.map((d) => d + "T08:05"), sunset: days.map((d) => d + "T16:55") },
  } };
}
window.Device = {
  agenda: () => JSON.stringify([["Dentiste", Date.now() + 3600000, "Perso"]]),
  usage: () => "null", access: rec("access"), alarm: rec("alarm"), pickDoc: rec("pickDoc"),
  openDoc: rec("openDoc"), deleteDoc: rec("deleteDoc"), vault: rec("vault"),
  model: rec("model"), claude: rec("claude"),
  claudeKey: (k) => { window.calls.push(["claudeKey", k]); claudeKey = !!k; return true; },
  claudeReady: () => claudeKey,
  museKey: (k) => { window.calls.push(["museKey", k]); mock.museKey = !!k; return true; },
  museReady: () => !!mock.museKey, muse: rec("muse"),
  listen: rec("listen"),
  briefing: (h, m) => { window.calls.push(["briefing", h, m]); briefing = h < 0 ? "" : String(h).padStart(2,"0") + ":" + String(m).padStart(2,"0"); },
  briefingTime: () => briefing, briefingNow: rec("briefingNow"), snapshot: rec("snapshot"),
  briefingSet: (h, m, wake) => { window.calls.push(["briefingSet", h, m, wake]); briefing = h < 0 ? "" : String(h).padStart(2,"0") + ":" + String(m).padStart(2,"0"); mock.wake = wake; },
  briefingInfo: () => JSON.stringify({ time: briefing, wake: !!mock.wake, next: briefing ? Date.now() + 8 * 3600000 : 0, alarm: mock.alarm }),
  statusColor: rec("statusColor"), paste: () => mock.clip || "",
  tailscaleRestart: () => { window.calls.push(["tailscaleRestart"]); return mock.tailscale || "ok"; },
  // Agendas du téléphone (calendrier de l’onglet Agenda)
  calendars: () => "[]", monthEvents: () => "[]", saveCalendarVisibility: () => true, addEventOn: rec("addEventOn"),
  // Tâches dans Google Agenda
  taskCalendar: () => JSON.stringify(mock.gcal || { allowed: false, id: -1, name: "" }),
  taskCalendars: () => JSON.stringify([[7, "Julien", "julien@example.test", true], [3, "Agenda local", "Téléphone", false]]),
  taskCalendarAccess: () => { window.calls.push(["taskCalendarAccess"]); mock.gcal = { allowed: true, id: -1, name: "" }; setTimeout(() => gcalAllowed(true), 10); },
  taskCalendarSet: (id, name) => { window.calls.push(["taskCalendarSet", id, name]); mock.gcal = id < 0 ? { allowed: true, id: -1, name: "" } : { allowed: true, id, name }; },
  taskEvent: (ev, task, title, start) => { window.calls.push(["taskEvent", ev, task, title, start]); return ev || 500 + task; },
  taskEventRemove: (ev, task) => { window.calls.push(["taskEventRemove", ev, task]); return true; },
  weather: () => JSON.stringify(mock.weather || {}),
  weatherSearch: (name, token) => { window.calls.push(["weatherSearch", name]); setTimeout(() => weatherFound(token, JSON.stringify(/^ly/i.test(name) ? [{ name: "Lyon", detail: "Rhône, Auvergne-Rhône-Alpes, France", lat: 45.7578, lon: 4.8351 }, { name: "Lyons-la-Forêt", detail: "Eure, Normandie, France", lat: 49.4, lon: 1.47 }] : []), ""), 20); },
  weatherSet: (name, lat, lon, token) => { window.calls.push(["weatherSet", name, lat, lon]); mock.weather = forecast(name, lat, lon); setTimeout(() => weatherReady(token, ""), 20); },
  weatherRefresh: (token) => { window.calls.push(["weatherRefresh"]); if (mock.weather) mock.weather.t = Date.now(); setTimeout(() => weatherReady(token, ""), 20); },
  locationAllowed: () => !mock.locDenied,
  weatherLocate: (token) => { window.calls.push(["weatherLocate"]); if (mock.locDenied) return setTimeout(() => weatherReady(token, "Position refusée : choisis une ville"), 20); mock.weather = forecast("Villeurbanne", 45.77, 4.88); Object.assign(mock.weather.place, { mode: "gps", located: Date.now() }); setTimeout(() => weatherReady(token, ""), 20); },
  weatherRemove: () => { window.calls.push(["weatherRemove"]); mock.weather = null; },
  openMedia: (url) => { window.calls.push(["openMedia", url]); return /^https:/.test(url) ? "" : "Lien invalide"; },
  appInstalled: (id) => id === "lidl" && !!mock.lidl,
  openApp: (id) => { window.calls.push(["openApp", id]); return mock.lidl ? "" : "store"; },
  v10Connect: (address, password, token) => {
    window.calls.push(["v10Connect", address, password]);
    setTimeout(() => {
      if (password !== "bon") return v10Ready(token, "Mot de passe du tableau refusé");
      mock.v10 = { configured: true, address: "http://" + address, checked: Date.now(), error: "", report: mock.v10report() };
      v10Ready(token, "");
    }, 20);
  },
  v10Remove: () => { window.calls.push(["v10Remove"]); mock.v10 = {}; },
  // Sheet TurboTracker : scores Samsung Health envoyés par le script Google
  turbo: () => JSON.stringify(mock.turbo),
  turboScript: (sheet) => { window.calls.push(["turboScript", sheet]); return sheet.includes("/spreadsheets/d/") ? "var SHEET_ID = 'x';" : ""; },
  turboConnect: (url, sheet, t) => { window.calls.push(["turboConnect", url, sheet]); const q = mock.turbo.pending || []; mock.turbo = { ...mock.turbo, configured: true, name: "TurboTracker", pending: [], sent: q.length ? { date: q[0], at: Date.now() } : mock.turbo.sent }; setTimeout(() => turboReady(t, ""), 20); },
  turboScores: (date, s, e, t) => { window.calls.push(["turboScores", date, s, e]); mock.turbo = mock.turbo.configured ? { ...mock.turbo, sent: { date, at: Date.now() }, pending: [] } : { ...mock.turbo, pending: [date] }; setTimeout(() => turboSent(t, ""), 20); },
  turboRemove: () => { window.calls.push(["turboRemove"]); mock.turbo = { configured: false, pending: [] }; },
  printNote: rec("printNote"), backup: rec("backup"), restore: rec("restore"),
  restoredData: () => { const r = window.__restore; window.__restore = null; return r; },
  // Comptes connectés (état simulé dans window.mock)
  accounts: () => JSON.stringify({ mail: mock.accounts, relay: { paired: mock.paired, checked: 0, report: mock.report }, v10: mock.v10, health: { available: true, granted: mock.granted, total: 7, android: mock.android || 34, background: !!mock.background, morning: mock.granted ? new Date(new Date().setHours(30, 30, 0, 0)).getTime() : 0 }, calendar: true, claude: claudeKey }),
  mailAdd: (provider, email, password, host, port, space, token) => {
    window.calls.push(["mailAdd", provider, email, password, host, port, space]);
    setTimeout(() => {
      if (password === "refus") return mailAdded(token, "Identifiants refusés : utilise un mot de passe d’application Google");
      mock.accounts.push({ id: "a" + mock.accounts.length, provider, label: provider === "gmail" ? "Gmail" : provider, email, space, lastSync: Date.now(), error: "" });
      const now = Date.now();
      mock.box.push(
        { seq: 1, id: "a0:1:10", provider: "Gmail", email, space, from: "Cabinet Martin", address: "contact@martin.fr", subject: "Facture de novembre à valider", date: now - 3600000, snippet: "Bonjour, vous trouverez ci-joint la facture de novembre.", seen: false, important: true },
        { seq: 2, id: "a0:1:11", provider: "Gmail", email, space, from: "Boutique Mode", address: "news@boutique.fr", subject: "Soldes : -50 % ce week-end", date: now - 7200000, snippet: "Profitez de nos soldes. Se désabonner", seen: false, important: false },
        { seq: 3, id: "a0:1:12", provider: "Gmail", email, space, from: "Léa", address: "lea@exemple.fr", subject: "Dîner samedi ?", date: now - 600000, snippet: "On se retrouve à 20 h ?", seen: true, important: false },
      );
      mailAdded(token, "");
    }, 20);
  },
  mailRemove: (id) => { window.calls.push(["mailRemove", id]); mock.accounts = mock.accounts.filter((a) => a.id !== id); },
  mailSpace: rec("mailSpace"),
  mailDelete: (ids, token) => { window.calls.push(["mailDelete", ids]); const list = JSON.parse(ids); setTimeout(() => mailDeleted(token, JSON.stringify({ deleted: list, error: "" })), 20); },
  outlook: (email, client, space) => { window.calls.push(["outlook", email, client, space]); return /^[0-9a-f-]{36}$/.test(client) ? "" : "ID d’application (client) invalide"; },
  mails: (since) => JSON.stringify(mock.box.filter((m) => m.seq > (since > mock.box.length ? 0 : since))),
  sync: (t) => { window.calls.push(["sync", t]); setTimeout(() => synced(t), 20); },
  relayCode: () => { mock.paired = true; return "MFRG-GZDF-MZTW-Q2LK-NNWG-23TP-OBYX-E4ZT"; },
  relayReset: () => { window.calls.push(["relayReset"]); mock.paired = false; mock.report = null; },
  mt5: () => JSON.stringify(mock.v10.configured ? mock.v10.report : mock.report),
  widgetSet: rec("widgetSet"),
  marketClosed: () => !!mock.closed,
  mt5Sync: (t) => { window.calls.push(["mt5Sync"]); if (mock.v10.configured && mock.v10next) { mock.v10.report = mock.v10next; mock.v10next = null; } setTimeout(() => mt5Synced(t), 20); },
  share: rec("share"), copy: rec("copy"), openLink: rec("openLink"), healthSettings: rec("healthSettings"),
  healthAsk: () => { window.calls.push(["healthAsk"]); mock.granted = 7; mock.health = { ...mock.sample }; setTimeout(() => healthReady("", ""), 20); },
  health: () => JSON.stringify(mock.health),
  healthRefresh: (t) => { window.calls.push(["healthRefresh", t]); setTimeout(() => healthReady(t, ""), 20); },
  // Réveil Yellow et actualités
  wake: () => {
    const at = (a) => new Date(new Date().setHours(24 + a.hour, a.minute, 0, 0)).getTime();
    const alarms = mock.alarms.map(({ skip, ...a }) => ({ ...a, next: a.on ? at(a) : 0, skipped: skip || 0 }));
    const first = alarms.filter((a) => a.next).sort((a, b) => a.next - b.next)[0];
    return JSON.stringify({ alarms, feedName: mock.news.name || "Journal d’Europe 1", custom: !!mock.news.feed, next: first ? first.next : 0, nextId: first ? first.id : 0, snooze: 0, snoozeId: 0, exact: true, fullScreen: mock.fullScreen, notifications: true, battery: false, state: 0 });
  },
  wakeSet: (json) => {
    window.calls.push(["wakeSet", json]);
    const o = JSON.parse(json);
    const a = { id: o.id || Math.max(0, ...mock.alarms.map((x) => x.id)) + 1, on: o.on !== false, hour: o.hour, minute: o.minute, days: o.days, news: !!o.news, snoozeMin: o.snoozeMin || 9, label: o.label || "" };
    const i = mock.alarms.findIndex((x) => x.id === a.id);
    if (i >= 0) mock.alarms[i] = a; else mock.alarms.push(a);
    return "";
  },
  wakeRemove: (id) => { window.calls.push(["wakeRemove", id]); mock.alarms = mock.alarms.filter((x) => x.id !== id); },
  wakeUnskip: (id) => { window.calls.push(["wakeUnskip", id]); mock.alarms = mock.alarms.map(({ skip, ...a }) => (a.id === id ? a : { ...a, skip })); },
  // Minuteur (Countdown.java)
  timer: () => JSON.stringify({ ...mock.timer, exact: true, notifications: true }),
  timerStart: (json) => { window.calls.push(["timerStart", json]); const o = JSON.parse(json); mock.timer = { end: Date.now() + o.ms, left: 0, total: o.ms, label: o.label || "" }; return ""; },
  timerPause: () => { window.calls.push(["timerPause"]); mock.timer = { ...mock.timer, left: mock.timer.end - Date.now(), end: 0 }; },
  timerResume: () => { window.calls.push(["timerResume"]); mock.timer = { ...mock.timer, end: Date.now() + mock.timer.left, left: 0 }; },
  timerCancel: () => { window.calls.push(["timerCancel"]); mock.timer = { ...mock.timer, end: 0, left: 0 }; },
  newsSet: (feed, name) => { window.calls.push(["newsSet", feed, name]); mock.news = { feed, name }; return ""; },
  wakeTest: rec("wakeTest"), wakeAccess: rec("wakeAccess"), newsStop: rec("newsStop"),
  newsPlay: (feed, name) => { window.calls.push(["newsPlay", feed, name]); return ""; },
  newsSearch: (term, t) => { window.calls.push(["newsSearch", term]); setTimeout(() => newsFound(t, JSON.stringify(term.includes("Europe") ? [{ name: "Le journal Europe 1", author: "Europe 1", feed: "https://feeds.exemple.fr/europe1-journal.xml" }, { name: "Europe 1 Matin", author: "Europe 1", feed: "https://feeds.exemple.fr/e1-matin.xml" }] : []), ""), 20); },
  newsCheck: (url, t) => { window.calls.push(["newsCheck", url]); setTimeout(() => newsChecked(t, JSON.stringify(url.includes("spotify") ? { error: "Ce lien n’est pas un flux de podcast : cherche l’émission par son nom" } : { feed: url, name: "Le journal Europe 1", episode: "Le journal de 7h", date: Date.now() - 3600000, live: false })), 20); },
};
const mock = (window.mock = {
  locDenied: true,
  alarms: [], timer: { end: 0, left: 0, total: 0, label: "" }, news: { feed: "", name: "" }, samsung: false, fullScreen: false,
  accounts: [], box: [], paired: false, report: null, granted: 0, health: null, v10: {}, clip: "", turbo: { configured: false, pending: [] },
  alarm: new Date(new Date().setHours(30, 30, 0, 0)).getTime(),
  // Bilan tel que V10.parse le lit sur la page Trades d’exemple du tableau ClaudeV10.
  v10report: () => ({ cur: "$", t: Math.floor(Date.now() / 1000), src: "v10", v: 2,
    dayText: "+958 $", day: 958, weekFrom: "05/10", weekText: "+4 251 $", week: 4251,
    pos: 2, openText: "+247 $", open: 247, dayLiveText: "+1 205 $", dayLive: 1205,
    eqText: "201 235 $", eq: 201235, balText: "200 988 $", bal: 200988, gainDay: "0,31 %", gainWeek: "0,62 %",
    dd: "0,12 %", hbAge: "il y a 25 min", hbTime: "09/10 18:00", broker: "Broker fictif", pause: "spread trop large" }),
  sample: {
    read: Date.now(), steps: 6240, stepGoal: 8000, stepsWeek: [],
    sleep: { start: Date.now() - 9 * 3600000, end: Date.now() - 1800000, asleep: 452, deep: 78, rem: 96, light: 262, other: 0, awake: 16, inBed: 468, stages: true },
    rhr: 56, rhrKind: "repos", rhrBaseline: 58, workouts: [["Course à pied", 42, Date.now() - 86400000]],
    weight: 71.4, spo2: 97, scores: { sleep: 84, sleepLabel: "Bon", form: 79, formLabel: "Bon" }, missing: [],
  },
});
window.confirm = (m) => ((window.lastConfirm = m), true);
`;
(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 412, height: 915 }, deviceScaleFactor: 1 });
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  page.on("console", (m) => { if (m.type() === "error") errors.push(m.text()); });
  await page.addInitScript(mock);
  await page.route("https://jour.invalid/**", (route) => {
    const p = new URL(route.request().url()).pathname;
    const file = path.join(ASSETS, p);
    if (!["/index.html", "/dates.js", "/app.js", "/style.css", "/lidl.png", "/franprix.png", "/deezer.png", "/redtv.png", "/gymglish.png", "/duocards.png"].includes(p)) return route.fulfill({ status: 404, body: "" });
    const type = p.endsWith(".html") ? "text/html" : p.endsWith(".js") ? "application/javascript" : p.endsWith(".png") ? "image/png" : "text/css";
    route.fulfill({ status: 200, contentType: type, body: fs.readFileSync(file) });
  });
  await page.goto("https://jour.invalid/index.html");
  let fail = 0;
  const check = (label, cond) => { console.log((cond ? "OK   " : "ÉCHEC") + " " + label); if (!cond) fail++; };
  const calls = () => page.evaluate(() => window.calls);
  // Bouton par son texte : celui de la fenêtre ouverte d’abord (la routine du matin a aussi « Enregistrer »).
  const clickText = async (t) => {
    const d = page.locator("dialog[open] button", { hasText: t });
    return ((await d.count()) ? d : page.locator("button", { hasText: t })).first().click();
  };
  const inDialog = (t) => page.locator("dialog button", { hasText: t }).first().click();

  check("Accueil affiché", await page.locator("text=À traiter").count() > 0);
  check("Tuiles à relier", (await page.locator(".tile").count()) === 4 && (await page.locator(".tile", { hasText: "Mails" }).textContent()).includes("Relier"));
  check("Carte briefing affichée", await page.locator("text=Briefing du matin").count() > 0);
  await page.waitForTimeout(100);
  check("Position demandée une fois pour la météo", (await calls()).filter((x) => x[0] === "weatherLocate").length === 1 && (await page.evaluate(() => db.locAsked)) === true);
  check("Météo en bas de l’accueil", (await page.evaluate(() => [...document.querySelectorAll("main section")].pop().id)) === "meteo" && (await page.locator("#meteo").textContent()).includes("Utiliser ma position"));
  await page.screenshot({ path: OUT + "/home.png", fullPage: true });

  // Assistant local : répétition hebdomadaire
  await page.locator("section", { hasText: "À traiter" }).locator("button", { hasText: "Assistant" }).click();
  await page.fill("dialog textarea", "Rappelle-moi tous les lundis à 9h de faire le point hebdo");
  await clickText("Proposer une action");
  const title = await page.inputValue("dialog input[type=text]");
  const rem = await page.inputValue("dialog input[type=datetime-local]");
  const rep = await page.locator("dialog select").nth(2).inputValue();
  check(`Proposition : « ${title} », ${rem}, ${rep}`, title === "faire le point hebdo" && /T09:00$/.test(rem) && new Date(rem).getDay() === 1 && rep === "week");
  await page.screenshot({ path: OUT + "/proposition.png" });
  await clickText("Valider");
  let c = await calls();
  const alarm = c.filter((x) => x[0] === "alarm").pop();
  check("Alarme répétée programmée " + JSON.stringify(alarm), alarm && alarm[3] === "faire le point hebdo" && alarm[4] === "week");

  // Terminer une tâche répétée la reprogramme
  check("Barre du bas : Accueil, Agenda, Mails, Réveil, Outils", (await page.locator("nav button").allTextContents()).join(",") === "Accueil,Agenda,Mails,Réveil,Outils");
  check("Espaces Tout, Pro et Perso seulement", (await page.locator("#filter button").allTextContents()).join(",") === "Tout,Pro,Perso");
  await page.locator("nav button", { hasText: "Agenda" }).click();
  const before = await page.evaluate(() => db.items.find((x) => x.repeat).reminder);
  await page.locator("button.tick").first().click();
  const after = await page.evaluate(() => db.items.find((x) => x.repeat));
  check(`Tâche répétée avancée ${before} → ${after.reminder}`, !after.done && new Date(after.reminder) - new Date(before) === 7 * 86400000);

  // Courses via l’assistant
  await page.evaluate(() => { const a = assistant(); a.input.value = "ajoute du lait à la liste de courses"; a.propose(); });
  check("Courses : " + await page.inputValue("dialog input[type=text]"), (await page.inputValue("dialog input[type=text]")) === "du lait" && (await page.locator("dialog select").first().inputValue()) === "Courses");
  await page.evaluate(() => closeBox());

  // Dictée depuis le widget
  await page.evaluate(() => quick("voice"));
  c = await calls();
  const listen = c.filter((x) => x[0] === "listen").pop();
  check("Dictée lancée par le widget", !!listen);
  await page.evaluate((t) => dictated(t, "demain à 8h appeler le garage"), listen[1]);
  check("Dictée → proposition : " + await page.inputValue("dialog input[type=text]"), (await page.inputValue("dialog input[type=text]")) === "appeler le garage");
  await page.evaluate(() => closeBox());

  // Réglage de Claude puis analyse
  await page.evaluate(() => modelSettings());
  await page.locator("dialog select").first().selectOption("claude");
  await page.fill("dialog input[type=password]", "sk-ant-test");
  await page.screenshot({ path: OUT + "/reglages-ia.png" });
  await clickText("Enregistrer");
  check("Clé et moteur enregistrés", (await page.evaluate(() => db.ai)) === "claude" && (await calls()).some((x) => x[0] === "claudeKey" && x[1] === "sk-ant-test"));
  check("Clé absente du stockage de la page", !(await page.evaluate(() => localStorage.getItem("jour-v1"))).includes("sk-ant-test"));
  await page.evaluate(() => assistant());
  await page.fill("dialog textarea", "relancer le client Dupont vendredi");
  await clickText("Analyser avec mon IA");
  c = await calls();
  const cl = c.filter((x) => x[0] === "claude").pop();
  check("Appel Claude avec le modèle " + (cl && cl[1]), cl && cl[1] === "claude-opus-5-5" && cl[2].includes("relancer le client Dupont"));
  await page.evaluate((t) => modelResult(t, JSON.stringify({ action: "task", title: "Relancer Dupont", space: "Pro", urgent: false, important: true, reminder: "2030-01-04T09:00", repeat: "" })), cl[3]);
  check("Réponse Claude présentée pour validation", (await page.inputValue("dialog input[type=text]")) === "Relancer Dupont");
  await page.evaluate(() => closeBox());
  await page.evaluate(() => { const a = assistant(); a.input.value = "x"; });
  await clickText("Analyser avec mon IA");
  const cl2 = (await calls()).filter((x) => x[0] === "claude").pop();
  await page.evaluate((t) => modelResult(t, null, "Clé API Claude refusée."), cl2[3]);
  check("Erreur Claude affichée", (await page.textContent("#status")).includes("Clé API Claude refusée"));
  await page.evaluate(() => closeBox());

  // Muse (Meta) : clé chiffrée par le téléphone, envoi confirmé vers api.meta.ai
  await page.evaluate(() => modelSettings());
  await page.locator("dialog select").first().selectOption("muse");
  check("Muse : clé et modèle proposés", (await page.inputValue("dialog input[type=text]")) === "muse-spark-1.3");
  await page.fill("dialog input[type=password]", "meta-test-key");
  await clickText("Enregistrer");
  check("Muse : clé et moteur enregistrés", (await page.evaluate(() => db.ai)) === "muse" && (await calls()).some((x) => x[0] === "museKey" && x[1] === "meta-test-key") && !(await page.evaluate(() => localStorage.getItem("jour-v1"))).includes("meta-test-key"));
  await page.evaluate(() => { const a = assistant(); a.input.value = "relancer le client Dupont vendredi"; });
  await clickText("Analyser avec mon IA");
  const mu = (await calls()).filter((x) => x[0] === "muse").pop();
  check("Muse : envoi confirmé vers api.meta.ai, modèle " + (mu && mu[1]), mu && mu[1] === "muse-spark-1.3" && mu[2].includes("relancer le client Dupont") && (await page.evaluate(() => window.lastConfirm)).includes("api.meta.ai"));
  await page.evaluate((t) => modelResult(t, JSON.stringify({ action: "task", title: "Relancer Dupont", space: "Pro", urgent: false, important: true, reminder: "", repeat: "" })), mu[3]);
  check("Muse : proposition présentée pour validation", (await page.inputValue("dialog input[type=text]")) === "Relancer Dupont");
  await page.evaluate(() => { closeBox(); db.ai = "claude"; save(); });

  // Boîte Gmail : mot de passe d’application, relève et classement
  await page.locator("nav button", { hasText: "Accueil" }).click();
  await page.locator("header button[aria-label='Comptes connectés']").click();
  check("Page Comptes connectés", (await page.textContent("#heading")) === "Comptes" && (await page.locator("section", { hasText: "Boîtes mail" }).count()) > 0);
  await page.screenshot({ path: OUT + "/comptes.png", fullPage: true });
  const stepTitle = () => page.textContent("dialog .wiz-title");
  const stepCount = () => page.textContent("dialog .wiz small");
  await clickText("Ajouter une boîte mail");
  check("Assistant mail : étape 1 adresse", (await stepTitle()) === "Ton adresse mail" && (await stepCount()).startsWith("Étape 1 sur"));
  await inDialog("Suivant");
  check("Adresse incomplète refusée", (await stepTitle()) === "Ton adresse mail" && (await page.textContent("#status")).includes("incomplète"));
  await page.fill("dialog input[type=email]", "moi@gmail.com");
  check("Gmail reconnu à la saisie", (await page.textContent("dialog")).includes("Fournisseur : Gmail"));
  await inDialog("Suivant");
  check("Étape 2 : validation en deux étapes (2 sur 5)", (await stepTitle()) === "Validation en deux étapes" && (await stepCount()) === "Étape 2 sur 5");
  await inDialog("Ouvrir la validation en deux étapes");
  await inDialog("Elle est activée");
  await page.screenshot({ path: OUT + "/assistant-mail.png" });
  await inDialog("Ouvrir la page Google");
  check("Lien vers les mots de passe d’application Google", (await calls()).some((x) => x[0] === "openLink" && x[1] === "https://myaccount.google.com/apppasswords"));
  await inDialog("J’ai copié le mot de passe");
  check("Étape 4 : coller le mot de passe", (await stepTitle()) === "Coller le mot de passe d’application");
  await page.fill("dialog input[type=password]", "refus");
  check("Compteur de lettres", (await page.textContent("dialog")).includes("5 lettres sur 16"));
  await inDialog("Se connecter");
  await page.waitForTimeout(100);
  check("Refus : écran d’erreur avec remède", (await stepTitle()) === "Connexion refusée" && (await page.textContent("dialog")).includes("16 lettres, pas ton mot de passe Google"));
  await page.screenshot({ path: OUT + "/assistant-refus.png" });
  await inDialog("Recréer le mot de passe");
  check("Retour à la création du mot de passe", (await stepTitle()) === "Créer le mot de passe d’application");
  await inDialog("J’ai copié le mot de passe");
  await page.evaluate(() => (mock.clip = "abcd efgh ijkl mnop"));
  await inDialog("Coller");
  check("Collé depuis le presse-papiers", (await page.inputValue("dialog input[type=password]")) === "abcd efgh ijkl mnop" && (await page.textContent("dialog")).includes("16 lettres : c’est bon"));
  await inDialog("Se connecter");
  await page.waitForTimeout(100);
  const add = (await calls()).filter((x) => x[0] === "mailAdd").pop();
  check("Boîte transmise sans espaces " + JSON.stringify(add), add[1] === "gmail" && add[2] === "moi@gmail.com" && add[3] === "abcdefghijklmnop" && add[5] === 993);
  check("Écran de réussite", (await stepTitle()) === "Boîte reliée");
  await inDialog("Terminé");
  check("Mails importés", (await page.evaluate(() => db.items.filter((x) => x.mailId).length)) === 3 && (await page.locator("dialog[open]").count()) === 0);
  check("Mot de passe absent du stockage", !(await page.evaluate(() => localStorage.getItem("jour-v1"))).includes("abcdefghijklmnop"));
  check("Mot de passe oublié par l’assistant", (await page.evaluate(() => wiz.data.password)) === "");
  // Détection des autres fournisseurs
  for (const [email, expected] of [["moi@orange.fr", "Mot de passe de la messagerie"], ["moi@exemple.org", "Serveur de messagerie"], ["moi@icloud.com", "Créer le mot de passe d’application"]]) {
    await page.evaluate(() => mailWizard());
    await page.fill("dialog input[type=email]", email);
    await inDialog("Suivant");
    check(email + " → " + expected, (await stepTitle()) === expected);
  }
  check("Serveur deviné", (await page.evaluate(() => { mailWizard(); wiz.data.email = "moi@exemple.org"; wiz.data.provider = "other"; wiz.at = 1; wizShow(); return document.querySelector("dialog input").value; })) === "imap.exemple.org");
  await page.evaluate(() => closeBox());
  await page.evaluate(() => go("Mails"));
  check("Mails : fond orange léger et barre d’état assortie", (await page.evaluate(() => document.documentElement.classList.contains("mail-tab") && getComputedStyle(document.body).backgroundColor)) === "rgb(255, 240, 226)" && (await calls()).filter((x) => x[0] === "statusColor").pop()[1] === "#fff0e2");
  const imp = await page.locator("section", { hasText: "Importants" }).textContent();
  const promo = await page.locator("section", { hasText: "Promotions" }).textContent();
  check("Facture en important, soldes en promotions", imp.includes("Facture de novembre") && promo.includes("Soldes"));
  await page.screenshot({ path: OUT + "/mails.png", fullPage: true });
  await page.locator("button.mail", { hasText: "Facture de novembre" }).click();
  check("Mail ouvert : expéditeur et extrait", (await page.textContent("dialog")).includes("Cabinet Martin") && (await page.textContent("dialog")).includes("facture de novembre"));
  await page.locator("dialog button", { hasText: "Urgent et important" }).click();
  check("Mail classé en priorité", await page.evaluate(() => db.items.find((x) => x.mailId === "a0:1:10").task === true));
  await page.evaluate(() => { pull(); render(); });
  check("Pas de doublon à la relève suivante", (await page.evaluate(() => db.items.filter((x) => x.mailId).length)) === 3);
  await page.evaluate(() => { db.mailSeq = 150; mock.box.push({ seq: 4, id: "b0:1:1", provider: "Gmail", email: "moi@gmail.com", space: "Perso", from: "Banque", address: "info@banque.fr", subject: "Relevé disponible", date: Date.now(), snippet: "Votre relevé", seen: false, important: false }); pull(); });
  check("Numéros repris après restauration", (await page.evaluate(() => [db.mailSeq, db.items.filter((x) => x.mailId).length].join())) === "4,4");
  // Suppression dans la boîte : un mail, puis toutes les promotions
  await page.evaluate(() => { page = "Mails"; render(); });
  await page.locator("button.mail", { hasText: "Relevé disponible" }).click();
  page.once("dialog", (d) => d.accept());
  await page.locator("dialog button.danger", { hasText: "Supprimer" }).click();
  await page.waitForTimeout(100);
  let del = (await calls()).filter((x) => x[0] === "mailDelete").pop();
  check("Mail mis à la corbeille " + (del && del[1]), del && del[1] === '["b0:1:1"]' && (await page.evaluate(() => db.items.find((x) => x.mailId === "b0:1:1").trash)) === true && (await page.textContent("#status")).includes("corbeille"));
  check("Mail retiré de la liste", (await page.locator("button.mail", { hasText: "Relevé disponible" }).count()) === 0);
  page.once("dialog", (d) => d.accept());
  await page.locator("section", { hasText: "Promotions" }).locator("button", { hasText: "Tout mettre à la corbeille" }).click();
  await page.waitForTimeout(100);
  del = (await calls()).filter((x) => x[0] === "mailDelete").pop();
  check("Promotions mises à la corbeille", del[1] === '["a0:1:11"]' && (await page.locator("section", { hasText: "Promotions" }).count()) === 0);

  // Suppression multiple : « Sélectionner », appui long, tout / aucun, puis corbeille groupée
  await page.evaluate(() => {
    const now = Date.now();
    for (const [k, t, mid] of [[1, "Sélection un", "c0:1:1"], [2, "Sélection deux", "c0:1:2"], [3, "Sélection trois", ""]])
      db.items.push({ id: db.next++, kind: "mail", space: "Perso", source: "Gmail", account: "moi@gmail.com", from: "Expéditeur " + k, title: t, body: "Texte " + k, time: now - k * 60000, ...(mid ? { mailId: mid } : {}) });
    save();
    go("Mails");
  });
  await page.locator(".chips button", { hasText: "Sélectionner" }).click();
  check("Sélection : barre affichée, rien de choisi", (await page.textContent("#pickbar .pick-count")) === "Touche les mails à supprimer" && (await page.locator("#pickbar .pick-del").isDisabled()) && (await page.locator(".chips button", { hasText: "Sélectionner" }).count()) === 0);
  await page.locator("button.mail", { hasText: "Sélection un" }).click();
  await page.locator("button.mail", { hasText: "Sélection trois" }).click();
  check("Sélection : deux mails choisis sans ouvrir de volet", (await page.textContent("#pickbar .pick-count")) === "2 sélectionnés" && (await page.locator("button.mail.picked").count()) === 2 && (await page.locator("dialog[open]").count()) === 0 && !(await page.locator("#pickbar .pick-del").isDisabled()));
  await page.locator("button.mail", { hasText: "Sélection trois" }).click();
  check("Sélection : un mail retiré", (await page.textContent("#pickbar .pick-count")) === "1 sélectionné" && (await page.locator("button.mail", { hasText: "Sélection trois" }).getAttribute("aria-pressed")) === "false");
  await page.locator("#pickbar .pick-all").click();
  const allRows = await page.locator("button.mail").count();
  check("Sélection : tout (" + allRows + ")", (await page.locator("button.mail.picked").count()) === allRows && (await page.textContent("#pickbar .pick-all")) === "Aucun");
  await page.screenshot({ path: OUT + "/mails-selection.png" });
  await page.locator("#pickbar .pick-all").click();
  check("Sélection : aucun", (await page.locator("button.mail.picked").count()) === 0 && (await page.textContent("#pickbar .pick-all")) === "Tout");
  await page.locator("button.mail", { hasText: "Sélection un" }).click();
  await page.locator("button.mail", { hasText: "Sélection deux" }).click();
  await page.locator("button.mail", { hasText: "Sélection trois" }).click();
  await page.locator("#pickbar .pick-del").click();
  await page.waitForTimeout(100);
  const ask = await page.evaluate(() => window.lastConfirm);
  del = (await calls()).filter((x) => x[0] === "mailDelete").pop();
  check("Sélection : confirmation " + ask, ask.startsWith("Supprimer ces 3 messages ?") && ask.includes("corbeille de leur boîte") && ask.includes("retirés de Yellow"));
  check("Sélection : mails à la corbeille, autre retiré " + (del && del[1]), del && del[1] === '["c0:1:1","c0:1:2"]' && (await page.evaluate(() => db.items.filter((x) => x.title.startsWith("Sélection") && x.trash).length)) === 3 && (await page.locator("#pickbar").count()) === 0 && (await page.locator("button.mail", { hasText: "Sélection" }).count()) === 0);
  await page.evaluate(() => {
    for (const k of [4, 5]) db.items.push({ id: db.next++, kind: "mail", space: "Perso", source: "Gmail", account: "moi@gmail.com", from: "Appui " + k, title: "Appui " + k, time: Date.now() - k * 1000, mailId: "c0:1:" + k });
    render();
  });
  const held = await page.locator("button.mail", { hasText: "Appui 4" }).boundingBox();
  await page.mouse.move(held.x + 60, held.y + held.height / 2);
  await page.mouse.down();
  await page.waitForTimeout(650);
  await page.mouse.up();
  await page.waitForTimeout(50);
  check("Appui long : sélection avec ce mail", (await page.locator("#pickbar").count()) === 1 && (await page.locator("button.mail.picked").count()) === 1 && (await page.locator("button.mail.picked", { hasText: "Appui 4" }).count()) === 1 && (await page.locator("dialog[open]").count()) === 0);
  await page.locator("#pickbar button[aria-label='Annuler la sélection']").click();
  check("Sélection annulée", (await page.locator("#pickbar").count()) === 0 && (await page.locator("button.mail.picked").count()) === 0);
  await page.locator("button.mail", { hasText: "Appui 5" }).click();
  check("Hors sélection, un mail s’ouvre", (await page.locator("dialog[open]").count()) === 1);
  await page.evaluate(() => closeBox());
  await page.evaluate(() => startPicking());
  check("Retour Android : quitte la sélection", (await page.evaluate(() => back())) === true && (await page.locator("#pickbar").count()) === 0 && (await page.evaluate(() => page)) === "Mails");

  // Volets : glisser vers le bas ferme la feuille (vrais évènements tactiles)
  const cdp = await page.context().newCDPSession(page);
  await cdp.send("Emulation.setTouchEmulationEnabled", { enabled: true, maxTouchPoints: 1 });
  // Les mouvements arrivent environ toutes les 50 ms : 8 pas font un geste lent, 1 pas un geste vif.
  const swipe = async (x, y1, y2, ms = 240, steps = 8) => {
    await cdp.send("Input.dispatchTouchEvent", { type: "touchStart", touchPoints: [{ x, y: y1 }] });
    for (let i = 1; i <= steps; i++) {
      await page.waitForTimeout(ms / steps);
      await cdp.send("Input.dispatchTouchEvent", { type: "touchMove", touchPoints: [{ x, y: y1 + ((y2 - y1) * i) / steps }] });
    }
    await cdp.send("Input.dispatchTouchEvent", { type: "touchEnd", touchPoints: [] });
    await page.waitForTimeout(320);
  };
  const sheet = async (n) => {
    await page.evaluate((n) => { const f = openBox("Volet d’essai"); for (let i = 0; i < n; i++) put(f, "p", "Ligne " + i); btn(f, "Fermer", closeBox, "text"); }, n);
    await page.waitForTimeout(300);
    return await page.locator("dialog").boundingBox();
  };
  let box = await sheet(3);
  await swipe(200, box.y + 30, box.y + 60);
  check("Volet : petit glissement, reste ouvert et revient", (await page.locator("dialog[open]").count()) === 1 && (await page.evaluate(() => $("dialog").style.transform)) === "");
  await swipe(200, box.y + 30, box.y - 120);
  check("Volet : glisser vers le haut ne ferme pas", (await page.locator("dialog[open]").count()) === 1);
  await swipe(200, box.y + 30, box.y + 260);
  check("Volet : glisser vers le bas le ferme", (await page.locator("dialog[open]").count()) === 0 && (await page.evaluate(() => $("dialog").style.transform)) === "");
  box = await sheet(14);
  check("Volet haut pour le geste rapide", box.height > 400);
  await swipe(200, box.y + 30, box.y + 120, 0, 1);
  check("Volet : geste rapide le ferme", (await page.locator("dialog[open]").count()) === 0);
  box = await sheet(80);
  await page.evaluate(() => ($("dialog").scrollTop = 400));
  await swipe(200, box.y + 200, box.y + 500);
  const top = await page.evaluate(() => $("dialog").scrollTop);
  check("Volet défilé : glisser remonte le contenu sans fermer (" + top + ")", (await page.locator("dialog[open]").count()) === 1 && top < 400);
  await page.evaluate(() => closeBox());
  await cdp.send("Emulation.setTouchEmulationEnabled", { enabled: false });
  await cdp.detach();

  // Outlook : deux solutions, puis connexion Microsoft pas à pas
  await page.evaluate(() => mailWizard());
  await page.fill("dialog input[type=email]", "moi@outlook.fr");
  await inDialog("Suivant");
  check("Outlook : choix transfert ou Microsoft", (await page.locator("dialog button.option").count()) === 2);
  await page.locator("dialog button.option", { hasText: "Transférer vers Gmail" }).click();
  await inDialog("Ouvrir le transfert Outlook");
  check("Outlook : lien du transfert", (await calls()).some((x) => x[0] === "openLink" && x[1].startsWith("https://outlook.live.com/")));
  await inDialog("C’est fait");
  check("Outlook : Gmail déjà relié", (await page.textContent("dialog")).includes("moi@gmail.com est déjà reliée"));
  await inDialog("Retour");
  await inDialog("Retour");
  await page.locator("dialog button.option", { hasText: "Connexion Microsoft" }).click();
  await inDialog("Suivant");
  await inDialog("Copier l’adresse");
  check("Outlook : adresse de redirection copiée", (await calls()).some((x) => x[0] === "copy" && x[1] === "fr.jour.assistant://oauth"));
  await inDialog("Suivant");
  await page.fill("dialog input", "abc");
  await inDialog("Se connecter avec Microsoft");
  check("Outlook : identifiant invalide signalé", (await page.textContent("#status")).includes("ID incomplet"));
  await page.fill("dialog input", "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0");
  await inDialog("Se connecter avec Microsoft");
  check("Outlook : connexion Microsoft lancée", (await calls()).some((x) => x[0] === "outlook" && x[1] === "moi@outlook.fr" && x[2] === "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0") && (await page.evaluate(() => db.outlookClient)) === "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0");

  // MT5 : code de jumelage puis bilan reçu automatiquement
  await page.evaluate(() => mt5Wizard());
  check("Code de jumelage affiché", (await page.textContent("dialog .code")).includes("MFRG-GZDF"));
  await page.screenshot({ path: OUT + "/mt5.png" });
  await inDialog("Copier");
  check("Code copié", (await calls()).some((x) => x[0] === "copy" && x[1].startsWith("MFRG")));
  await page.evaluate(() => { mock.report = { v: 2, t: Math.floor(Date.now() / 1000) - 120, cur: "EUR", bal: 10250.5, eq: 10310.2, day: 182.4, open: 59.7, pos: 2, broker: "Démo" }; });
  await inDialog("Vérifier maintenant");
  await page.waitForTimeout(100);
  check("Bilan MT5 importé", (await page.evaluate(() => db.metrics.MT5.auto.day)) === 182.4);
  await page.evaluate(() => go("Aujourd’hui"));
  const tileEA = (await page.locator(".tile", { hasText: "MT5" }).textContent()).replace(/\s/g, " ");
  check("Tuile MT5 : solde et positions en cours " + tileEA, tileEA.includes("MT5 · solde") && tileEA.includes("10 250,50 EUR") && tileEA.includes("En cours +59,70 EUR · 2 pos.") && (await page.locator(".tile", { hasText: "MT5" }).locator("small.pos").count()) === 1);
  const tiles = await page.evaluate(() => [mt5Tile(undefined), mt5Tile({ values: ["5 000 €", "+20 €", "-12,5 €", "1"] }), mt5Tile({ auto: { bal: 100, cur: "EUR", pos: 0 } })].map((t) => [t.value, t.sub, t.tone].join("|")));
  check("Tuile MT5 : à relier, saisie, sans position " + tiles.join(" / "), tiles[0] === "Relier|Solde et positions|" && tiles[1] === "5 000 €|En cours -12,5 € · 1 pos.|neg" && tiles[2].endsWith("|Aucune position en cours|") && tiles[2].startsWith("100"));
  const relaySum = (await page.locator("#mt5 .mt5-sum").textContent()).replace(/\s/g, " ");
  const relayRecap = (await page.locator("#mt5 .recap-bal").textContent() + " | " + await page.locator("#mt5 table.recap").textContent()).replace(/\s/g, " ");
  check("Récapitulatif MT5 (EA) : solde, PNL du jour, semaine inconnue " + relayRecap, relayRecap.startsWith("Solde total10 250,50 EUR") && relayRecap.includes("PNLJourSemaineTotal+182,40 EUR–") && !relayRecap.includes("Panier"));
  check("Résumé MT5 (EA) : en cours et équité " + relaySum, relaySum.includes("Positions en cours+59,70 EUR2 positions ouvertes") && relaySum.includes("Équité10 310,20 EUR"));
  const dates = await page.evaluate(() => [tradingDay(1796419800), tradingDay(1796423400), tradingDay(1783114200), tradingWeek(1796414400), tradingWeek(1796590800), serverOffset(1772953140000), serverOffset(1772953200000), serverOffset(1793512800000)].join(" "));
  check("Jour et semaine de bourse (UTC+2 l’hiver, UTC+3 l’été) " + dates, dates === "2026-12-04 2026-12-05 2026-07-04 2026-11-30 2026-11-30 2 3 2");
  const totals = await page.evaluate(() => {
    const t = Math.floor(Date.now() / 1000);
    const v = { t, cur: "$", day: 958, week: 4251 };
    const y = { t: t - 60, cur: "USD", day: 1500, week: 5000 };
    const acct = { ...v, acctDay: 1180.4, acctWeek: 4600.25, basketDay: 222, basketWeek: 350 };
    return [mt5Totals(v, y, false), mt5Totals(v, { ...y, day: 40, week: 100 }, true), mt5Totals(v, { ...y, week: undefined }, false), mt5Totals(v, { ...y, t: t - 86400 * 7 }, false), mt5Totals(acct, y, false), mt5Totals({ ...v, acctDay: 1000 }, null, false)].map((o) => JSON.stringify(o));
  });
  check("Totaux : compte commun, panier seul, ancien EA, bilan ancien, tableau prioritaire " + totals.join(" "), totals[0] === '{"day":{"v10":958,"basket":542,"total":1500},"week":{"v10":4251,"basket":749,"total":5000},"cur":"$"}' && totals[1] === '{"day":{"v10":958,"basket":40,"total":998},"week":{"v10":4251,"basket":100,"total":4351},"cur":"$"}' && totals[2] === '{"day":{"v10":958,"basket":542,"total":1500},"week":{"v10":4251},"cur":"$"}' && totals[3] === '{"day":{"v10":958},"week":{"v10":4251},"cur":"$"}' && totals[4] === '{"day":{"v10":958,"total":1180.4,"basket":222},"week":{"v10":4251,"total":4600.25,"basket":350},"cur":"$"}' && totals[5] === '{"day":{"v10":958,"total":1000,"basket":42},"week":{"v10":4251},"cur":"$"}');

  // MT5 par le tableau ClaudeV10
  await page.evaluate(() => mt5Link());
  check("Choix ClaudeV10 recommandé", (await page.locator("dialog button.option").first().textContent()).includes("ClaudeV10 · recommandé"));
  await page.locator("dialog button.option").first().click();
  check("V10 : étape Tailscale", (await page.textContent("dialog .wiz-title")) === "Active Tailscale");
  await inDialog("Suivant");
  await page.fill("dialog input", "http://100.");
  await inDialog("Suivant");
  check("V10 : adresse incomplète refusée", (await page.textContent("dialog .wiz-title")) === "Adresse du tableau");
  await page.fill("dialog input", "100.101.102.103:8765");
  await inDialog("Suivant");
  await page.fill("dialog input[type=password]", "mauvais");
  await inDialog("Connecter");
  await page.waitForTimeout(100);
  check("V10 : mot de passe refusé, remède proposé", (await page.textContent("dialog")).includes("Mot de passe du tableau refusé") && (await page.locator("dialog button", { hasText: "Ressaisir le mot de passe" }).count()) === 1);
  await inDialog("Ressaisir le mot de passe");
  check("V10 : mot de passe effacé", (await page.inputValue("dialog input[type=password]")) === "");
  await page.fill("dialog input[type=password]", "bon");
  await inDialog("Connecter");
  await page.waitForTimeout(100);
  const v10c = (await calls()).filter((x) => x[0] === "v10Connect").pop();
  check("V10 : adresse et mot de passe transmis", v10c[1] === "100.101.102.103:8765" && v10c[2] === "bon" && (await page.locator("dialog[open]").count()) === 0);
  check("V10 : bilan importé", (await page.evaluate(() => db.metrics.MT5.auto.src + " " + db.metrics.MT5.auto.dayText)) === "v10 +958 $");
  check("V10 : mot de passe absent du stockage", !(await page.evaluate(() => localStorage.getItem("jour-v1"))).includes("\"bon\""));
  const tileV10 = (await page.locator(".tile", { hasText: "MT5" }).textContent()).replace(/\s/g, " ");
  check("V10 : tuile solde et positions en cours " + tileV10, tileV10.includes("200 988 $") && tileV10.includes("En cours +247 $ · 2 pos.") && !tileV10.includes("+958 $"));
  await page.locator(".tiles").first().screenshot({ path: OUT + "/tuiles.png" });
  const v10Sum = (await page.locator("#mt5").textContent()).replace(/\s/g, " ");
  check("V10 : récapitulatif et positions " + v10Sum.slice(0, 260), v10Sum.includes("Solde total200 988,00 $") && v10Sum.includes("Total––Panier––Claude V10+958,00 $+4 251,00 $") && v10Sum.includes("Positions en cours+247 $2 positions ouvertes") && v10Sum.includes("Équité201 235 $") && v10Sum.includes("Pause : spread trop large") && (await page.locator("#mt5 .mt5-sum .pos").count()) === 1 && (await page.locator("#mt5 table.recap td.pos").count()) === 2);
  await page.locator("#mt5").screenshot({ path: OUT + "/mt5-resume.png" });
  await page.locator("#mt5 button", { hasText: "Voir le détail" }).click();
  const mt5Text = (await page.locator("#mt5").textContent()).replace(/\s/g, " ");
  check("V10 : détail déplié", ["Jour + latent : +1 205 $", "201 235 $", "200 988 $", "0,31 %", "Broker fictif", "heartbeat il y a 25 min"].every((t) => mt5Text.includes(t)) && (await page.evaluate(() => db.mt5Details)) === true);
  await page.locator("#mt5").screenshot({ path: OUT + "/mt5-v10.png" });
  await page.locator("#mt5 button", { hasText: "Masquer le détail" }).click();
  check("Widget : bilan MT5 signalé", JSON.parse((await calls()).filter((x) => x[0] === "widgetSet").pop()[1]).t === (await page.evaluate(() => db.metrics.MT5.time)));
  const hintOld = (await page.textContent("#mt5 .recap-hint")).replace(/\s/g, " ");
  check("Tableau sans suivi du solde : mise à jour proposée, pas d'EA " + hintOld, (await page.locator("#mt5 button", { hasText: "PNL du panier" }).count()) === 0 && hintOld.includes("mets à jour le tableau ClaudeV10") && !hintOld.includes("YellowBrief") && (await page.locator("#mt5 .recap-hint button", { hasText: "Comment" }).count()) === 1);
  await page.locator("#mt5 .recap-hint button", { hasText: "Comment" }).click();
  const accw = (await page.textContent("dialog")).replace(/\s/g, " ");
  check("Mise à jour du tableau : solde suivi, rien dans MT5, commande git pull", accw.includes("Rien à installer dans MetaTrader 5") && accw.includes("git pull") && !accw.includes("YellowBrief") && (await page.locator("dialog button", { hasText: "Télécharger" }).count()) === 0);
  await page.locator("dialog button", { hasText: "Copier" }).click();
  check("Mise à jour du tableau : commande copiée", (await calls()).some((x) => x[0] === "copy" && x[1].startsWith("nssm stop ClaudeV10Tableau")));
  await page.screenshot({ path: OUT + "/tableau-solde.png" });
  await page.evaluate(() => closeBox());
  // Tableau à jour, suivi commencé dans la journée : chiffres dès minuit (heure serveur).
  await page.evaluate(() => { db.metrics.MT5.auto = { ...db.metrics.MT5.auto, acctTracked: true, acctNote: "solde suivi depuis 09/10 18:00" }; render(); });
  const hintNew = (await page.textContent("#mt5 .recap-hint")).replace(/\s/g, " ");
  check("Suivi du solde commencé : PNL total dès minuit, sans bouton " + hintNew, hintNew.includes("dès minuit, heure serveur (solde suivi depuis 09/10 18:00)") && (await page.locator("#mt5 .recap-hint button").count()) === 0);
  await page.evaluate(() => { db.metrics.MT5.auto = { ...db.metrics.MT5.auto, acctNote: "solde inconnu à minuit" }; render(); });
  check("Suivi du solde interrompu à minuit signalé", (await page.textContent("#mt5 .recap-hint")).includes("ne suivait pas le solde à minuit"));
  await page.evaluate(() => { const a = db.metrics.MT5.auto; delete a.acctTracked; delete a.acctNote; render(); });
  // Relevé du tableau vieux de 2 h (relève bloquée ou Tailscale coupé) : signalé, avec « Relever ».
  await page.evaluate(() => { db.metrics.MT5.auto.t -= 7200; render(); });
  const late = (await page.textContent("#mt5 .late")).replace(/\s/g, " ");
  check("Tableau relevé il y a 2 h : chiffres signalés anciens " + late, late.includes("relevés il y a 2 h : peut-être dépassés") && (await page.locator("#mt5 .late button", { hasText: "Relever" }).count()) === 1);
  const syncsBefore = (await calls()).filter((x) => x[0] === "mt5Sync").length;
  await page.locator("#mt5 .late button", { hasText: "Relever" }).click();
  await page.waitForTimeout(150);
  check("Relever : relève du tableau relancée", (await calls()).filter((x) => x[0] === "mt5Sync").length === syncsBefore + 1 && (await page.textContent("#status")).includes("Relève du tableau"));
  await page.screenshot({ path: OUT + "/mt5-ancien.png" });
  await page.evaluate(() => { db.metrics.MT5.auto.t += 7200; render(); });
  check("Relevé récent : plus d'alerte", (await page.locator("#mt5 .late").count()) === 0);
  const wid = JSON.parse((await calls()).filter((x) => x[0] === "widgetSet").pop()[1]);
  check("Widget : plus de PNL du panier transmis " + JSON.stringify(wid), !("basket" in wid) && wid.separate === false);
  check("Tailscale : raccourci dans le titre de la carte MT5", (await page.locator("#mt5 h2 button.ts").count()) === 1 && (await page.getAttribute("#mt5 h2 button.ts", "aria-label")) === "Relancer la connexion Tailscale");
  await page.locator("#mt5 h2 button.ts").click();
  check("Tailscale : relance demandée, bouton en cours", (await calls()).some((x) => x[0] === "tailscaleRestart") && (await page.locator("#mt5 h2 button.ts.spin").count()) === 1 && (await page.textContent("#status")).includes("Relance de Tailscale"));
  await page.evaluate(() => { tsBusy = false; mock.tailscale = "absent"; render(); });
  await page.locator("#mt5 h2 button.ts").click();
  check("Tailscale absent signalé", (await page.textContent("#status")).includes("pas installé"));
  await page.evaluate(() => { mock.tailscale = ""; });
  // YellowBrief sur le même compte que Claude V10 : total du compte, panier = compte − V10.
  await page.evaluate(() => { mock.report = { v: 2, t: Math.floor(Date.now() / 1000) - 60, cur: "USD", bal: 200990, eq: 201240, day: 1500, week: 5000, open: 247, pos: 2, broker: "Démo" }; render(); });
  const common = (await page.locator("#mt5 table.recap").textContent()).replace(/\s/g, " ");
  check("V10 + YellowBrief même compte : total, panier, V10 jour et semaine " + common, common.includes("Total+1 500,00 $+5 000,00 $Panier+542,00 $+749,00 $Claude V10+958,00 $+4 251,00 $") && (await page.textContent("#mt5 .recap-bal")).replace(/\s/g, " ").includes("200 988,00 $") && (await page.locator("#mt5 button", { hasText: "Renseigner le PNL du panier" }).count()) === 0);
  await page.locator("#mt5").screenshot({ path: OUT + "/mt5-recap.png" });
  await page.evaluate(() => { mock.report = { ...mock.report, week: undefined, t: Math.floor(Date.now() / 1000) - 3600 }; render(); });
  const oldEA = (await page.locator("#mt5").textContent()).replace(/\s/g, " ");
  check("Ancien YellowBrief : semaine inconnue sans proposer d'EA, bilan en retard signalé", !oldEA.includes("installe YellowBrief") && oldEA.includes("Aucun bilan YellowBrief depuis 1 h") && oldEA.includes("Panier+542,00 $–"));
  await page.evaluate(() => { mock.report = { ...mock.report, week: 5000, t: Math.floor(Date.now() / 1000) - 60 }; render(); });
  await page.evaluate(() => { mock.v10next = { ...mock.v10report(), t: Math.floor(Date.now() / 1000) + 5, pos: 3, openText: "+310 $", open: 310 }; lastMt5 = 0; mt5Syncing = false; mt5Now(); });
  await page.waitForTimeout(200);
  const tileLive = (await page.locator(".tile", { hasText: "MT5" }).textContent()).replace(/\s/g, " ");
  check("MT5 : positions relevées seules et affichées " + tileLive, (await calls()).some((x) => x[0] === "mt5Sync") && tileLive.includes("En cours +310 $ · 3 pos.") && (await page.textContent("#mt5-age")).startsWith("Claude V10 relevé à l’instant · YellowBrief il y a 1 min"));
  await page.evaluate(() => { lastMt5 = 0; mt5Now(); });
  await page.waitForTimeout(200);
  check("MT5 : relève sans changement, page gardée", (await page.locator(".tile", { hasText: "MT5" }).textContent()).includes("3 pos."));
  // Week-end, marché fermé : plus de relève chaque minute, Yellow à l’écran ; reprise à la réouverture
  const minuteSyncs = () => calls().then((c) => c.filter((x) => x[0] === "mt5Sync").length);
  const beforeClosed = await minuteSyncs();
  await page.evaluate(() => { mock.closed = true; lastMt5 = 0; mt5Syncing = false; mt5Tick(); });
  check("Marché fermé : pas de relève MT5 chaque minute", (await minuteSyncs()) === beforeClosed);
  await page.evaluate(() => { mock.closed = false; mt5Tick(); });
  check("Marché ouvert : relève MT5 chaque minute", (await minuteSyncs()) === beforeClosed + 1);
  await page.waitForTimeout(100);
  // Compte réel (/reel.json du tableau) : en tête de la tuile et de la carte MT5, Claude V10 dessous
  await page.evaluate(() => { mock.v10 = { ...mock.v10, real: { src: "reel", t: Math.floor(Date.now() / 1000) - 60, cur: "$", bal: 10234.56, eq: 10290.1, pos: 2, open: -55.5, day: 120, week: 340, server: "Courtier-Live" } }; accts = accounts(); render(); });
  const realTile = (await page.locator(".tile", { hasText: "MT5" }).textContent()).replace(/\s/g, " ");
  check("Compte réel : tuile " + realTile, realTile.includes("MT5 réel · solde") && realTile.includes("10 234,56 $") && realTile.includes("En cours −55,50 $ · 2 pos."));
  const realCard = (await page.locator("#mt5").textContent()).replace(/\s/g, " ");
  check("Compte réel : en tête de la carte MT5, Claude V10 dessous", realCard.indexOf("Compte réel") >= 0 && realCard.indexOf("Compte réel") < realCard.indexOf("Claude V10") && realCard.includes("Clôturé du jour+120,00 $") && realCard.includes("Semaine+340,00 $") && realCard.includes("Courtier-Live · relevé"));
  await page.evaluate(() => { mock.v10.real.alert = "S3 cassure atteinte"; accts = accounts(); render(); });
  check("Compte réel : alerte d’arrêt signalée", (await page.locator("#mt5").textContent()).includes("⚠ Arrêt : S3 cassure atteinte") && (await page.locator(".tile", { hasText: "MT5" }).textContent()).includes("⚠ S3 cassure atteinte"));
  await page.locator("#mt5").screenshot({ path: OUT + "/mt5-reel.png" });
  await page.evaluate(() => { mock.v10.real = { src: "reel", partial: true, t: Math.floor(Date.now() / 1000), cur: "$", bal: 100000, week: 412.5, day: -20 }; accts = accounts(); render(); });
  const partTile = (await page.locator(".tile", { hasText: "MT5" }).textContent()).replace(/\s/g, " ");
  check("Compte réel d’après les trades clos : tuile " + partTile, partTile.includes("100 000,00 $") && partTile.includes("Semaine +412,50 $") && (await page.locator("#mt5").textContent()).includes("Solde d’après les trades clos"));
  await page.evaluate(() => { delete mock.v10.real; mock.v10.realError = "Compte réel : /reel.json introuvable sur le tableau (http://100.101.102.103:8765)"; accts = accounts(); render(); });
  check("Compte réel : erreur de lecture affichée, tableau gardé", (await page.locator("#mt5").textContent()).includes("/reel.json introuvable") && (await page.locator(".tile", { hasText: "MT5" }).textContent()).includes("MT5 · solde"));
  await page.evaluate(() => { delete mock.v10.realError; accts = accounts(); render(); });
  // Tableau qui suit le solde du compte : compte entier et panier lus sur le tableau, avant ntfy.
  await page.evaluate(() => { mock.v10next = { ...mock.v10report(), t: Math.floor(Date.now() / 1000) + 8, pos: 3, openText: "+310 $", open: 310, acctDay: 1180, acctWeek: 4600, basketDay: 222, basketWeek: 350, acctTracked: true }; lastMt5 = 0; mt5Syncing = false; mt5Now(); });
  await page.waitForTimeout(200);
  const onTable = (await page.locator("#mt5 table.recap").textContent()).replace(/\s/g, " ");
  check("Tableau + solde suivi : PNL total et panier lus sur le tableau " + onTable, onTable.includes("Total+1 180,00 $+4 600,00 $Panier+222,00 $+350,00 $Claude V10+958,00 $+4 251,00 $") && (await page.textContent("#mt5-age")).startsWith("Mis à jour") && !(await page.textContent("#mt5-age")).includes("YellowBrief") && (await page.locator("#mt5 .recap-hint").count()) === 0);
  await page.locator("#mt5").screenshot({ path: OUT + "/mt5-compte.png" });
  const themes = await page.evaluate(() => ["mail", "health", "mt5"].map((k) => document.querySelectorAll(".tile.theme-" + k).length).join("") + " " + getComputedStyle($("mt5")).backgroundColor + " " + getComputedStyle($("sante")).backgroundColor + " " + getComputedStyle(document.querySelector(".tile.theme-mail")).backgroundColor);
  check("Couleurs : tuiles et cartes Mails orange, Santé vert, MT5 bleu " + themes, themes === "111 rgb(233, 241, 255) rgb(230, 245, 235) rgb(255, 240, 226)");
  await page.evaluate(() => go("Comptes"));
  const acctMt5 = (await page.locator("section", { hasText: "MetaTrader 5" }).textContent()).replace(/\s/g, " ");
  check("Comptes : tableau relié, solde suivi par le tableau " + acctMt5.slice(0, 200), acctMt5.includes("http://100.101.102.103:8765") && acctMt5.includes("PNL total et panierSolde du compte suivi par le tableau") && !acctMt5.includes("YellowBrief") && !acctMt5.includes("Mettre à jour le tableau"));
  await page.evaluate(() => go("Aujourd’hui"));

  // Santé : Health Connect puis scores Yellow
  await page.locator("section", { hasText: "Santé" }).locator("button", { hasText: "Connecter Samsung Health" }).click();
  await page.waitForTimeout(100);
  check("Autorisation Health Connect demandée", (await calls()).some((x) => x[0] === "healthAsk"));
  const sante = (await page.locator("#sante").textContent()).replace(/\s/g, " ");
  check("Scores et mesures affichés", sante.includes("84") && sante.includes("7 h 32") && sante.includes("6 240") && sante.includes("pas ceux de Samsung"));
  await page.evaluate(() => { mock.health = { ...mock.sample, read: Date.now(), scores: { ...mock.sample.scores, sleep: 91 } }; healthAsked = 0; healthData.read = 0; healthNow(5 * 60000); });
  await page.waitForTimeout(200);
  check("Santé : relue automatiquement, score mis à jour", (await calls()).some((x) => x[0] === "healthRefresh" && x[1] === "") && (await page.locator("#sante").textContent()).includes("91") && (await page.textContent("#health-age")).includes("à l’instant"));
  await page.evaluate(() => { healthAsked = 0; healthData.read = 0; healthNow(5 * 60000); });
  await page.waitForTimeout(200);
  check("Santé : relue sans changement, carte gardée", (await calls()).filter((x) => x[0] === "healthRefresh").length >= 2 && (await page.locator("#sante").textContent()).includes("91"));
  await page.evaluate(() => { mock.android = 35; render(); });
  check("Santé : arrière-plan non autorisé signalé", (await page.locator("#sante").textContent()).includes("arrière-plan non autorisée"));
  await page.locator("#sante .wake-warn button", { hasText: "Autoriser" }).click();
  check("Santé : autorisation redemandée", (await calls()).filter((x) => x[0] === "healthAsk").length >= 2);
  await page.evaluate(() => { mock.background = true; render(); });
  check("Santé : arrière-plan autorisé, plus d’alerte", !(await page.locator("#sante").textContent()).includes("arrière-plan non autorisée"));
  check("Santé : prochaine lecture du matin annoncée", (await page.locator("#sante").textContent()).includes("Prochaine lecture du matin demain à 6 h 30 (au réveil, sinon à 9 h)"));
  await page.screenshot({ path: OUT + "/accueil-relie.png", fullPage: true });

  // Briefing
  await page.locator("nav button", { hasText: "Accueil" }).click();
  await page.locator("section", { hasText: "Briefing du matin" }).locator("button", { hasText: "Activer" }).click();
  await page.fill("dialog input[type=time]", "07:15");
  await clickText("Enregistrer");
  c = await calls();
  check("Briefing programmé à 7 h 15, au réveil par défaut", c.some((x) => x[0] === "briefingSet" && x[1] === 7 && x[2] === 15 && x[3] === true));
  check("Briefing au prochain réveil Yellow", (await page.locator("section", { hasText: "Briefing du matin" }).textContent()).includes("Au réveil Yellow : demain à 6 h 30"));
  await page.locator("section", { hasText: "Briefing du matin" }).locator("button", { hasText: "Modifier" }).click();
  await page.waitForTimeout(300);
  await page.screenshot({ path: OUT + "/briefing-form.png" });
  check("Réglage du briefing : réveil Yellow, heure de secours seule", (await page.textContent("dialog")).includes("quand ton réveil Yellow du matin sonne") && (await page.locator("dialog button", { hasText: "À heure fixe" }).count()) === 0 && (await page.textContent("dialog label")).includes("Heure s’il n’y a pas de réveil Yellow"));
  await page.fill("dialog input[type=time]", "06:50");
  await inDialog("Enregistrer");
  check("Heure de secours enregistrée", (await calls()).some((x) => x[0] === "briefingSet" && x[1] === 6 && x[2] === 50 && x[3] === true));
  const snap = JSON.parse(c.filter((x) => x[0] === "snapshot").pop()[1]);
  check("Résumé du briefing : " + JSON.stringify(snap).slice(0, 120), Array.isArray(snap.priorities) && snap.reminders.some((r) => r[2] === "week") && snap.mailSeq === 4);

  // Courses : rayons devinés, créés et réordonnés dans l’appli
  await page.evaluate(() => go("Outils", "Courses"));
  for (const t of ["Pommes", "Lessive", "Jus d’orange", "Truc rare"]) {
    await page.fill("section input", t);
    await page.locator("section button", { hasText: "Ajouter" }).first().click();
  }
  const aisles = await page.locator("section.aisle h3").allTextContents();
  check("Courses rangées par rayon : " + aisles.join(" | "), aisles.join("|") === "Boissons1|Fruits et légumes1|Maison1|Sans rayon1");
  await page.locator("section button", { hasText: "Rayons" }).first().click();
  await page.fill("dialog label input", "Bio");
  await inDialog("Ajouter le rayon");
  await page.locator("dialog button[aria-label='Monter « Maison »']").click();
  await inDialog("Terminé");
  await page.locator("button[aria-label='Rayon de « Pommes »']").click();
  await inDialog("Bio");
  const aisles2 = await page.locator("section.aisle h3").allTextContents();
  check("Rayon créé, article déplacé, ordre modifié : " + aisles2.join(" | "), aisles2.join("|") === "Boissons1|Maison1|Bio1|Sans rayon1");
  await page.fill("section input", "pommes");
  check("Rayon retenu pour un article connu", (await page.locator("section select").first().inputValue()) === (await page.evaluate(() => db.cats.find((c) => c.name === "Bio").id)));
  const checkout = page.locator("section").filter({has:page.getByRole("heading",{name:"En caisse",exact:true})});
  const lidl = checkout.getByRole("button",{name:"Ouvrir Lidl Plus",exact:true});
  await lidl.click();
  check("Play Store ouvert pour Lidl Plus", (await calls()).some(x => x[0]==="openApp" && x[1]==="lidl") && (await page.textContent("#status")).includes("Play Store"));
  await page.evaluate(() => { mock.lidl = true; render(); });
  await lidl.click();
  check("Lidl Plus accessible en caisse", await lidl.count()===1);
  await page.fill("section input", "pommes");
  await page.screenshot({ path: OUT + "/courses.png", fullPage: true });
  await page.locator("section.aisle label", { hasText: "Lessive" }).locator("input").click();
  check("Article coché proposé ensuite", (await page.locator("section", { hasText: "Déjà achetés" }).textContent()).includes("Lessive"));

  await page.getByRole("button", {name:"Gérer", exact:true}).click();
  for (const article of ["Lessive", "Truc rare"]) {
    await page.getByRole("button", { name: "Supprimer « " + article + " »", exact: true }).click();
    check("Article oublié : " + article, await page.evaluate((t) => !db.goods.some(x => x.title === t), article));
  }

  // Réveil : réveils Yellow seulement (plus d’Horloge Samsung), fond jaune léger
  await page.evaluate(() => go("Réveil"));
  const hero = (await page.locator("section.hero").textContent()).replace(/\s/g, " ");
  check("Réveil : prochain réveil Yellow, sans Horloge " + hero.slice(0, 120), hero.includes("Réveils Yellow") && hero.includes("Prochain réveilAucun") && hero.includes("envoie le briefing du matin") && !(await page.textContent("main")).includes("Horloge") && !(await page.evaluate(() => [...document.querySelectorAll("main section")].filter((x) => !x.querySelector(".samsung-scores")).map((x) => x.textContent).join(" "))).includes("Samsung") && (await page.locator("main button", { hasText: "Créer un réveil" }).count()) === 0);
  check("Réveil : fond jaune léger et barre d’état assortie", (await page.evaluate(() => document.documentElement.classList.contains("wake-tab") && getComputedStyle(document.body).backgroundColor)) === "rgb(255, 246, 217)" && (await calls()).filter((x) => x[0] === "statusColor").pop()[1] === "#fff6d9");
  await page.screenshot({ path: OUT + "/reveil-page.png", fullPage: true });
  check("Réveil : une seule carte pour programmer", (await page.locator("main button", { hasText: "Ajouter un réveil" }).count()) === 0 && (await page.locator("main button", { hasText: "Programmer le réveil Yellow" }).count()) === 1);
  await clickText("Programmer le réveil Yellow");
  check("Programmer : réveil Yellow", (await page.textContent("dialog h2")) === "Nouveau réveil Yellow");
  await page.evaluate(() => closeBox());
  check("Carte Routine du matin", (await page.locator("#routine").textContent()).includes("Programme tes podcasts"));

  // Routine du matin : scores Samsung Health de la nuit, envoyés au Sheet TurboTracker
  const today = await page.evaluate(() => localDay());
  const scoresBox = page.locator("#routine .samsung-scores");
  check("Routine : saisie des scores Samsung Health", (await scoresBox.count()) === 1 && (await scoresBox.textContent()).includes("Scores Samsung Health de la nuit") && (await scoresBox.textContent()).includes("Sheet TurboTracker non relié"));
  await scoresBox.locator("input").nth(0).fill("120");
  await scoresBox.locator("button", { hasText: "Enregistrer" }).click();
  check("Score hors limites refusé", (await page.textContent("#status")).includes("0 à 100") && !(await calls()).some((x) => x[0] === "turboScores"));
  await scoresBox.locator("input").nth(0).fill("82");
  await scoresBox.locator("input").nth(1).fill("74");
  await scoresBox.locator("button", { hasText: "Enregistrer" }).click();
  const sent = (await calls()).filter((x) => x[0] === "turboScores").pop();
  check("Scores enregistrés et envoyés pour le jour " + today, JSON.stringify(sent) === JSON.stringify(["turboScores", today, "82", "74"]) && (await page.evaluate(() => db.metrics["Samsung Health"].day + " " + db.metrics["Samsung Health"].values.join("/"))) === today + " 82/74");
  await page.waitForTimeout(60);
  check("Sans Sheet : gardés dans Yellow", (await scoresBox.textContent()).includes("Enregistrés dans Yellow") && (await page.textContent("#status")).includes("Scores enregistrés dans Yellow") && (await scoresBox.locator("button", { hasText: "Mettre à jour" }).count()) === 1);
  await scoresBox.locator("button", { hasText: "Relier" }).click();
  check("Assistant TurboTracker : étape 1 lien du Sheet", (await stepTitle()) === "Lien du Sheet");
  await inDialog("Suivant");
  check("Lien du Sheet manquant refusé", (await stepTitle()) === "Lien du Sheet" && (await page.textContent("#status")).includes("docs.google.com/spreadsheets"));
  const sheetLink = "https://docs.google.com/spreadsheets/d/FAUX_identifiant-de-test_0123456789/edit#gid=0";
  await page.fill("dialog input[type=url]", sheetLink);
  await inDialog("Suivant");
  check("Assistant TurboTracker : étape 2 script", (await stepTitle()) === "Script Google" && (await page.textContent("dialog")).includes("Application Web"));
  await inDialog("Ouvrir script.new");
  await inDialog("Copier le script");
  const cs = await calls();
  check("Script copié pour ce Sheet", cs.some((x) => x[0] === "openLink" && x[1] === "https://script.new") && cs.some((x) => x[0] === "turboScript" && x[1] === sheetLink) && cs.some((x) => x[0] === "copy" && x[1].includes("SHEET_ID")));
  await inDialog("Suivant");
  await page.fill("dialog input[type=url]", "https://script.google.com/macros/s/abc/edit");
  await inDialog("Relier");
  check("URL de script incorrecte refusée", (await stepTitle()) === "Adresse de l’application Web" && (await page.textContent("#status")).includes("/exec"));
  const execUrl = "https://script.google.com/macros/s/AKfy_faux-deploiement/exec";
  await page.fill("dialog input[type=url]", execUrl);
  await inDialog("Relier");
  await page.waitForTimeout(80);
  const tc = (await calls()).filter((x) => x[0] === "turboConnect").pop();
  check("Sheet TurboTracker relié", JSON.stringify(tc) === JSON.stringify(["turboConnect", execUrl, sheetLink]) && !(await page.evaluate(() => $("dialog").open)) && (await page.textContent("#status")).includes("Sheet TurboTracker relié"));
  check("Scores en attente envoyés au Sheet", (await scoresBox.textContent()).includes("Envoyés au Sheet TurboTracker à"));
  await page.screenshot({ path: OUT + "/routine-scores.png", fullPage: true });
  await scoresBox.locator("input").nth(1).fill("");
  await scoresBox.locator("button", { hasText: "Mettre à jour" }).click();
  check("Mise à jour d’un seul score", JSON.stringify((await calls()).filter((x) => x[0] === "turboScores").pop()) === JSON.stringify(["turboScores", today, "82", ""]));
  await page.waitForTimeout(60);
  check("Envoi confirmé", (await page.textContent("#status")).includes("Scores envoyés au Sheet TurboTracker"));
  await page.locator("nav button", { hasText: "Accueil" }).click();
  await page.locator("header button[aria-label='Comptes connectés']").click();
  const ttCard = page.locator("section", { hasText: "Sheet TurboTracker" });
  check("Comptes : carte Sheet TurboTracker reliée", (await ttCard.textContent()).includes("Relié · TurboTracker") && (await ttCard.textContent()).includes("Dernier envoi"));
  await ttCard.locator("button", { hasText: "Retirer" }).click();
  check("Sheet TurboTracker retiré", (await calls()).some((x) => x[0] === "turboRemove") && (await page.evaluate(() => window.lastConfirm)).includes("TurboTracker") && (await page.locator("section", { hasText: "Sheet TurboTracker" }).locator("button", { hasText: "Relier le Sheet" }).count()) === 1);
  await page.evaluate(() => go("Réveil"));

  // Actualités à l’arrêt du réveil Yellow : journal d’Europe 1 par défaut, autre émission
  check("Actualités par défaut : journal d’Europe 1, sans routine Samsung", (await page.locator("#news strong").first().textContent()) === "Journal d’Europe 1" && (await page.locator("#news input[type=checkbox]").count()) === 0 && !(await page.locator("#news").textContent()).includes("routine"));
  await page.locator("#news button.play").click();
  check("Écoute depuis la carte", (await calls()).filter((x) => x[0] === "newsPlay").pop()[1] === "");
  await page.locator("#news button", { hasText: "Changer d’émission" }).click();
  await page.locator("dialog .chips button", { hasText: "Europe 1" }).click();
  await page.waitForSelector("dialog .news-found button.option");
  check("Recherche d’émissions", (await calls()).some((x) => x[0] === "newsSearch" && x[1] === "Europe 1 journal") && (await page.locator("dialog .news-found button.option").count()) === 2);
  await page.screenshot({ path: OUT + "/actualites-recherche.png" });
  await page.locator("dialog .news-found button.option", { hasText: "Le journal Europe 1" }).click();
  await page.waitForSelector("dialog .news-pick");
  check("Dernier épisode affiché", (await page.textContent("dialog .news-pick")).includes("Dernier épisode : Le journal de 7h"));
  await page.screenshot({ path: OUT + "/actualites-choix.png" });
  await inDialog("Écouter");
  check("Écoute d’essai", (await calls()).some((x) => x[0] === "newsPlay" && x[1] === "https://feeds.exemple.fr/europe1-journal.xml" && x[2] === "Le journal Europe 1"));
  await inDialog("Choisir");
  check("Émission enregistrée", (await calls()).some((x) => x[0] === "newsSet" && x[1] === "https://feeds.exemple.fr/europe1-journal.xml" && x[2] === "Le journal Europe 1") && (await page.locator("dialog[open]").count()) === 0 && (await page.locator("#news").textContent()).includes("Le journal Europe 1"));
  await page.locator("#news").screenshot({ path: OUT + "/actualites-reveil.png" });

  // Réveils Yellow : semaine puis week-end, répétition, essai, lien refusé, suppression
  check("Réveil Yellow à programmer", (await page.locator("#wake").textContent()).includes("Programmer le réveil Yellow"));
  await page.locator("#wake button", { hasText: "Programmer le réveil Yellow" }).click();
  await page.fill("dialog input[type=time]", "06:30");
  check("Réveil Yellow : en semaine, actualités, répétition 9 min par défaut", (await page.locator("dialog .days button.active").count()) === 5 && (await page.locator("dialog input[type=checkbox]").isChecked()) && (await page.textContent("dialog .news-source")).includes("Le journal Europe 1") && (await page.inputValue("dialog select")) === "9");
  await page.screenshot({ path: OUT + "/reveil-yellow-form.png" });
  await inDialog("Enregistrer");
  const wset = JSON.parse((await calls()).filter((x) => x[0] === "wakeSet").pop()[1]);
  check("Réveil Yellow enregistré " + JSON.stringify(wset), wset.hour === 6 && wset.minute === 30 && wset.days.sort().join() === "2,3,4,5,6" && wset.news === true && !("feed" in wset) && wset.on === true && !("fresh" in wset) && !("id" in wset) && wset.snoozeMin === 9 && wset.label === "Semaine" && (await page.locator("dialog[open]").count()) === 0);
  let wakeText = await page.locator("#wake").textContent();
  check("Prochain réveil Yellow en tête " + (await page.locator("#wake .kpi").textContent()), (await page.locator("#wake .kpi").textContent()) === "Prochain réveil6 h 30");
  check("Carte du réveil Yellow " + wakeText.slice(0, 160), wakeText.includes("6 h 30") && wakeText.includes("Semaine") && wakeText.includes("En semaine · demain à 6 h 30") && wakeText.includes("À l’arrêt : Le journal Europe 1 · répéter 9 min") && wakeText.includes("plein écran refusé") && wakeText.includes("Non restreinte"));
  await page.locator("#wake button", { hasText: "Ajouter un réveil" }).click();
  check("Deuxième réveil : week-end à 9 h proposé", (await page.inputValue("dialog input[type=time]")) === "09:00" && (await page.locator("dialog .days button.active").count()) === 2 && (await page.inputValue("dialog label:has-text('Nom') input")) === "Week-end" && (await page.textContent("dialog h2")) === "Nouveau réveil Yellow");
  await page.selectOption("dialog select", "15");
  await inDialog("Enregistrer");
  const wset2 = JSON.parse((await calls()).filter((x) => x[0] === "wakeSet").pop()[1]);
  check("Réveil du week-end, répétition 15 min " + JSON.stringify(wset2), wset2.hour === 9 && wset2.days.sort().join() === "1,7" && wset2.snoozeMin === 15 && wset2.label === "Week-end" && !("id" in wset2));
  wakeText = await page.locator("#wake").textContent();
  check("Deux réveils listés", (await page.locator("#wake .wake-row").count()) === 2 && wakeText.includes("Week-end · demain à 9 h") && wakeText.includes("répéter 15 min"));
  await page.locator("#wake").screenshot({ path: OUT + "/reveil-yellow.png" });
  await page.locator("#wake .wake-warn button").click();
  check("Autorisation plein écran demandée", (await calls()).some((x) => x[0] === "wakeAccess" && x[1] === "fullScreen"));
  await page.locator("#wake button", { hasText: "Essayer" }).click();
  check("Essai du réveil le plus proche", (await calls()).some((x) => x[0] === "wakeTest" && x[1] === 1));
  await page.locator("#wake button.switch").first().click();
  const off = JSON.parse((await calls()).filter((x) => x[0] === "wakeSet").pop()[1]);
  check("Réveil de la semaine désactivé", off.on === false && off.id === 1 && off.snoozeMin === 9 && (await page.locator("#wake").textContent()).includes("désactivé") && (await page.locator("#wake button.switch").first().getAttribute("aria-checked")) === "false" && (await page.locator("#wake button.switch").nth(1).getAttribute("aria-checked")) === "true");
  await page.locator("#wake button.switch").first().click();
  // Sonnerie de demain ignorée depuis l'annonce 30 min avant : affichée, puis rétablie.
  await page.evaluate(() => { mock.alarms[0].skip = new Date(new Date().setHours(30, 30, 0, 0)).getTime(); render(); });
  const skipText = await page.locator("#wake .wake-skip").textContent();
  check("Sonnerie ignorée signalée : " + skipText, skipText === "Sonnerie de demain 6 h 30 ignoréeRétablir" && (await page.locator("#wake .wake-skip").count()) === 1);
  await page.locator("#wake").screenshot({ path: OUT + "/reveil-ignore.png" });
  await page.locator("#wake .wake-skip button", { hasText: "Rétablir" }).click();
  check("Sonnerie rétablie", (await calls()).some((x) => x[0] === "wakeUnskip" && x[1] === 1) && (await page.locator("#wake .wake-skip").count()) === 0 && (await page.locator("#wake").textContent()).includes("30 min avant, une notification permet d’ignorer le réveil"));
  await page.locator("#wake button.wake-main").first().click();
  await page.fill("dialog input[type=time]", "06:40");
  await page.locator("dialog .news-source").click();
  await page.fill("dialog input[type=url]", "https://open.spotify.com/show/abc");
  await inDialog("Utiliser ce lien");
  await page.waitForSelector("dialog p.warn");
  check("Lien Spotify refusé", (await page.textContent("dialog p.warn")).includes("pas un flux de podcast"));
  await inDialog("Retour");
  check("Retour au réglage, heure gardée", (await page.textContent("dialog h2")) === "Réveil Yellow" && (await page.textContent("dialog .news-source")).includes("Le journal Europe 1") && (await page.inputValue("dialog input[type=time]")) === "06:40");
  await page.locator("dialog .news-source").click();
  await inDialog("Revenir au journal d’Europe 1");
  check("Retour au journal d’Europe 1", (await calls()).some((x) => x[0] === "newsSet" && x[1] === "" && x[2] === "") && (await page.textContent("dialog h2")) === "Réveil Yellow" && (await page.textContent("dialog .news-source")).includes("Journal d’Europe 1"));
  page.once("dialog", (d) => d.accept());
  await inDialog("Supprimer");
  check("Réveil de la semaine supprimé", (await calls()).some((x) => x[0] === "wakeRemove" && x[1] === 1) && (await page.locator("#wake .wake-row").count()) === 1 && (await page.locator("#wake").textContent()).includes("Week-end"));
  await page.locator("#wake button.wake-main").first().click();
  page.once("dialog", (d) => d.accept());
  await inDialog("Supprimer");
  check("Réveils Yellow supprimés", (await calls()).some((x) => x[0] === "wakeRemove" && x[1] === 2) && (await page.locator("#wake").textContent()).includes("Programmer le réveil Yellow") && (await page.locator("#news").textContent()).includes("Journal d’Europe 1"));
  await page.evaluate(() => { go("Aujourd’hui"); quick("wake"); });
  check("Raccourci de la notification : page Réveil", (await page.evaluate(() => page + "/" + sub)) === "Réveil/");

  // Chrono : chronomètre (tours) et minuteur
  await page.evaluate(() => go("Outils"));
  await page.locator(".tools button", { hasText: "Chrono" }).click();
  check("Onglet Chrono", (await page.evaluate(() => page + "/" + sub)) === "Réveil/Chrono" && (await page.locator("#chrono .chrono-time").textContent()) === "00:00,00" && (await page.locator("#filter button.active").textContent()) === "Chrono et minuteur");
  await page.locator("#chrono button", { hasText: "Démarrer" }).click();
  await page.waitForTimeout(350);
  await page.locator("#chrono button", { hasText: "Tour" }).click();
  await page.waitForTimeout(250);
  await page.locator("#chrono button", { hasText: "Tour" }).click();
  await page.waitForTimeout(150);
  await page.locator("#chrono button", { hasText: "Pause" }).click();
  const sw = await page.evaluate(() => chronoState());
  check("Chronomètre : deux tours puis pause " + JSON.stringify(sw), sw.start === 0 && sw.acc >= 700 && sw.laps.length === 2 && sw.laps[1] > sw.laps[0] && (await page.locator("#chrono .chrono-lap").count()) === 4);
  const lapRows = await page.locator("#chrono .chrono-lap").allTextContents();
  const split1 = await page.evaluate(() => clockText(chronoState().laps[0]));
  check("Chronomètre : colonnes tour, écart et split " + lapRows.join(" | "), lapRows[0] === "TourTemps du tourÉcartSplit" && lapRows[3].startsWith("Tour 1") && lapRows[3].endsWith("–" + split1) && /^Tour 2\d\d:\d\d,\d\d[+−±]\d+,\d\d s\d\d:\d\d,\d\d$/.test(lapRows[2]) && !(await page.evaluate(() => document.documentElement.classList.contains("wake-tab"))));
  check("Écarts entre tours", (await page.evaluate(() => [gapText(1230), gapText(-450), gapText(0), gapText(65000)].join(" "))) === "+1,23 s −0,45 s ±0,00 s +1:05,00");
  await page.locator("#chrono button", { hasText: "Copier les temps" }).click();
  const copied = (await calls()).filter((x) => x[0] === "copy").pop()[1];
  check("Tours et splits copiés " + JSON.stringify(copied), copied.split("\n").length === 2 && copied.startsWith("Tour 1 · ") && copied.includes(" · split " + split1));
  const frozen = await page.locator("#chrono .chrono-time").textContent();
  await page.waitForTimeout(300);
  check("Chronomètre figé en pause " + frozen, (await page.locator("#chrono .chrono-time").textContent()) === frozen && /^00:00,[0-9]{2}$/.test(frozen));
  await page.screenshot({ path: OUT + "/chronometre.png" });
  await page.locator("#chrono button", { hasText: "Réinitialiser" }).click();
  check("Chronomètre remis à zéro", (await page.evaluate(() => chronoState().acc)) === 0 && (await page.locator("#chrono .chrono-time").textContent()) === "00:00,00");
  await page.locator("#chrono .segmented button", { hasText: "Minuteur" }).click();
  await page.locator("#chrono button.chip", { hasText: "10 min" }).click();
  await page.fill("#chrono label:has-text('Nom') input", "Pâtes");
  await page.locator("#chrono button", { hasText: "Démarrer" }).click();
  const ts = JSON.parse((await calls()).filter((x) => x[0] === "timerStart").pop()[1]);
  const left = await page.locator("#chrono .chrono-time").textContent();
  check("Minuteur lancé : 10 min « Pâtes » " + left, ts.ms === 600000 && ts.label === "Pâtes" && /^(10:00|9:5[0-9])$/.test(left) && (await page.locator("#chrono").textContent()).includes("Sonne à"));
  await page.screenshot({ path: OUT + "/minuteur.png" });
  await page.locator("#chrono button", { hasText: "Pause" }).click();
  check("Minuteur en pause", (await calls()).some((x) => x[0] === "timerPause") && (await page.locator("#chrono").textContent()).includes("En pause"));
  await page.locator("#chrono button", { hasText: "Reprendre" }).click();
  await page.locator("#chrono button", { hasText: "+1 min" }).click();
  const more = JSON.parse((await calls()).filter((x) => x[0] === "timerStart").pop()[1]);
  check("Minuteur repris, +1 min " + more.ms, (await calls()).some((x) => x[0] === "timerResume") && more.ms > 650000 && more.ms <= 660000 && more.label === "Pâtes");
  await page.locator("#chrono button", { hasText: "Annuler" }).click();
  check("Minuteur annulé", (await calls()).some((x) => x[0] === "timerCancel") && (await page.locator("#chrono button", { hasText: "Démarrer" }).count()) === 1);
  await page.screenshot({ path: OUT + "/minuteur-choix.png" });
  await page.evaluate(() => { chronoMode = "Chronomètre"; go("Aujourd’hui"); quick("timer"); });
  check("Raccourci de la notification : minuteur", (await page.evaluate(() => page + "/" + sub + "/" + chronoMode)) === "Réveil/Chrono/Minuteur");
  await page.evaluate(() => go("Réveil"));

  // Météo : choix de la ville, aujourd’hui, 1 ou 2 semaines
  check("Météo à configurer", (await page.locator("#meteo").textContent()).includes("Choisir une ville"));
  await page.locator("#meteo button", { hasText: "Choisir une ville" }).click();
  await page.fill("dialog input[type=text]", "lyo");
  await page.press("dialog input[type=text]", "Enter");
  await page.waitForSelector("dialog .wx-found button.option");
  check("Villes proposées", (await page.locator("dialog .wx-found button.option").count()) === 2 && (await page.textContent("dialog .wx-found")).includes("Auvergne-Rhône-Alpes"));
  await page.waitForTimeout(400);
  await page.screenshot({ path: OUT + "/meteo-ville.png" });
  await page.locator("dialog .wx-found button.option").first().click();
  await page.waitForFunction(() => !document.getElementById("dialog").open);
  const ws = (await calls()).filter((x) => x[0] === "weatherSet").pop();
  check("Ville enregistrée " + JSON.stringify(ws), ws && ws[1] === "Lyon" && ws[2] === 45.7578);
  const meteoText = await page.locator("#meteo").textContent();
  check("Météo du jour : " + meteoText.slice(0, 80), meteoText.includes("Météo · Lyon") && meteoText.includes("6°") && meteoText.includes("Pluie faible") && meteoText.includes("Ressenti 3°") && meteoText.includes("08:05 – 16:55"));
  check("Prévisions heure par heure", (await page.locator("#meteo .wx-hour").count()) === 8);
  check("Prévisions sur 1 semaine", (await page.locator("#meteo .wx-day").count()) === 7 && (await page.locator("#meteo .wx-day").first().textContent()).startsWith("Aujourd’hui") && (await page.locator("#meteo .wx-day").nth(1).textContent()).startsWith("Demain"));
  await page.locator("#meteo").screenshot({ path: OUT + "/meteo.png" });
  await page.locator("#meteo .segmented button", { hasText: "2 semaines" }).click();
  check("Prévisions sur 2 semaines", (await page.locator("#meteo .wx-day").count()) === 14 && (await page.evaluate(() => db.meteoDays)) === 14);
  await page.locator("#meteo").screenshot({ path: OUT + "/meteo-14.png" });
  await page.locator("#meteo button", { hasText: "Actualiser" }).click();
  await page.waitForTimeout(100);
  check("Météo actualisée", (await calls()).some((x) => x[0] === "weatherRefresh") && (await page.textContent("#status")).includes("Météo à jour"));
  // Ville sans résultat
  await page.locator("#meteo button", { hasText: "Changer de lieu" }).click();
  await page.fill("dialog input[type=text]", "Zzz");
  await inDialog("Rechercher");
  await page.waitForTimeout(100);
  check("Aucune ville trouvée", (await page.textContent("dialog .wx-found")).includes("Aucune ville"));
  await inDialog("Annuler");
  // Accueil : la météo en bas, puis la position actuelle une fois autorisée
  await page.evaluate(() => go("Aujourd’hui"));
  check("Météo de Lyon en bas de l’accueil", (await page.evaluate(() => [...document.querySelectorAll("main section")].pop().id)) === "meteo" && (await page.locator("#meteo h2").textContent()) === "Météo · Lyon");
  await page.evaluate(() => { mock.locDenied = false; });
  await page.locator("#meteo button", { hasText: "Changer de lieu" }).click();
  await page.locator("dialog button.option", { hasText: "Ma position actuelle" }).click();
  await page.waitForFunction(() => !document.getElementById("dialog").open);
  const here = await page.locator("#meteo").textContent();
  check("Météo de la position actuelle", here.includes("Météo · Villeurbanne") && here.includes("Position actuelle (à 1 km près)"));
  await page.screenshot({ path: OUT + "/home-meteo.png", fullPage: true });
  await page.evaluate(() => go("Réveil"));

  // Routine du matin : podcast ajouté par « Coller » depuis un texte de partage
  await clickText("Ajouter un podcast");
  await page.evaluate(() => { mock.clip = "Écoute Le 7/9 sur Radio France https://www.radiofrance.fr/franceinter/podcasts/le-7-9."; });
  await inDialog("Coller");
  check("Lien extrait du texte collé", (await page.inputValue("dialog input[type=url]")) === "https://www.radiofrance.fr/franceinter/podcasts/le-7-9" && (await page.inputValue("dialog input[type=text]")) === "Le 7/9" && (await page.textContent("dialog")).includes("Ouvert avec Radio France"));
  await inDialog("En semaine");
  check("Jours en semaine cochés", (await page.locator("dialog button.day.active").count()) === 5 && (await page.locator("dialog small", { hasText: "En semaine" }).count()) === 1);
  await page.waitForTimeout(300);
  await page.screenshot({ path: OUT + "/podcast-form.png" });
  await inDialog("Enregistrer");
  let pods = await page.evaluate(() => db.podcasts);
  check("Podcast enregistré en semaine " + JSON.stringify(pods), pods.length === 1 && pods[0].name === "Le 7/9" && JSON.stringify([...pods[0].days].sort()) === "[2,3,4,5,6]");
  // Lien http refusé
  await clickText("Ajouter un podcast");
  await page.fill("dialog input[type=url]", "http://exemple.fr/podcast");
  await page.fill("dialog input[type=text]", "Non sécurisé");
  await inDialog("Enregistrer");
  check("Lien http refusé", (await page.evaluate(() => db.podcasts.length)) === 1 && (await page.locator("dialog[open]").count()) === 1);
  await inDialog("Annuler");
  // Partage depuis Spotify : formulaire de podcast prérempli, tous les jours par défaut
  await page.evaluate(() => receive("https://open.spotify.com/show/2abcDEF?si=x1", "Les Échos"));
  check("Partage d’un lien de podcast", (await page.textContent("dialog h2")) === "Ajouter un podcast" && (await page.inputValue("dialog input[type=text]")) === "Les Échos");
  await inDialog("Enregistrer");
  pods = await page.evaluate(() => db.podcasts);
  check("Podcast partagé tous les jours", pods.length === 2 && pods[1].url === "https://open.spotify.com/show/2abcDEF?si=x1" && pods[1].days.length === 0);
  await page.waitForTimeout(900);
  const podSnap = JSON.parse((await calls()).filter((x) => x[0] === "snapshot").pop()[1]);
  check("Podcasts transmis au briefing " + JSON.stringify(podSnap.podcasts), podSnap.podcasts.length === 2 && podSnap.podcasts[1][0] === "Les Échos" && podSnap.podcasts[0][2].length === 5);
  await page.locator("#routine button.play").nth(1).click();
  check("Écoute du podcast", (await calls()).some((x) => x[0] === "openMedia" && x[1] === "https://open.spotify.com/show/2abcDEF?si=x1"));
  await page.locator("#routine button[aria-label^='Monter']").click();
  check("Ordre de la routine modifié", (await page.evaluate(() => db.podcasts[0].name)) === "Les Échos");
  await page.screenshot({ path: OUT + "/reveil.png", fullPage: true });
  // Partage d’un texte ordinaire : import classique
  await page.evaluate(() => receive("Rendez-vous chez le garagiste jeudi", "Garage"));
  check("Partage ordinaire importé", (await page.textContent("dialog h2")) === "Importer un partage");
  await inDialog("Annuler");
  // Accueil : routine affichée le matin uniquement (un mardi à 7 h, puis à 15 h)
  const homeAt = (h) => page.evaluate((h) => { const H = Date.prototype.getHours, D = Date.prototype.getDay; Date.prototype.getHours = () => h; Date.prototype.getDay = () => 2; go("Aujourd’hui"); const t = [...document.querySelectorAll("main section h2")].map((x) => x.textContent); Date.prototype.getHours = H; Date.prototype.getDay = D; return t; }, h);
  check("Routine sur l’accueil le matin", (await homeAt(7)).includes("Routine du matin") && (await page.locator("section", { hasText: "Routine du matin" }).locator("button.play").count()) === 2);
  await page.screenshot({ path: OUT + "/home-routine.png", fullPage: true });
  check("Pas de routine l’après-midi", !(await homeAt(15)).includes("Routine du matin"));

  // Post-it lisibles en entier
  const longText = "Appeler le notaire pour la signature, apporter le RIB, la pièce d’identité et le justificatif de domicile de moins de trois mois.";
  await page.evaluate((t) => { const n = newNote("Perso", "Notaire", t, "sticky"); n.blocks.push({ type: "case", value: "Imprimer le compromis", done: false }); save(); go("Outils", "Notes"); }, longText);
  const postit = (await page.locator(".postit").first().textContent());
  check("Post-it en entier", postit.includes(longText) && postit.includes("Imprimer le compromis"));
  await page.locator(".postit label", { hasText: "Imprimer le compromis" }).locator("input").check();
  check("Case cochée depuis la liste", (await page.evaluate(() => db.notes[0].blocks[1].done)) === true && (await page.textContent("#heading")) === "Notes");
  await page.screenshot({ path: OUT + "/notes.png", fullPage: true });
  await page.locator(".postit").first().click();
  await page.waitForTimeout(100);
  check("Post-it ouvert en édition, texte entier visible", (await page.textContent("#heading")) === "Post-it" && await page.evaluate(() => { const t = document.querySelector("main textarea"); return t.scrollHeight <= t.clientHeight + 4; }));

  // Sauvegarde avec une photo
  await page.evaluate(async () => { await storePhoto(4242, new Blob([new Uint8Array([1,2,3,250])], { type: "image/png" })); db.docs.push({ id: "123e4567-e89b-12d3-a456-426614174000", name: "Devis.pdf", space: "Pro" }); save(); });
  await page.evaluate(() => go("Outils", "Sauvegarde"));
  await page.screenshot({ path: OUT + "/sauvegarde.png" });
  await clickText("Exporter une sauvegarde");
  const pws = page.locator("dialog input[type=password]");
  await pws.nth(0).fill("motdepasse-solide");
  await pws.nth(1).fill("motdepasse-solide");
  await clickText("Choisir où enregistrer");
  await page.waitForTimeout(300);
  c = await calls();
  const bk = c.filter((x) => x[0] === "backup").pop();
  const payload = bk && JSON.parse(bk[2]);
  check("Sauvegarde transmise (photos, documents)", payload && payload.app === "yellow-assistant" && payload.photos.length === 1 && JSON.parse(bk[3]).length === 1 && bk[1] === "motdepasse-solide");
  await page.evaluate(() => backupDone(true, ""));
  check("Date de dernière sauvegarde", (await page.evaluate(() => db.lastBackup)) > 0);

  // Restauration : on modifie les données, puis on restaure
  payload.db.items.push({ id: 999, kind: "task", task: true, title: "Tâche restaurée", space: "Perso", reminder: "2031-05-05T10:00", repeat: "" });
  await page.evaluate(async () => { localStorage.setItem("jour-v1", "{}"); const d = await photos(); await new Promise((ok) => { const tx = d.transaction("images", "readwrite"); tx.objectStore("images").clear(); tx.oncomplete = ok; }); });
  await page.evaluate((p) => { window.__restore = JSON.stringify(p); }, payload);
  const nav = page.waitForNavigation();
  await page.evaluate(() => restoreReady());
  await nav;
  const restoredTitles = await page.evaluate(() => db.items.map((x) => x.title));
  const photoBack = await page.evaluate(async () => { const d = await photos(); return await new Promise((ok) => { const r = d.transaction("images").objectStore("images").get(4242); r.onsuccess = async () => ok(r.result ? Array.from(new Uint8Array(await r.result.arrayBuffer())) : null); }); });
  check("Restauration des données : " + restoredTitles.join(", "), restoredTitles.includes("Tâche restaurée"));
  check("Restauration des photos : " + JSON.stringify(photoBack), JSON.stringify(photoBack) === "[1,2,3,250]");

  // L’édition d’un élément persiste même en quittant la liste sans toucher Ajouter.
  await page.evaluate(() => { db.lists=[{id:db.next++, title:"À visiter", space:"Immobilier", rows:[{title:"Auray centre",done:true}]}]; db.items.push({id:db.next++, kind:"task", task:true, title:"Point bourse", space:"Trading"}); db.filter="Immobilier"; save(); });
  await page.reload();
  check("Trading et Immobilier passés dans Perso", await page.evaluate(() => db.filter === "Tout" && db.notes.find((n) => n.title === "À visiter")?.space === "Perso" && db.items.find((x) => x.title === "Point bourse")?.space === "Perso" && !SPACES.includes("Trading")));
  await page.evaluate(()=>go("Outils","Notes"));
  await page.getByRole("button",{name:/À visiter/}).click();
  check("Ancienne liste convertie avec ses cases", await page.getByLabel("Auray centre",{exact:true}).isChecked());
  await page.getByLabel("Nouvel élément").fill("Arradon");
  await page.reload();
  await page.evaluate(()=>go("Outils","Notes"));
  await page.getByRole("button",{name:/À visiter/}).click();
  const item = page.getByLabel("Arradon", {exact:true});
  check("Élément enregistré automatiquement", await item.count() === 1);
  const pos = await item.boundingBox();
  await page.mouse.move(pos.x+4,pos.y+4); await page.mouse.down(); await page.waitForTimeout(580); await page.mouse.up();
  await page.getByLabel("Texte",{exact:true}).fill("Auray");
  await inDialog("Fermer");
  check("Appui long et modification", await page.getByLabel("Auray",{exact:true}).count() === 1);
  await page.evaluate(() => { const n=newNote("Perso","Bilan du jour","Revoir la séance","sticky"); n.blocks.push({type:"case",value:"Relire",done:true}); editNote(n); });
  await page.getByRole("button",{name:"Exporter en PDF",exact:true}).click();
  check("Export d’une note avec case cochée", (await calls()).some(x=>x[0]==="printNote"&&x[1]==="Bilan du jour") && (await page.locator("#print-note").textContent()).includes("☑ Relire"));
  await page.pdf({path:OUT+"/yellow-note-test.pdf"});
  await page.getByRole("button",{name:"Supprimer la note",exact:true}).click();
  await inDialog("Supprimer");
  check("Post-it supprimé", !(await page.evaluate(()=>db.notes.some(n=>n.title==="Bilan du jour"))));
  await page.evaluate(()=>{db.filter="Tout";go("Outils","Notes")});
  const listCard=page.getByRole("button",{name:/À visiter/});
  const rect=await listCard.boundingBox();
  await page.mouse.move(rect.x+15,rect.y+15);await page.mouse.down();await page.waitForTimeout(600);await page.mouse.up();
  await inDialog("Annuler");
  check("Annuler conserve la liste", await listCard.count()===1);
  await page.mouse.move(rect.x+15,rect.y+15);await page.mouse.down();await page.waitForTimeout(600);await page.mouse.up();
  await inDialog("Supprimer");
  check("Suppression par appui long", await listCard.count()===0);
  for (const type of ["Note", "Liste", "Post-it"]) {
    await page.getByRole("button",{name:"Nouvelle note",exact:true}).click();
    await page.locator("dialog").getByRole("button",{name:type,exact:true}).click();
    check("Création du type "+type, await page.locator("#heading").textContent()===type);
    await page.getByRole("button",{name:"Supprimer la note",exact:true}).click();
    await inDialog("Supprimer");
  }
  await page.evaluate(()=>go("Aujourd’hui"));
  check("Accueil personnalisé", (await page.textContent("#heading")).includes("Julien") && !!await page.textContent("#quote"));
  await page.evaluate(()=>{
    let hidden=JSON.parse(localStorage.getItem("test-hidden")||"[]");
    Device.calendars=()=>JSON.stringify([["1","Travail","a",!hidden.includes("1")],["2","Famille","b",!hidden.includes("2")]]);
    Device.monthEvents=()=>JSON.stringify(["1","2"].filter(id=>!hidden.includes(id)).map(id=>["RDV "+id,Date.now(),"cal",id,Date.now()+3600000,0]));
    Device.saveCalendarVisibility=s=>{hidden=Object.entries(JSON.parse(s)).filter(([k,v])=>!v).map(([k])=>k);localStorage.setItem("test-hidden",JSON.stringify(hidden));return true};
    go("Agenda");
  });
  const button=(name)=>page.getByRole("button",{name,exact:true});
  await button("Agendas affichés").click();await page.getByLabel("Travail · a").uncheck();await button("Appliquer").click();
  check("Seul le second agenda est visible", await page.getByText("RDV 1",{exact:true}).count()===0 && await page.getByText("RDV 2",{exact:true}).count()===1);
  await button("Agendas affichés").click();
  check("Choix repris à la réouverture", !await page.getByLabel("Travail · a").isChecked());
  await page.getByLabel("Famille · b").uncheck();await button("Appliquer").click();
  check("Tous les agendas peuvent être masqués", await page.getByText("RDV 2",{exact:true}).count()===0);
  await page.evaluate(()=>{Device.deleteDoc=id=>window.deleted=id;const n=newNote("Perso","Brouillon","Texte conservé");n.blocks.push({type:"dessin",strokes:[]},{type:"audio",id:"sound"});editNote(n);});
  await button("Supprimer le dessin").click();await page.locator("dialog").getByRole("button",{name:"Annuler"}).click();
  check("Annuler garde le dessin",await page.locator("canvas").count()===1);
  await button("Supprimer le dessin").click();await page.locator("dialog").getByRole("button",{name:"Supprimer",exact:true}).click();
  await button("Supprimer le message vocal").click();await page.locator("dialog").getByRole("button",{name:"Supprimer",exact:true}).click();
  check("Retrait isolé du dessin et du vocal",await page.evaluate(()=>db.notes.find(n=>n.title==="Brouillon").blocks.length===1 && window.deleted==="sound"));
  await page.evaluate(()=>go("Aujourd’hui"));for(const app of ["Deezer","RED TV","Gymglish","DuoCards"])await button(app).click();
  check("Quatre raccourcis",await page.evaluate(()=>["deezer","redtv","gymglish","duocards"].every(id=>calls.some(c=>c[0]==="openApp"&&c[1]===id))));
  await page.evaluate(()=>go("Outils","Courses"));await button("Ouvrir Lidl Plus").click();
  check("Lidl en caisse",await page.evaluate(()=>calls.some(c=>c[0]==="openApp"&&c[1]==="lidl")));

  // Tâches datées dans Google Agenda : mise en route, écriture, déplacement, fin.
  await page.evaluate(() => { mock.gcal = null; go("Agenda"); });
  await button("Mettre mes tâches datées dans Google Agenda").click();
  await page.waitForTimeout(60);
  check("Choix de l’agenda : Google d’abord", (await page.locator("dialog button").first().textContent()).startsWith("Julien"));
  await page.locator("dialog button").first().click();
  check("Agenda choisi", (await calls()).some((x) => x[0] === "taskCalendarSet" && x[1] === 7 && x[2] === "Julien"));
  await page.evaluate(() => taskForm());
  await page.fill("dialog input[type=text]", "Appeler le notaire");
  await page.fill("dialog input[type=datetime-local]", "2031-03-04T10:30");
  await clickText("Enregistrer");
  const gtask = await page.evaluate(() => db.items.find((x) => x.title === "Appeler le notaire"));
  const ev = (await calls()).filter((x) => x[0] === "taskEvent").pop();
  check("Tâche écrite dans Google Agenda " + JSON.stringify(ev), ev && ev[3] === "Appeler le notaire" && ev[4] === new Date("2031-03-04T10:30").getTime() && gtask.gcal === 500 + gtask.id);
  const before2 = (await calls()).filter((x) => x[0] === "taskEvent").length;
  await page.evaluate(() => save());
  check("Pas de réécriture sans changement", (await calls()).filter((x) => x[0] === "taskEvent").length === before2);
  await page.evaluate(() => { const x = db.items.find((x) => x.title === "Appeler le notaire"); x.reminder = "2031-03-05T09:00"; save(); });
  const moved = (await calls()).filter((x) => x[0] === "taskEvent").pop();
  check("Date changée : même rendez-vous déplacé", moved[1] === gtask.gcal && moved[4] === new Date("2031-03-05T09:00").getTime());
  await page.evaluate(() => { go("Agenda"); done(db.items.find((x) => x.title === "Appeler le notaire")); });
  check("Tâche terminée : rendez-vous retiré", (await calls()).some((x) => x[0] === "taskEventRemove" && x[1] === gtask.gcal && x[2] === gtask.id) && !(await page.evaluate(() => db.items.find((x) => x.title === "Appeler le notaire").gcal)));
  await page.evaluate(() => go("Comptes"));
  check("Comptes : agenda des tâches affiché", (await page.locator("main").textContent()).includes("Tes tâches datées sont dans « Julien »"));
  check("Aucune erreur JavaScript " + JSON.stringify(errors), errors.length === 0);
  await browser.close();
  console.log(fail ? fail + " échec(s)" : "Tous les tests d’interface passent");
  process.exit(fail ? 1 : 0);
})();
