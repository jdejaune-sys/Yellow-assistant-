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
};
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

  check("Accueil affiché", await page.locator("text=Nouveau à traiter").count() > 0);
  check("Carte briefing affichée", await page.locator("text=Briefing du matin").count() > 0);
  await page.screenshot({ path: OUT + "/home.png", fullPage: true });

  // Assistant local : répétition hebdomadaire
  await clickText("Demander à l’assistant");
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
  await clickText("✓ Terminer");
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

  // Briefing
  await page.locator("nav button", { hasText: "Aujourd’hui" }).click();
  await page.locator("section", { hasText: "Briefing du matin" }).locator("button", { hasText: "Activer" }).click();
  await page.fill("dialog input[type=time]", "07:15");
  await clickText("Enregistrer");
  c = await calls();
  check("Briefing programmé à 7 h 15", c.some((x) => x[0] === "briefing" && x[1] === 7 && x[2] === 15));
  const snap = JSON.parse(c.filter((x) => x[0] === "snapshot").pop()[1]);
  check("Résumé du briefing : " + JSON.stringify(snap).slice(0, 120), Array.isArray(snap.priorities) && snap.reminders.some((r) => r[2] === "week"));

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
