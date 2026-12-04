"use strict";
// Compréhension des dates et des répétitions en français, sans dépendance.
// parseWhen("rappelle-moi demain à 9h30 d'appeler Paul") renvoie la date trouvée,
// la répétition éventuelle et le texte restant, débarrassé des expressions de date.

const WEEKDAYS = ["dimanche", "lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi"];
const MONTHS = [
  "janvier",
  "fevrier",
  "mars",
  "avril",
  "mai",
  "juin",
  "juillet",
  "aout",
  "septembre",
  "octobre",
  "novembre",
  "decembre",
];
const WORD_NUMBERS = {
  un: 1,
  une: 1,
  deux: 2,
  trois: 3,
  quatre: 4,
  cinq: 5,
  six: 6,
  sept: 7,
  huit: 8,
  neuf: 9,
  dix: 10,
  onze: 11,
  douze: 12,
  quinze: 15,
  vingt: 20,
  trente: 30,
  quarante: 40,
  cinquante: 50,
};
const DEFAULT_HOUR = 9;
const WD = WEEKDAYS.join("|");
const MO = MONTHS.join("|");
const NUM = "\\d{1,3}|" + Object.keys(WORD_NUMBERS).join("|");
const REPEAT_LABELS = {
  day: "chaque jour",
  weekdays: "en semaine",
  week: "chaque semaine",
  month: "chaque mois",
};

// Minuscules sans accents, en gardant exactement la longueur du texte d'origine,
// pour pouvoir retirer du texte original les passages reconnus.
function fold(src) {
  let out = "";
  for (const c of src) {
    let f = c.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();
    if (f.length !== c.length) f = c.length === 1 ? f[0] || c : c;
    out += f === "’" ? "'" : f;
  }
  return out;
}

function toNumber(word) {
  return /^\d+$/.test(word) ? Number(word) : WORD_NUMBERS[word];
}

function lastDayOfMonth(year, month) {
  return new Date(year, month + 1, 0).getDate();
}

function isWeekday(date) {
  const d = date.getDay();
  return d !== 0 && d !== 6;
}

// Prochaine échéance strictement après `after` pour une répétition donnée.
// repeat : "day", "weekdays", "week" ou "month:<jour d'ancrage>".
function nextOccurrence(date, repeat, after = new Date()) {
  const next = new Date(date.getTime());
  if (!repeat) return next;
  const [kind, anchorText] = repeat.split(":");
  const anchor = Number(anchorText) || next.getDate();
  let guard = 0;
  while ((next <= after || (kind === "weekdays" && !isWeekday(next))) && guard++ < 5000) {
    if (kind === "day") next.setDate(next.getDate() + 1);
    else if (kind === "weekdays") next.setDate(next.getDate() + 1);
    else if (kind === "week") next.setDate(next.getDate() + 7);
    else if (kind === "month") {
      const month = next.getMonth() + 1;
      next.setDate(1);
      next.setMonth(month);
      next.setDate(Math.min(anchor, lastDayOfMonth(next.getFullYear(), next.getMonth())));
    } else break;
  }
  return next;
}

function repeatLabel(repeat) {
  return REPEAT_LABELS[(repeat || "").split(":")[0]] || "";
}

