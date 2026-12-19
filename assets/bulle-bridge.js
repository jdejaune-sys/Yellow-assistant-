// Pont Yellow <-> Bulle (agent personnel Muse) : paquets structurés échangés
// par le partage Android, sans compte ni serveur. Voir docs/BULLE.md.
// Fonctions pures, testées par tests/bulle-bridge.test.js.
"use strict";

const BULLE_SPACES = ["Pro", "Perso", "Trading", "Immobilier"];
const BULLE_ACTIONS = ["task", "note", "buy"];
const BULLE_REPEATS = ["", "day", "weekdays", "week", "month"];

// Paquet envoyé à Bulle : demande + contexte visible, jamais de secret.
function bulleRequest(request, context, now) {
  const text = String(request || "").trim();
  if (!text) return null;
  const packet = {
    type: "yellow.bulle.request",
    version: 1,
    id: "y" + (now ? now.getTime() : Date.now()).toString(36),
    createdAt: (now || new Date()).toISOString(),
    request: text,
    yellowAlreadyHandles: ["réveils", "rappels", "santé", "MT5", "notes", "courses"],
  };
  if (context && (context.title || context.body)) {
    packet.context = {
      title: String(context.title || "").slice(0, 300),
      body: String(context.body || "").slice(0, 4000),
      space: BULLE_SPACES.includes(context.space) ? context.space : "Perso",
    };
  }
  return packet;
}

// Texte partagé : lisible par un humain, paquet JSON en fin de message.
function bulleShareText(packet) {
  return (
    "Demande pour Bulle (depuis Yellow Assistant) :\n" +
    packet.request +
    "\n\n```json\n" +
    JSON.stringify(packet, null, 2) +
    "\n```"
  );
}

// Retour de Bulle : JSON collé, éventuellement entouré de texte ou de ```.
// Renvoie { summary, action } validé, ou null si le format ne convient pas.
function bulleParseResult(raw) {
  if (typeof raw !== "string") return null;
  const start = raw.indexOf("{");
  const end = raw.lastIndexOf("}");
  if (start < 0 || end <= start) return null;
  let data;
  try {
    data = JSON.parse(raw.slice(start, end + 1));
  } catch {
    return null;
  }
  if (!data || data.type !== "bulle.yellow.result" || data.version !== 1) return null;
  const first = Array.isArray(data.actions) ? data.actions[0] : null;
  if (!first || !BULLE_ACTIONS.includes(first.action)) return null;
  const title = String(first.title || "").trim().slice(0, 300);
  if (!title) return null;
  const reminder = String(first.reminder || "");
  if (reminder && !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(reminder)) return null;
  return {
    summary: String(data.summary || "").trim().slice(0, 1000),
    action: {
      action: first.action,
      title,
      space: BULLE_SPACES.includes(first.space) ? first.space : "Perso",
      reminder,
      repeat: BULLE_REPEATS.includes(first.repeat || "") ? first.repeat || "" : "",
      urgent: first.urgent === true,
      important: first.important === true,
    },
  };
}

if (typeof module !== "undefined" && module.exports)
  module.exports = { bulleRequest, bulleShareText, bulleParseResult };
