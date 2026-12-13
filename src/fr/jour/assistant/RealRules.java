package fr.jour.assistant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compte réel lu dans /reel.json du tableau ClaudeV10 (même adresse Tailscale et même session que
 * la page « Trades ») : bloc « compte » (solde, équité, positions ouvertes et leur latent, net des
 * trades clos du jour et de la semaine, alerte d'arrêt). Pur : ni Android ni org.json (testé par
 * ConnectTest), d'où le petit lecteur JSON ci-dessous.
 *
 * <pre>
 * "compte": {"t": 1765634700, "devise": "USD", "serveur": "Broker-Live", "solde": 10234.56,
 *            "equite": 10290.10, "positions": 2, "latent": 55.54, "jour": 120.0,
 *            "semaine": 340.0, "alerte": ""}
 * </pre>
 *
 * Valeur inconnue : null ou absente. Sans « alerte », l'alerte d'arrêt est cherchée dans
 * « alerte_arret » (texte, vrai, liste de textes, ou objet avec « active »/« actif »/« alerte »).
 */
final class RealRules {
    private RealRules() {}

    /** Texte d'une alerte sans détail. */
    static final String ALERT = "Alerte d’arrêt";

    /**
     * Bilan du compte réel, aux mêmes clés que celui du tableau (t en secondes, cur, bal, eq, pos,
     * open, day, week) plus server, alert et src « reel » ; null sans bloc « compte » ni solde.
     */
    static Map<String, Object> account(String body, long nowSeconds) {
        Object root;
        try {
            root = json(body);
        } catch (RuntimeException e) {
            return null;
        }
        if (!(root instanceof Map)) return null;
        Map<?, ?> r = (Map<?, ?>) root;
        if (!(r.get("compte") instanceof Map)) return closedTrades(r, nowSeconds);
        Map<?, ?> m = (Map<?, ?>) r.get("compte");
        double bal = num(m.get("solde"));
        if (Double.isNaN(bal)) return null;
        Map<String, Object> out = new LinkedHashMap<>();
        long t = time(m.get("t"));
        out.put("src", "reel");
        out.put("t", t > 0 ? t : nowSeconds);
        out.put("cur", currency(str(m.get("devise"))));
        out.put("bal", bal);
        putNum(out, "eq", m.get("equite"));
        putNum(out, "open", m.get("latent"));
        putNum(out, "day", m.get("jour"));
        putNum(out, "week", m.get("semaine"));
        double pos = num(m.get("positions"));
        if (!Double.isNaN(pos) && pos >= 0) out.put("pos", (int) pos);
        String server = str(m.get("serveur"));
        if (!server.isEmpty()) out.put("server", server);
        String alert = m.containsKey("alerte") ? alert(m.get("alerte")) : alert(r.get("alerte_arret"));
        if (!alert.isEmpty()) out.put("alert", alert);
        return out;
    }

    /**
     * Ligne du briefing : « MT5 réel · Solde 10 234,56 $ · Jour +120,00 $ · Latent −55,50 $ · 2
     * positions », suivie de l'alerte d'arrêt s'il y en a une (valeurs NaN ou pos négatif : omis).
     */
    static String briefing(double bal, double day, double week, double open, int pos, String cur, String alert) {
        StringBuilder s = new StringBuilder("MT5 réel · Solde ").append(Glance.money(bal, cur));
        if (!Double.isNaN(day)) s.append(" · Jour ").append(Glance.signed(day, cur));
        if (!Double.isNaN(week)) s.append(" · Semaine ").append(Glance.signed(week, cur));
        if (!Double.isNaN(open) && pos != 0 && open != 0) s.append(" · Latent ").append(Glance.signed(open, cur));
        if (pos >= 0) s.append(" · ").append(pos).append(pos > 1 ? " positions" : " position");
        if (alert != null && !alert.isEmpty()) s.append(" · ⚠ ").append(alert);
        return s.toString();
    }

    /**
     * Sans bloc « compte » : solde de fin des trades clos (« depuis_debut »), net de la semaine
     * de bourse en cours et du jour (« semaines »), alerte d'arrêt ; partial = true (ni positions
     * ouvertes ni équité). null si le solde de fin est introuvable.
     */
    static Map<String, Object> closedTrades(Map<?, ?> r, long nowSeconds) {
        if (!(r.get("depuis_debut") instanceof Map)) return null;
        Map<?, ?> all = (Map<?, ?>) r.get("depuis_debut");
        double bal = endBalance(all);
        if (Double.isNaN(bal)) return null;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("src", "reel");
        out.put("partial", true);
        out.put("t", nowSeconds);
        String code = str(r.get("devise"));
        out.put("cur", currency(code.isEmpty() ? str(all.get("devise")) : code));
        out.put("bal", bal);
        String day = Glance.tradingDay(nowSeconds);
        Map<?, ?> week = week(r.get("semaines"), monday(day));
        if (week != null) {
            putNum(out, "week", week.get("net"));
            putNum(out, "day", dayNet(week, day));
        }
        String alert = alert(r.get("alerte_arret"));
        if (!alert.isEmpty()) out.put("alert", alert);
        return out;
    }

