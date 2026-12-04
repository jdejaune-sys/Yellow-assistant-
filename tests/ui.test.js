const { chromium } = require("playwright");
const fs = require("fs");
const path = require("path");
const ASSETS = path.join(__dirname, "..", "assets");
const OUT = require("os").tmpdir();
const mock = `
window.calls = [];
const rec = (name) => (...args) => { window.calls.push([name, ...args]); };
let briefing = "", claudeKey = false, restored = null;
window.Device = {
  agenda: () => JSON.stringify([["Dentiste", Date.now() + 3600000, "Perso"]]),
  usage: () => "null", access: rec("access"), alarm: rec("alarm"), pickDoc: rec("pickDoc"),
  openDoc: rec("openDoc"), deleteDoc: rec("deleteDoc"), vault: rec("vault"),
  model: rec("model"), claude: rec("claude"),
  claudeKey: (k) => { window.calls.push(["claudeKey", k]); claudeKey = !!k; return true; },
  claudeReady: () => claudeKey,
  listen: rec("listen"),
  briefing: (h, m) => { window.calls.push(["briefing", h, m]); briefing = h < 0 ? "" : String(h).padStart(2,"0") + ":" + String(m).padStart(2,"0"); },
  briefingTime: () => briefing, briefingNow: rec("briefingNow"), snapshot: rec("snapshot"),
  backup: rec("backup"), restore: rec("restore"),
  restoredData: () => { const r = window.__restore; window.__restore = null; return r; },
  // Comptes connectés (état simulé dans window.mock)
  accounts: () => JSON.stringify({ mail: mock.accounts, relay: { paired: mock.paired, checked: 0, report: mock.report }, health: { available: true, granted: mock.granted, total: 7, android: 34 }, calendar: true, claude: claudeKey }),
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
  outlook: (email, client, space) => { window.calls.push(["outlook", email, client, space]); return /^[0-9a-f-]{36}$/.test(client) ? "" : "ID d’application (client) invalide"; },
  mails: (since) => JSON.stringify(mock.box.filter((m) => m.seq > (since > mock.box.length ? 0 : since))),
  sync: (t) => { window.calls.push(["sync", t]); setTimeout(() => synced(t), 20); },
  relayCode: () => { mock.paired = true; return "MFRG-GZDF-MZTW-Q2LK-NNWG-23TP-OBYX-E4ZT"; },
  relayReset: () => { window.calls.push(["relayReset"]); mock.paired = false; mock.report = null; },
  mt5: () => JSON.stringify(mock.report),
  share: rec("share"), copy: rec("copy"), openLink: rec("openLink"), healthSettings: rec("healthSettings"),
  healthAsk: () => { window.calls.push(["healthAsk"]); mock.granted = 7; mock.health = mock.sample; setTimeout(() => healthReady("", ""), 20); },
  health: () => JSON.stringify(mock.health),
  healthRefresh: (t) => { window.calls.push(["healthRefresh", t]); setTimeout(() => healthReady(t, ""), 20); },
};
const mock = (window.mock = {
  accounts: [], box: [], paired: false, report: null, granted: 0, health: null,
  sample: {
    read: Date.now(), steps: 6240, stepGoal: 8000, stepsWeek: [],
    sleep: { start: Date.now() - 9 * 3600000, end: Date.now() - 1800000, asleep: 452, deep: 78, rem: 96, light: 262, other: 0, awake: 16, inBed: 468, stages: true },
    rhr: 56, rhrKind: "repos", rhrBaseline: 58, workouts: [["Course à pied", 42, Date.now() - 86400000]],
    weight: 71.4, spo2: 97, scores: { sleep: 84, sleepLabel: "Bon", form: 79, formLabel: "Bon" }, missing: [],
  },
});
window.confirm = () => true;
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
    if (!["/index.html", "/dates.js", "/app.js", "/style.css"].includes(p)) return route.fulfill({ status: 404, body: "" });
    const type = p.endsWith(".html") ? "text/html" : p.endsWith(".js") ? "application/javascript" : "text/css";
    route.fulfill({ status: 200, contentType: type, body: fs.readFileSync(file) });
  });
  await page.goto("https://jour.invalid/index.html");
  let fail = 0;
  const check = (label, cond) => { console.log((cond ? "OK   " : "ÉCHEC") + " " + label); if (!cond) fail++; };
  const calls = () => page.evaluate(() => window.calls);
  const clickText = (t) => page.locator("button", { hasText: t }).first().click();
  const inDialog = (t) => page.locator("dialog button", { hasText: t }).first().click();

  check("Accueil affiché", await page.locator("text=À traiter").count() > 0);
  check("Tuiles à relier", (await page.locator(".tile").count()) === 4 && (await page.locator(".tile", { hasText: "Mails" }).textContent()).includes("Relier"));
  check("Carte briefing affichée", await page.locator("text=Briefing du matin").count() > 0);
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
  await page.locator("nav button", { hasText: "Organiser" }).click();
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

  // Boîte Gmail : mot de passe d’application, relève et classement
  await page.locator("nav button", { hasText: "Accueil" }).click();
  await page.locator("header button[aria-label='Comptes connectés']").click();
  check("Page Comptes connectés", (await page.textContent("#heading")) === "Comptes" && (await page.locator("section", { hasText: "Boîtes mail" }).count()) > 0);
  await page.screenshot({ path: OUT + "/comptes.png", fullPage: true });
  await clickText("Ajouter une boîte mail");
  await page.locator("dialog button.provider", { hasText: "Gmail" }).click();
  await inDialog("Créer le mot de passe d’application");
  check("Lien vers les mots de passe d’application Google", (await calls()).some((x) => x[0] === "openLink" && x[1] === "https://myaccount.google.com/apppasswords"));
  await page.fill("dialog input[type=email]", "moi@gmail.com");
  await page.fill("dialog input[type=password]", "refus");
  await inDialog("Connecter");
  await page.waitForTimeout(100);
  check("Refus affiché, formulaire conservé", (await page.textContent("#status")).includes("mot de passe d’application") && (await page.locator("dialog[open]").count()) === 1 && !(await page.locator("dialog button.primary").isDisabled()));
  await page.fill("dialog input[type=password]", "abcd efgh ijkl mnop");
  await inDialog("Connecter");
  await page.waitForTimeout(100);
  const add = (await calls()).filter((x) => x[0] === "mailAdd").pop();
  check("Boîte transmise sans espaces " + JSON.stringify(add), add[1] === "gmail" && add[2] === "moi@gmail.com" && add[3] === "abcdefghijklmnop" && add[5] === 993);
  check("Mails importés", (await page.evaluate(() => db.items.filter((x) => x.mailId).length)) === 3 && (await page.locator("dialog[open]").count()) === 0);
  check("Mot de passe absent du stockage", !(await page.evaluate(() => localStorage.getItem("jour-v1"))).includes("abcdefghijklmnop"));
  await page.evaluate(() => go("Mails"));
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

  // Outlook : identifiant d’application requis
  await page.evaluate(() => mailWizard("outlook"));
  await page.fill("dialog input[type=email]", "moi@outlook.fr");
  await inDialog("Se connecter avec Microsoft");
  check("Outlook : identifiant invalide signalé", (await page.textContent("#status")).includes("invalide"));
  await page.locator("dialog input").nth(1).fill("0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0");
  await inDialog("Se connecter avec Microsoft");
  check("Outlook : connexion Microsoft lancée", (await calls()).some((x) => x[0] === "outlook" && x[2] === "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0") && (await page.evaluate(() => db.outlookClient)) === "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0");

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
  check("Résultat du jour sur l’accueil", (await page.locator(".tile", { hasText: "MT5" }).textContent()).includes("+182,40"));

  // Santé : Health Connect puis scores Yellow
  await page.locator("section", { hasText: "Santé" }).locator("button", { hasText: "Connecter Samsung Health" }).click();
  await page.waitForTimeout(100);
  check("Autorisation Health Connect demandée", (await calls()).some((x) => x[0] === "healthAsk"));
  const sante = (await page.locator("#sante").textContent()).replace(/\s/g, " ");
  check("Scores et mesures affichés", sante.includes("84") && sante.includes("7 h 32") && sante.includes("6 240") && sante.includes("pas ceux de Samsung"));
  await page.screenshot({ path: OUT + "/accueil-relie.png", fullPage: true });

  // Briefing
  await page.locator("nav button", { hasText: "Accueil" }).click();
  await page.locator("section", { hasText: "Briefing du matin" }).locator("button", { hasText: "Activer" }).click();
  await page.fill("dialog input[type=time]", "07:15");
  await clickText("Enregistrer");
  c = await calls();
  check("Briefing programmé à 7 h 15", c.some((x) => x[0] === "briefing" && x[1] === 7 && x[2] === 15));
  const snap = JSON.parse(c.filter((x) => x[0] === "snapshot").pop()[1]);
  check("Résumé du briefing : " + JSON.stringify(snap).slice(0, 120), Array.isArray(snap.priorities) && snap.reminders.some((r) => r[2] === "week") && snap.mailSeq === 4);

  // Sauvegarde avec une photo
  await page.evaluate(async () => { await storePhoto(4242, new Blob([new Uint8Array([1,2,3,250])], { type: "image/png" })); db.docs.push({ id: "123e4567-e89b-12d3-a456-426614174000", name: "Devis.pdf", space: "Pro" }); save(); });
  await page.evaluate(() => go("Organiser", "Sauvegarde"));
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

  check("Aucune erreur JavaScript " + JSON.stringify(errors), errors.length === 0);
  await browser.close();
  console.log(fail ? fail + " échec(s)" : "Tous les tests d’interface passent");
  process.exit(fail ? 1 : 0);
})();
