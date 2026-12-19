// Tests du pont Yellow <-> Bulle : node tests/bulle-bridge.test.js
"use strict";
const assert = require("node:assert");
const { bulleRequest, bulleShareText, bulleParseResult } = require("../assets/bulle-bridge.js");

const now = new Date("2026-12-19T12:49:00+01:00");
const packet = bulleRequest("  Réserve le train de vendredi  ", null, now);
assert.equal(packet.type, "yellow.bulle.request");
assert.equal(packet.request, "Réserve le train de vendredi");
assert.equal(packet.context, undefined);
assert.equal(bulleRequest("   ", null, now), null);

const withContext = bulleRequest(
  "Réponds à ce mail",
  { title: "Devis", body: "Bonjour…", space: "Pro" },
  now,
);
assert.equal(withContext.context.space, "Pro");
assert.ok(bulleShareText(packet).includes("```json"));

const good = bulleParseResult(
  'Voici :\n```json\n{"type":"bulle.yellow.result","version":1,"summary":"Train réservé",' +
    '"actions":[{"action":"task","title":"Train 19 h 12","space":"Perso",' +
    '"reminder":"2027-01-29T18:12","repeat":"","important":true}]}\n```',
);
assert.equal(good.summary, "Train réservé");
assert.equal(good.action.title, "Train 19 h 12");
assert.equal(good.action.important, true);
assert.equal(good.action.urgent, false);

assert.equal(bulleParseResult("pas du json"), null);
assert.equal(bulleParseResult('{"type":"autre","version":1,"actions":[]}'), null);
assert.equal(
  bulleParseResult(
    '{"type":"bulle.yellow.result","version":1,"actions":[{"action":"delete","title":"x"}]}',
  ),
  null,
);
assert.equal(
  bulleParseResult(
    '{"type":"bulle.yellow.result","version":1,"actions":' +
      '[{"action":"task","title":"x","reminder":"demain"}]}',
  ),
  null,
);
// Espace inconnu : repli sur Perso plutôt que rejet.
const fallback = bulleParseResult(
  '{"type":"bulle.yellow.result","version":1,"actions":' +
    '[{"action":"buy","title":"Pain","space":"???"}]}',
);
assert.equal(fallback.action.space, "Perso");

console.log("bulle-bridge : OK");