    /** Solde de fin : solde_fin, solde_final, soldeFin, soldes/solde {fin}, ou soldes [début, fin]. */
    static double endBalance(Map<?, ?> m) {
        for (String k : new String[] {"solde_fin", "solde_final", "soldeFin", "solde_de_fin"}) {
            double v = num(m.get(k));
            if (!Double.isNaN(v)) return v;
        }
        for (String k : new String[] {"soldes", "solde"}) {
            Object v = m.get(k);
            if (v instanceof Map) {
                for (String f : new String[] {"fin", "final"}) {
                    double d = num(((Map<?, ?>) v).get(f));
                    if (!Double.isNaN(d)) return d;
                }
            } else if (v instanceof List && ((List<?>) v).size() >= 2) {
                List<?> l = (List<?>) v;
                double d = num(l.get(l.size() - 1));
                if (!Double.isNaN(d)) return d;
            }
        }
        return Double.NaN;
    }

    /** Lundi (aaaa-mm-jj) de la semaine du jour day (aaaa-mm-jj). */
    static String monday(String day) {
        java.time.LocalDate d = java.time.LocalDate.parse(day);
        return d.minusDays(d.getDayOfWeek().getValue() - 1).toString();
    }

    /**
     * Semaine du lundi monday dans « semaines » : objet indexé par date, ou liste d'objets dont
     * « lundi », « debut », « semaine », « du » ou « date » commence par cette date.
     */
    static Map<?, ?> week(Object weeks, String monday) {
        if (weeks instanceof Map) {
            Object w = ((Map<?, ?>) weeks).get(monday);
            return w instanceof Map ? (Map<?, ?>) w : null;
        }
        if (!(weeks instanceof List)) return null;
        for (Object w : (List<?>) weeks) {
            if (!(w instanceof Map)) continue;
            for (String k : new String[] {"lundi", "debut", "semaine", "du", "date"})
                if (str(((Map<?, ?>) w).get(k)).startsWith(monday)) return (Map<?, ?>) w;
        }
        return null;
    }

    /** Net du jour day dans une semaine : « net_par_jour » (ou « par_jour », « jours »), NaN sinon. */
    static double dayNet(Map<?, ?> week, String day) {
        for (String k : new String[] {"net_par_jour", "par_jour", "jours"}) {
            Object v = week.get(k);
            if (v instanceof Map) {
                Object x = ((Map<?, ?>) v).get(day);
                return x instanceof Map ? num(((Map<?, ?>) x).get("net")) : num(x);
            }
            if (v instanceof List)
                for (Object x : (List<?>) v)
                    if (x instanceof Map
                            && (day.equals(str(((Map<?, ?>) x).get("jour")))
                                    || day.equals(str(((Map<?, ?>) x).get("date")))))
                        return num(((Map<?, ?>) x).get("net"));
        }
        return Double.NaN;
    }

    /** « USD » → « $ », « EUR » → « € », « GBP » → « £ » ; « $ » sans devise. */
    static String currency(String code) {
        String c = code.trim().toUpperCase(java.util.Locale.ROOT);
        if (c.isEmpty() || c.equals("USD") || c.equals("$")) return "$";
        if (c.equals("EUR") || c.equals("€")) return "€";
        if (c.equals("GBP") || c.equals("£")) return "£";
        return code.trim();
    }