function parseWhen(text, now = new Date()) {
  const src = String(text || "").normalize("NFC");
  const s = fold(src);
  const used = [];
  const free = (start, end) => used.every(([a, b]) => end <= a || start >= b);
  // Cherche un motif dans les zones pas encore reconnues et la marque comme utilisée.
  const take = (regex) => {
    const re = new RegExp(
      regex.source,
      regex.flags.includes("g") ? regex.flags : regex.flags + "g",
    );
    let m;
    while ((m = re.exec(s))) {
      if (m[0] && free(m.index, m.index + m[0].length)) {
        used.push([m.index, m.index + m[0].length]);
        return m;
      }
      if (!m[0]) re.lastIndex++;
    }
    return null;
  };

  let repeat = "";
  let weekday = null;
  let dayOffset = null;
  let explicit = null;
  let monthDay = null;
  let hour = null;
  let minute = 0;
  let relative = null;
  let nextWeek = false;

  // 1. Répétitions
  let m;
  if (
    take(
      /\b(?:en semaine|(?:tous les|chaque) jours? (?:ouvres?|de (?:la )?semaine)|du lundi au vendredi)\b/,
    )
  )
    repeat = "weekdays";
  else if ((m = take(new RegExp(`\\b(?:tous les|chaque) (${WD})s?\\b`)))) {
    repeat = "week";
    weekday = WEEKDAYS.indexOf(m[1]);
  } else if (
    take(
      /\b(?:tous les jours|chaque jour|quotidiennement|chaque matin|tous les matins|chaque soir|tous les soirs)\b/,
    )
  )
    repeat = "day";
  else if (
    take(/\b(?:toutes les semaines|chaque semaine|une fois par semaine|hebdomadaire(?:ment)?)\b/)
  )
    repeat = "week";
  else if ((m = take(/\b(?:le )?(\d{1,2})(?:er)? (?:de )?(?:chaque|tous les) mois\b/))) {
    repeat = "month";
    monthDay = Number(m[1]);
  } else if (take(/\b(?:tous les mois|chaque mois|une fois par mois|mensuel(?:lement)?)\b/))
    repeat = "month";
  if (/\b(?:chaque|tous les) soirs?\b/.test(s)) hour = 19;
  if (/\b(?:chaque|tous les) matins?\b/.test(s)) hour = DEFAULT_HOUR;

  // 2. Délais relatifs : « dans 10 minutes », « dans une demi-heure »
  if ((m = take(/\bdans (?:un )?quart d'heure\b/))) relative = 15 * 60000;
  else if ((m = take(/\bdans une demi[- ]?heure\b/))) relative = 30 * 60000;
  else if (
    (m = take(
      new RegExp(`\\bdans (${NUM}) ?(minutes?|mins?|mn|heures?|h|jours?|semaines?|mois)\\b`),
    ))
  ) {
    const n = toNumber(m[1]);
    const unit = m[2];
    if (n !== undefined) {
      if (/^(minutes?|mins?|mn)$/.test(unit)) relative = n * 60000;
      else if (/^(heures?|h)$/.test(unit)) relative = n * 3600000;
      else if (/^jours?$/.test(unit)) dayOffset = n;
      else if (/^semaines?$/.test(unit)) dayOffset = 7 * n;
      else if (unit === "mois") explicit = { monthsLater: n };
    }
  }

  // 3. Jours nommés et moments de la journée
  if ((m = take(/\bapres[- ]demain(?: (matin|midi|apres[- ]midi|soir))?\b/))) {
    dayOffset = 2;
    if (m[1]) hour = partOfDay(m[1]);
  } else if ((m = take(/\bdemain(?: (matin|midi|apres[- ]midi|soir))?\b/))) {
    dayOffset = 1;
    if (m[1]) hour = partOfDay(m[1]);
  } else if (
    (m = take(/\b(?:aujourd'hui|ce (matin|midi|soir)|cet (apres[- ]midi)|cette (nuit))\b/))
  ) {
    dayOffset = 0;
    const part = m[1] || m[2] || m[3];
    if (part) hour = partOfDay(part);
  }

  // 4. Jour de la semaine : « lundi », « mardi prochain »
  if (
    weekday === null &&
    (m = take(new RegExp(`\\b(?:ce |le )?(${WD})( prochain| matin| soir| apres[- ]midi)?\\b`)))
  ) {
    weekday = WEEKDAYS.indexOf(m[1]);
    const extra = (m[2] || "").trim();
    if (extra === "prochain") nextWeek = true;
    else if (extra) hour = partOfDay(extra);
  }

  // 5. Dates : « le 12 décembre 2027 », « 12/12 », « le 3 »
  if ((m = take(new RegExp(`\\b(?:le )?(\\d{1,2})(?:er)? (${MO})(?: (\\d{4}))?\\b`))))
    explicit = { day: Number(m[1]), month: MONTHS.indexOf(m[2]), year: m[3] ? Number(m[3]) : null };
  else if ((m = take(/\b(?:le )?(\d{1,2})\/(\d{1,2})(?:\/(\d{2,4}))?\b/))) {
    const year = m[3] ? Number(m[3].length === 2 ? "20" + m[3] : m[3]) : null;
    explicit = { day: Number(m[1]), month: Number(m[2]) - 1, year };
  } else if (repeat === "month" && (m = take(/\ble (\d{1,2})(?:er)?\b(?!\s*(?:heures?|h|:|\/))/)))
    monthDay = Number(m[1]);
  else if (
    (m = take(
      /\ble (\d{1,2})(?:er)?(?: du mois)?(?=\s*(?:$|,|\.|a\s|à\s|vers\s|pour\s|au\s|de\s|d'))/,
    ))
  )
    monthDay = Number(m[1]);

  // 6. Heures : « à 11h », « 9h30 », « vers 14 h », « à 7 heures du soir », « midi »
  if ((m = take(/\b(?:a |vers |pour |des |avant )?midi(?: et demi(?:e)?)?\b/))) {
    hour = 12;
    minute = /demi/.test(m[0]) ? 30 : 0;
  } else if ((m = take(/\b(?:a |vers |pour )?minuit\b/))) {
    hour = 0;
    minute = 0;
    if (dayOffset === null && weekday === null && !explicit) dayOffset = 1;
  } else if (
    (m = take(
      /(?:\b(?:a|vers|pour|des|avant)\s*)?\b(\d{1,2})\s*(?:heures?|h|:)\s*(\d{2})?(?:\s*(et quart|et demie?|moins le quart))?(?:\s*(du matin|du soir|de l'apres[- ]midi))?(?![\d])/,
    ))
  ) {
    let h = Number(m[1]);
    let min = m[2] ? Number(m[2]) : 0;
    if (m[3] === "et quart") min = 15;
    else if (m[3] && m[3].startsWith("et demi")) min = 30;
    else if (m[3] === "moins le quart") {
      h -= 1;
      min = 45;
    }
    if (m[4] && m[4] !== "du matin" && h < 12) h += 12;
    if (h >= 0 && h < 24 && min < 60) {
      hour = h;
      minute = min;
    } else used.pop();
  }

  // Calcul de la date
  let date = null;
  if (relative !== null) date = new Date(now.getTime() + relative);
  else {
    const hasDay =
      dayOffset !== null || weekday !== null || explicit !== null || monthDay !== null || repeat;
    if (!hasDay && hour === null) date = null;
    else {
      const h = hour === null ? DEFAULT_HOUR : hour;
      date = new Date(now.getFullYear(), now.getMonth(), now.getDate(), h, minute, 0, 0);
      if (explicit && explicit.monthsLater) {
        date.setMonth(date.getMonth() + explicit.monthsLater);
      } else if (explicit) {
        date = new Date(explicit.year ?? now.getFullYear(), explicit.month, 1, h, minute, 0, 0);
        date.setDate(Math.min(explicit.day, lastDayOfMonth(date.getFullYear(), date.getMonth())));
        if (explicit.year === null && date < startOfDay(now))
          date.setFullYear(date.getFullYear() + 1);
      } else if (monthDay !== null) {
        date.setDate(Math.min(monthDay, lastDayOfMonth(date.getFullYear(), date.getMonth())));
        if (date <= now) {
          date.setDate(1);
          date.setMonth(date.getMonth() + 1);
          date.setDate(Math.min(monthDay, lastDayOfMonth(date.getFullYear(), date.getMonth())));
        }
      } else if (weekday !== null) {
        let days = (weekday - now.getDay() + 7) % 7;
        date.setDate(date.getDate() + days);
        if (days === 0 && (nextWeek || date <= now)) date.setDate(date.getDate() + 7);
      } else if (dayOffset !== null) {
        date.setDate(date.getDate() + dayOffset);
      }
      if (dayOffset === null && weekday === null && !explicit && monthDay === null && date <= now)
        date.setDate(date.getDate() + 1);
      if (repeat === "weekdays")
        date = nextOccurrence(date, "weekdays", new Date(date.getTime() - 1));
      if (repeat === "month") repeat = "month:" + (monthDay || date.getDate());
    }
  }
  if (repeat && date && date <= now) date = nextOccurrence(date, repeat, now);

  // Texte restant, sans les expressions reconnues
  let rest = "";
  let last = 0;
  for (const [a, b] of used.sort((x, y) => x[0] - y[0])) {
    rest += src.slice(last, a) + " ";
    last = b;
  }
  rest += src.slice(last);
  rest = rest
    .replace(/\s+/g, " ")
    .replace(/\s+([,.;!?])/g, "$1")
    .replace(/^[\s,;:]+|[\s,;:]+$/g, "")
    .replace(/^(?:(?:à|a|de|d’|d'|pour|vers|et)\s+)+/i, "")
    .replace(/^d[’']\s*/i, "")
    .replace(/\s+(?:à|a|de|pour|vers|et|le|la)$/i, "")
    .trim();
  return { date, repeat, rest, matched: used.length > 0 };
}

function partOfDay(word) {
  if (word === "matin") return DEFAULT_HOUR;
  if (word === "midi") return 12;
  if (/apres/.test(word)) return 14;
  if (word === "nuit") return 22;
  return 19;
}

function startOfDay(date) {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate());
}

if (typeof module !== "undefined")
  module.exports = { parseWhen, nextOccurrence, repeatLabel, fold };