    /** Texte d'alerte d'arrêt, "" s'il n'y en a pas. */
    static String alert(Object a) {
        if (a == null) return "";
        if (a instanceof String) return ((String) a).trim();
        if (a instanceof Boolean) return (Boolean) a ? ALERT : "";
        if (a instanceof List) {
            List<String> parts = new ArrayList<>();
            for (Object x : (List<?>) a) {
                String s = alert(x);
                if (!s.isEmpty() && !parts.contains(s)) parts.add(s);
            }
            return String.join(" · ", parts);
        }
        if (a instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) a;
            boolean on = false;
            for (String k : new String[] {"active", "actif", "alerte", "declenchee"})
                if (Boolean.TRUE.equals(m.get(k))) on = true;
            if (!on) return "";
            for (String k : new String[] {"message", "texte", "raison", "detail"})
                if (m.get(k) instanceof String && !((String) m.get(k)).trim().isEmpty())
                    return ((String) m.get(k)).trim();
            return ALERT;
        }
        return "";
    }

    private static void putNum(Map<String, Object> out, String key, Object v) {
        double d = v instanceof Double ? (Double) v : num(v);
        if (!Double.isNaN(d)) out.put(key, d);
    }

    /** Nombre (ou texte numérique) fini, sinon NaN. */
    static double num(Object v) {
        double d = Double.NaN;
        if (v instanceof Number) d = ((Number) v).doubleValue();
        else if (v instanceof String) {
            try {
                d = Double.parseDouble(((String) v).trim().replace(',', '.'));
            } catch (NumberFormatException ignored) {
            }
        }
        return Double.isInfinite(d) ? Double.NaN : d;
    }

    private static String str(Object v) {
        return v instanceof String ? (String) v : "";
    }

    /** Heure en secondes : nombre (secondes ou millisecondes) ou texte ISO 8601 ; 0 si illisible. */
    static long time(Object v) {
        double d = num(v);
        if (!Double.isNaN(d) && d > 0) return (long) (d > 1e12 ? d / 1000 : d);
        if (v instanceof String) {
            try {
                return java.time.OffsetDateTime.parse(((String) v).trim()).toEpochSecond();
            } catch (RuntimeException ignored) {
            }
        }
        return 0;
    }

    // ---- Lecteur JSON minimal : Map, List, Double, String, Boolean, null ---------------------

    /** Valeur JSON de s (NaN et Infinity acceptés, comme les écrit Python) ; exception si invalide. */
    static Object json(String s) {
        if (s == null) throw new IllegalArgumentException("vide");
        Reader r = new Reader(s);
        Object v = r.value(0);
        r.space();
        if (r.i != s.length()) throw new IllegalArgumentException("fin inattendue");
        return v;
    }

    private static final class Reader {
        final String s;
        int i;

        Reader(String s) {
            this.s = s;
        }

        void space() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        }

        IllegalArgumentException error() {
            return new IllegalArgumentException("JSON invalide à " + i);
        }

        Object value(int depth) {
            if (depth > 64) throw error();
            space();
            if (i >= s.length()) throw error();
            char ch = s.charAt(i);
            if (ch == '{') return object(depth);
            if (ch == '[') return array(depth);
            if (ch == '"') return string();
            if (s.startsWith("true", i)) return word("true", Boolean.TRUE);
            if (s.startsWith("false", i)) return word("false", Boolean.FALSE);
            if (s.startsWith("null", i)) return word("null", null);
            if (s.startsWith("NaN", i)) return word("NaN", Double.NaN);
            if (s.startsWith("Infinity", i)) return word("Infinity", Double.POSITIVE_INFINITY);
            if (s.startsWith("-Infinity", i)) return word("-Infinity", Double.NEGATIVE_INFINITY);
            return number();
        }

        Object word(String w, Object v) {
            i += w.length();
            return v;
        }

        Map<String, Object> object(int depth) {
            Map<String, Object> m = new LinkedHashMap<>();
            i++;
            space();
            if (i < s.length() && s.charAt(i) == '}') {
                i++;
                return m;
            }
            while (true) {
                space();
                if (i >= s.length() || s.charAt(i) != '"') throw error();
                String k = string();
                space();
                if (i >= s.length() || s.charAt(i) != ':') throw error();
                i++;
                m.put(k, value(depth + 1));
                space();
                if (i >= s.length()) throw error();
                char ch = s.charAt(i++);
                if (ch == '}') return m;
                if (ch != ',') throw error();
            }
        }

        List<Object> array(int depth) {
            List<Object> l = new ArrayList<>();
            i++;
            space();
            if (i < s.length() && s.charAt(i) == ']') {
                i++;
                return l;
            }
            while (true) {
                l.add(value(depth + 1));
                space();
                if (i >= s.length()) throw error();
                char ch = s.charAt(i++);
                if (ch == ']') return l;
                if (ch != ',') throw error();
            }
        }

        String string() {
            StringBuilder b = new StringBuilder();
            i++;
            while (i < s.length()) {
                char ch = s.charAt(i++);
                if (ch == '"') return b.toString();
                if (ch != '\\') {
                    b.append(ch);
                    continue;
                }
                if (i >= s.length()) break;
                char e = s.charAt(i++);
                switch (e) {
                    case 'n': b.append('\n'); break;
                    case 't': b.append('\t'); break;
                    case 'r': b.append('\r'); break;
                    case 'b': b.append('\b'); break;
                    case 'f': b.append('\f'); break;
                    case 'u':
                        if (i + 4 > s.length()) throw error();
                        try {
                            b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        } catch (NumberFormatException x) {
                            throw error();
                        }
                        i += 4;
                        break;
                    default: b.append(e); // \" \\ \/
                }
            }
            throw error();
        }

        Double number() {
            int start = i;
            if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
            while (i < s.length() && "0123456789.eE+-".indexOf(s.charAt(i)) >= 0) i++;
            if (start == i) throw error();
            try {
                return Double.parseDouble(s.substring(start, i));
            } catch (NumberFormatException x) {
                throw error();
            }
        }
    }
}
