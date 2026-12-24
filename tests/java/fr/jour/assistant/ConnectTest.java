package fr.jour.assistant;

import java.util.Date;

import java.text.SimpleDateFormat;

import java.util.TimeZone;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tests hors Android des connexions automatiques : client IMAP face à un serveur simulé,
 * décodage MIME, chiffrement du relais MT5 (vecteur produit par un modèle Python de
 * l'Expert Advisor) et scores de santé.
 */
public class ConnectTest {
    static int fail = 0;

    static void check(String label, boolean ok) {
        System.out.println((ok ? "OK    " : "ÉCHEC ") + label);
        if (!ok) fail++;
    }

    static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    static String literal(String content) {
        return "{" + bytes(content).length + "}\r\n" + content;
    }

    /** Réponses de Muse : objet JSON seul, dans un bloc de code ou au milieu d'une phrase. */
    static void muse() {
        String obj = "{\"action\":\"task\",\"title\":\"Appeler {Paul}\",\"space\":\"Perso\"}";
        check("Muse : objet seul", obj.equals(AiRules.jsonObject(obj)));
        check("Muse : bloc ```json", obj.equals(AiRules.jsonObject("```json\n" + obj + "\n```")));
        check("Muse : phrase autour", obj.equals(AiRules.jsonObject("Voici l'action : " + obj + " Bonne journée !")));
        check("Muse : guillemet échappé", "{\"title\":\"dit \\\"}\\\" ici\"}".equals(AiRules.jsonObject("x {\"title\":\"dit \\\"}\\\" ici\"} y")));
        check("Muse : objet incomplet refusé", AiRules.jsonObject("{\"action\":\"task\"") == null && AiRules.jsonObject("pas de JSON") == null && AiRules.jsonObject(null) == null);
        check("Muse : nom de modèle", AiRules.modelName("muse-spark-1.3") && !AiRules.modelName("muse spark") && !AiRules.modelName("../x?y"));
        check("Muse : erreurs lisibles", AiRules.museError(401, "").contains("Clé API Meta") && AiRules.museError(403, "region").endsWith(" : region") && AiRules.museError(404, "").contains("muse-spark-1.3"));
    }

    public static void main(String[] args) throws Exception {
        mime();
        imap();
        relay();
        scores();
        v10();
        turbo();
        sync();
        real();
        muse();
        if (fail > 0) {
            System.out.println(fail + " échec(s)");
            System.exit(1);
        }
        System.out.println("Tous les tests de connexion passent");
    }

    /** Sheet TurboTracker : lien du Sheet, adresse de l'application Web, scores, script. */
    private static long at(String iso) {
        return java.time.Instant.parse(iso).toEpochMilli();
    }

    /** Compte réel lu dans /reel.json du tableau (RealRules), chiffres inventés. */
    static void real() {
        String body =
                "{\"semaines\": [{\"lundi\": \"2026-12-07\", \"net\": 412.5}],"
                        + " \"depuis_debut\": {\"net\": NaN, \"nombre\": 31},"
                        + " \"regles_arret\": {\"cassure\": {\"S2\": false, \"S3\": false}},"
                        + " \"alerte_arret\": false,"
                        + " \"compte\": {\"t\": 1797170700, \"devise\": \"USD\", \"serveur\": \"Courtier-Live\","
                        + " \"solde\": 10234.56, \"equite\": 10290.1, \"positions\": 2, \"latent\": -55.5,"
                        + " \"jour\": 120, \"semaine\": null, \"alerte\": \"\", \"note\": \"\\u00e9t\\u00e9 \\\"ok\\\"\"}}";
        java.util.Map<String, Object> a = RealRules.account(body, 99);
        check("Compte réel : bloc « compte » lu",
                a != null && "reel".equals(a.get("src")) && Long.valueOf(1797170700L).equals(a.get("t"))
                        && "$".equals(a.get("cur")) && Double.valueOf(10234.56).equals(a.get("bal"))
                        && Double.valueOf(10290.1).equals(a.get("eq")) && Integer.valueOf(2).equals(a.get("pos"))
                        && Double.valueOf(-55.5).equals(a.get("open")) && Double.valueOf(120).equals(a.get("day"))
                        && !a.containsKey("week") && "Courtier-Live".equals(a.get("server")) && !a.containsKey("alert"));
        check("Compte réel : sans bloc « compte » ni solde, rien",
                RealRules.account("{\"semaines\": []}", 99) == null
                        && RealRules.account("{\"compte\": {\"solde\": null}}", 99) == null
                        && RealRules.account("pas du JSON", 99) == null
                        && RealRules.account("[1, 2]", 99) == null
                        && RealRules.account(null, 99) == null);
        java.util.Map<String, Object> b =
                RealRules.account("{\"compte\": {\"solde\": \"5000,25\", \"devise\": \"EUR\", \"t\": 1797170700123},"
                        + " \"alerte_arret\": {\"active\": true, \"raison\": \"S3 cassure atteinte\"}}", 99);
        check("Compte réel : millisecondes, euros, alerte d'arrêt de « alerte_arret »",
                b != null && Long.valueOf(1797170700L).equals(b.get("t")) && "€".equals(b.get("cur"))
                        && Double.valueOf(5000.25).equals(b.get("bal")) && "S3 cassure atteinte".equals(b.get("alert")));
        check("Compte réel : heure absente → heure du relevé ; ISO 8601 accepté",
                Long.valueOf(99).equals(RealRules.account("{\"compte\": {\"solde\": 1}}", 99).get("t"))
                        && RealRules.time("2026-12-13T14:05:00+01:00") == 1797167100L);
        check("Alerte d'arrêt : texte, vrai, liste, objet",
                RealRules.alert("S2 retour").equals("S2 retour") && RealRules.alert(true).equals(RealRules.ALERT)
                        && RealRules.alert(false).isEmpty() && RealRules.alert(null).isEmpty()
                        && RealRules.alert(java.util.Arrays.asList("S2 a", "", "S3 b")).equals("S2 a · S3 b")
                        && RealRules.alert(java.util.Collections.singletonMap("actif", false)).isEmpty()
                        && RealRules.alert(java.util.Collections.singletonMap("alerte", true)).equals(RealRules.ALERT)
                        && RealRules.alert(1).isEmpty());
        Object j = RealRules.json("{\"a\": [1, -2.5e2, true, null, \"x\\ny\"], \"b\": {}}");
        check("Lecteur JSON : objets, listes, nombres, échappements",
                j instanceof java.util.Map
                        && ((java.util.List<?>) ((java.util.Map<?, ?>) j).get("a")).get(1).equals(-250.0)
                        && "x\ny".equals(((java.util.List<?>) ((java.util.Map<?, ?>) j).get("a")).get(4))
                        && ((java.util.Map<?, ?>) j).get("b") instanceof java.util.Map);
        boolean refused = true;
        for (String bad : new String[] {"{", "{\"a\" 1}", "[1,]x", "\"abc", "{\"a\": tru}"}) {
            try {
                RealRules.json(bad);
                refused = false;
            } catch (IllegalArgumentException expected) {
            }
        }
        check("Lecteur JSON : textes invalides refusés", refused);
        long friday = at("2026-12-11T12:00:00Z") / 1000;
        java.util.Map<String, Object> f =
                RealRules.account("{\"depuis_debut\": {\"net\": 1500, \"solde_debut\": 98500, \"solde_fin\": 100000},"
                        + " \"semaines\": [{\"lundi\": \"2026-11-30\", \"net\": 9}, {\"lundi\": \"2026-12-07\", \"net\": 412.5,"
                        + " \"net_par_jour\": {\"2026-12-11\": -20}}], \"alerte_arret\": \"S2 retour\"}", friday);
        check("Compte réel sans bloc « compte » : solde de fin, semaine, jour, alerte",
                f != null && Boolean.TRUE.equals(f.get("partial")) && Double.valueOf(100000).equals(f.get("bal"))
                        && Double.valueOf(412.5).equals(f.get("week")) && Double.valueOf(-20).equals(f.get("day"))
                        && Long.valueOf(friday).equals(f.get("t")) && "S2 retour".equals(f.get("alert"))
                        && !f.containsKey("open") && "$".equals(f.get("cur")));
        java.util.Map<String, Object> g =
                RealRules.account("{\"depuis_debut\": {\"soldes\": {\"debut\": 98500, \"fin\": 99000}},"
                        + " \"semaines\": {\"2026-12-07\": {\"net\": 5, \"net_par_jour\": [{\"jour\": \"2026-12-11\", \"net\": 7}]}}}", friday);
        check("Compte réel sans bloc « compte » : autres formes (soldes {fin}, semaines par date)",
                g != null && Double.valueOf(99000).equals(g.get("bal")) && Double.valueOf(5).equals(g.get("week"))
                        && Double.valueOf(7).equals(g.get("day"))
                        && Double.valueOf(97000).equals(RealRules.account("{\"depuis_debut\": {\"soldes\": [98500, 97000]}}", friday).get("bal")));
        check("Compte réel : sans solde de fin, rien ; lundi de la semaine",
                RealRules.account("{\"depuis_debut\": {\"net\": 1500}}", friday) == null
                        && RealRules.monday("2026-12-13").equals("2026-12-07") && RealRules.monday("2026-12-07").equals("2026-12-07"));
        check("Widget : « Démo » pour un serveur de démo",
                Glance.accountLabel("FTMO-Demo").equals("Démo") && Glance.accountLabel("MetaQuotes-DEMO").equals("Démo")
                        && Glance.accountLabel("Courtier-Live").equals("MT5") && Glance.accountLabel(null).equals("MT5"));
        String line = RealRules.briefing(10234.56, 120, Double.NaN, -55.5, 2, "$", "S3 cassure");
        check("Briefing : compte réel " + line,
                line.equals("MT5 réel · Solde 10\u202f234,56 $ · Jour +120,00 $ · Latent −55,50 $ · 2 positions · ⚠ S3 cassure")
                        || line.equals("MT5 réel · Solde 10\u00a0234,56 $ · Jour +120,00 $ · Latent −55,50 $ · 2 positions · ⚠ S3 cassure"));
        check("Briefing : compte réel sans position ni détail",
                RealRules.briefing(500, Double.NaN, Double.NaN, Double.NaN, -1, "€", "").equals("MT5 réel · Solde 500,00 €")
                        && RealRules.briefing(500, Double.NaN, 40, 0, 0, "$", "").equals("MT5 réel · Solde 500,00 $ · Semaine +40,00 $ · 0 position"));
    }

    /** Relève de fond économe : week-end, relèves en double, batterie (SyncRules). */
    static void sync() {
        check("Marché ouvert en semaine et jusqu'à la clôture du vendredi (UTC+2 l'hiver)",
                !SyncRules.marketClosed(at("2026-12-09T12:00:00Z"))
                        && !SyncRules.marketClosed(at("2026-12-11T21:59:00Z"))
                        && !SyncRules.marketClosed(at("2026-12-11T22:10:00Z")));
        check("Marché fermé du samedi 00:30 au lundi 00:00 heure serveur (hiver)",
                SyncRules.marketClosed(at("2026-12-11T22:30:00Z"))
                        && SyncRules.marketClosed(at("2026-12-12T10:00:00Z"))
                        && SyncRules.marketClosed(at("2026-12-13T21:59:00Z"))
                        && !SyncRules.marketClosed(at("2026-12-13T22:00:00Z")));
        check("Marché fermé l'été (UTC+3) : vendredi 21 h 30 → dimanche 21 h UTC",
                !SyncRules.marketClosed(at("2026-07-10T21:29:00Z"))
                        && SyncRules.marketClosed(at("2026-07-10T21:30:00Z"))
                        && SyncRules.marketClosed(at("2026-07-11T12:00:00Z"))
                        && SyncRules.marketClosed(at("2026-07-12T20:59:00Z"))
                        && !SyncRules.marketClosed(at("2026-07-12T21:00:00Z")));
        check("Réouverture du marché, changements d'heure compris",
                SyncRules.reopen(at("2026-12-12T10:00:00Z")) == at("2026-12-13T22:00:00Z")
                        && SyncRules.reopen(at("2026-07-12T05:00:00Z")) == at("2026-07-12T21:00:00Z")
                        && SyncRules.reopen(at("2026-03-07T12:00:00Z")) == at("2026-03-08T21:00:00Z")
                        && SyncRules.reopen(at("2026-10-31T12:00:00Z")) == at("2026-11-01T22:00:00Z")
                        && SyncRules.reopen(at("2026-12-09T12:00:00Z")) == at("2026-12-09T12:00:00Z"));
        long now = at("2026-12-09T12:00:00Z"), min = 60000L;
        check("Widget : relève 15 min après la dernière, réouverture le week-end",
                SyncRules.tickAt(now - 2 * min, now) == now + 13 * min
                        && SyncRules.tickAt(0, now) == now + min
                        && SyncRules.tickAt(now - 30 * min, now) == now + min
                        && SyncRules.tickAt(at("2026-12-11T22:19:00Z"), at("2026-12-11T22:20:00Z"))
                                == at("2026-12-13T22:01:00Z"));
        check("Mails et météo une fois sur deux (25 min au moins)",
                SyncRules.fullDue(0, now) && !SyncRules.fullDue(now - 20 * min, now)
                        && SyncRules.fullDue(now - 25 * min, now) && SyncRules.fullDue(now + 60 * min, now));
        check("Relève MT5 de fond sautée si une autre a moins de 10 min",
                SyncRules.fresh(now - 5 * min, now, SyncRules.BACKGROUND_FRESH_MS)
                        && !SyncRules.fresh(now - 11 * min, now, SyncRules.BACKGROUND_FRESH_MS)
                        && !SyncRules.fresh(0, now, SyncRules.BACKGROUND_FRESH_MS)
                        && !SyncRules.fresh(now + min, now, SyncRules.BACKGROUND_FRESH_MS));
        check("Économie d'énergie : batterie sous 15 % ou mode économie, hors charge",
                !SyncRules.saving(50, false, false) && SyncRules.saving(14, false, false)
                        && !SyncRules.saving(15, false, false) && !SyncRules.saving(14, true, false)
                        && SyncRules.saving(80, false, true) && !SyncRules.saving(80, true, true)
                        && !SyncRules.saving(-1, false, false));
        check("Bouton ⟳ : relève toujours faite (délai minimal nul)",
                !SyncRules.fresh(now - 1000, now, 0) && !SyncRules.fresh(now, now, 0));
        check("Bouton ⟳ : « Relève… » affiché au plus 70 s",
                SyncRules.busy(now - 10000, now) && !SyncRules.busy(now - 70000, now)
                        && !SyncRules.busy(0, now) && !SyncRules.busy(now + 5000, now));
        check("Bouton ⟳ : message après la relève",
                "MT5 à jour".equals(SyncRules.tapMessage(true, true, true, "", ""))
                        && "MT5 à jour · Compte réel : /reel.json introuvable"
                                .equals(SyncRules.tapMessage(true, true, true, "", "Compte réel : /reel.json introuvable"))
                        && SyncRules.tapMessage(false, true, false, "Tableau injoignable", "").startsWith("Tailscale ne s’est pas reconnecté")
                        && "Tableau injoignable".equals(SyncRules.tapMessage(false, true, true, "Tableau injoignable", ""))
                        && "Relais ntfy.sh injoignable".equals(SyncRules.tapMessage(false, false, true, "Relais ntfy.sh injoignable", null))
                        && "Relève MT5 sans réponse".equals(SyncRules.tapMessage(false, false, true, null, null)));
    }

    static void turbo() {
        String id = "1gAbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcd";
        check("TurboTracker : identifiant tiré du lien du Sheet",
                TurboRules.sheetId("https://docs.google.com/spreadsheets/d/" + id + "/edit?usp=sharing").equals(id)
                        && TurboRules.sheetId("  " + id + " ").equals(id)
                        && TurboRules.sheetId("https://docs.google.com/document/d/" + id).isEmpty()
                        && TurboRules.sheetId("bonjour").isEmpty() && TurboRules.sheetId(null).isEmpty());
        check("TurboTracker : adresse d'application Web",
                TurboRules.execUrl("https://script.google.com/macros/s/AKfycbx-12_ab/exec")
                        && TurboRules.execUrl(" https://script.google.com/a/macros/exemple.fr/s/AKfy/exec ")
                        && !TurboRules.execUrl("https://script.google.com/macros/s/AKfycbx/dev")
                        && !TurboRules.execUrl("http://script.google.com/macros/s/AKfycbx/exec")
                        && !TurboRules.execUrl("https://script.google.com.evil.fr/macros/s/x/exec")
                        && !TurboRules.execUrl(null));
        check("TurboTracker : scores de 0 à 100 ou vides",
                TurboRules.score("") && TurboRules.score("0") && TurboRules.score("82") && TurboRules.score("100")
                        && !TurboRules.score("101") && !TurboRules.score("-3") && !TurboRules.score("8,5")
                        && !TurboRules.score("1000") && TurboRules.score(null));
        check("TurboTracker : jour aaaa-mm-jj",
                TurboRules.day("2026-12-10") && !TurboRules.day("10/12/2026") && !TurboRules.day(null));
        String filled = TurboRules.fill("var SHEET_ID = '%SHEET_ID%';\nvar TOKEN = '%TOKEN%';", id, "abc123");
        check("TurboTracker : script rempli", filled.equals("var SHEET_ID = '" + id + "';\nvar TOKEN = 'abc123';"));
        check("TurboTracker : erreurs du script lisibles",
                TurboRules.message("unauthorized").startsWith("Jeton refusé")
                        && TurboRules.message("Exception: SpreadsheetApp.openById refusé").contains("accès au Sheet")
                        && TurboRules.message("type").contains("script de Yellow")
                        && TurboRules.message("colonne x absente").equals("Script : colonne x absente"));
        long noon = 1796905800000L; // jeu. 10/12/2026 13:30 à Paris
        TimeZone saved = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"));
            check("Widget : scores Samsung du jour",
                    Glance.sameDay(noon, noon - 13 * 3600000L)
                            && !Glance.sameDay(noon, noon - 14 * 3600000L)
                            && !Glance.sameDay(0, noon));
        } finally {
            TimeZone.setDefault(saved);
        }
    }

    static void mime() {
        check("Mot encodé base64", Mime.words("=?UTF-8?B?UsOpdW5pb24gZGUgbGFuY2VtZW50?=").equals("Réunion de lancement"));
        check(
                "Caractère coupé entre deux mots encodés",
                Mime.words("=?UTF-8?Q?R=C3?= =?UTF-8?Q?=A9union_projet?=").equals("Réunion projet"));
        check("Mot ISO-8859-1 au milieu du texte", Mime.words("Re: =?ISO-8859-1?Q?Caf=E9?= demain").equals("Re: Café demain"));
        String[] a = Mime.address("\"Dupont, Marie\" <marie@exemple.fr>");
        check("Expéditeur entre guillemets", a[0].equals("Dupont, Marie") && a[1].equals("marie@exemple.fr"));
        a = Mime.address("=?UTF-8?B?w4lsb2RpZQ==?= <elodie@exemple.fr>");
        check("Expéditeur encodé", a[0].equals("Élodie") && a[1].equals("elodie@exemple.fr"));
        a = Mime.address("noreply@banque.fr");
        check("Adresse seule", a[0].equals("noreply@banque.fr"));

        String alt =
                "--b1\r\nContent-Type: text/plain; charset=\"utf-8\"\r\nContent-Transfer-Encoding:"
                        + " quoted-printable\r\n\r\nBonjour Marie,=0D=0A=0D=0ALa r=C3=A9union est d=C3=A9plac=C3=A9e =\r\n"
                        + "=C3=A0 jeudi 14 h.\r\n--b1\r\nContent-Type: text/html; charset=utf-8\r\n\r\n<p>HTML</p>\r\n--b1--\r\n";
        String body = Mime.body("multipart/alternative; boundary=\"b1\"", null, bytes(alt), 500);
        check("multipart/alternative : texte brut décodé (" + body.replace("\n", "⏎") + ")",
                body.equals("Bonjour Marie,\n\nLa réunion est déplacée à jeudi 14 h."));

        String html =
                "<html><head><style>p{color:red}</style></head><body><p>Votre facture&nbsp;n&deg;42"
                        + " de 89,90&nbsp;&euro; est disponible.</p><p>L&#39;&eacute;quipe</p></body></html>";
        body = Mime.body("text/html; charset=utf-8", "7bit", bytes(html), 500);
        check("HTML seul : balises et styles retirés (" + body.replace("\n", "⏎") + ")",
                body.startsWith("Votre facture n") && body.contains("89,90 € est disponible.") && body.endsWith("L'équipe")
                        && !body.contains("color"));

        String mixed =
                "--ext\r\nContent-Type: multipart/alternative; boundary=int\r\n\r\n--int\r\n"
                        + "Content-Type: text/plain; charset=windows-1252\r\nContent-Transfer-Encoding: base64\r\n\r\n"
                        + "Q29tbWFuZGUgZXhw6WRp6WUggCBsaXZyYWlzb24gZGVtYWlu\r\n--int--\r\n--ext\r\n"
                        + "Content-Type: application/pdf\r\n\r\nJVBERi0x\r\n--ext--";
        body = Mime.body("multipart/mixed; boundary=ext", null, bytes(mixed), 500);
        check("multipart imbriqué, base64 Windows-1252 (" + body + ")", body.equals("Commande expédiée € livraison demain"));

        String truncated = "--b\r\nContent-Type: text/html\r\nContent-Transfer-Encoding: base64\r\n\r\nPHA+QWxsbyBsZSBjb25zZWlsPC9wPjxzdHlsZT5ib2R5e";
        body = Mime.body("multipart/alternative; boundary=b", null, bytes(truncated), 500);
        check("Aperçu tronqué au milieu d'un style (" + body + ")", body.equals("Allo le conseil"));

        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 300; i++) longText.append("mot ");
        body = Mime.body(null, null, bytes(longText.toString()), 100);
        check("Aperçu limité en longueur", body.length() <= 101 && body.endsWith("…"));
    }

    static void imap() throws Exception {
        String headers1 =
                "From: =?UTF-8?Q?Cabinet_Mart=C3=AEn?= <contact@cabinet.fr>\r\n"
                        + "Subject: Devis =?UTF-8?B?w6AgdmFsaWRlcg==?= avant vendredi\r\n"
                        + "Date: Thu, 03 Dec 2026 19:04:11 +0100\r\n"
                        + "Content-Type: text/plain; charset=utf-8\r\n\r\n";
        String text1 = "Bonjour,\r\nmerci de valider le devis ci-joint.\r\n";
        String headers2 = "From: Banque <noreply@banque.fr>\r\nSubject: Relevé (disponible)\r\n\r\n";
        String text2 = "Votre relevé de novembre est disponible.";
        String server =
                "* OK [CAPABILITY IMAP4rev1 SASL-IR X-GM-EXT-1 AUTH=XOAUTH2] Gimap ready\r\n"
                        + "+ go ahead\r\n"
                        + "Y1 OK [CAPABILITY IMAP4rev1 X-GM-EXT-1 UIDPLUS] marie@exemple.fr authenticated\r\n"
                        + "* FLAGS (\\Answered \\Flagged \\Draft \\Deleted \\Seen)\r\n"
                        + "* OK [PERMANENTFLAGS ()] Flags permitted.\r\n"
                        + "* OK [UIDVALIDITY 7] UIDs valid.\r\n"
                        + "* 42 EXISTS\r\n* 0 RECENT\r\n"
                        + "Y2 OK [READ-ONLY] INBOX selected. (Success)\r\n"
                        + "* SEARCH 1040 1041\r\n"
                        + "Y3 OK SEARCH completed\r\n"
                        + "* 40 FETCH (X-GM-LABELS (\"\\\\Important\" \"\\\\Inbox\") UID 1040 FLAGS () INTERNALDATE"
                        + " \"03-Dec-2026 18:04:11 +0000\" BODY[HEADER.FIELDS (FROM SUBJECT DATE CONTENT-TYPE"
                        + " CONTENT-TRANSFER-ENCODING)] " + literal(headers1)
                        + " BODY[TEXT]<0> " + literal(text1) + ")\r\n"
                        + "* 41 FETCH (UID 1041 FLAGS (\\Seen) INTERNALDATE \" 4-Dec-2026 07:00:00 +0100\""
                        + " BODY[HEADER.FIELDS (FROM SUBJECT)] " + literal(headers2)
                        + " BODY[TEXT]<0> \"" + text2 + "\")\r\n"
                        + "Y4 OK Success\r\n"
                        + "* BYE LOGOUT Requested\r\nY5 OK 73 good day\r\n";
        ByteArrayOutputStream client = new ByteArrayOutputStream();
        Imap imap = new Imap(null, new ByteArrayInputStream(bytes(server)), client);
        imap.greeting();
        check("Capacités lues dans l'accueil", imap.can("X-GM-EXT-1") && imap.can("SASL-IR"));
        imap.login("marie@exemple.fr", "pässword");
        imap.examine("INBOX");
        check("UIDVALIDITY et nombre de messages", imap.uidValidity == 7 && imap.exists == 42);
        List<Long> uids = imap.search("SINCE 1-Dec-2026 X-GM-RAW \"-category:promotions\"");
        check("Résultat de UID SEARCH", uids.size() == 2 && uids.get(1) == 1041L);
        List<Map<String, Object>> messages = imap.fetch("1040,1041", "(UID FLAGS)");
        imap.logout();
        check("Deux messages relevés", messages.size() == 2);
        Map<String, Object> m = messages.get(0);
        check("UID et date du premier message", Imap.string(m.get("UID")).equals("1040")
                && Imap.string(m.get("INTERNALDATE")).equals("03-Dec-2026 18:04:11 +0000"));
        Map<String, String> h = Mime.headers(Imap.bytes(m, "BODY[HEADER"));
        check("Expéditeur décodé", Mime.address(h.get("from"))[0].equals("Cabinet Martîn"));
        check("Objet décodé", Mime.words(h.get("subject")).equals("Devis à valider avant vendredi"));
        check("Libellé Important de Gmail", String.valueOf(m.get("X-GM-LABELS")).contains("\\Important"));
        String body = Mime.body(h.get("content-type"), h.get("content-transfer-encoding"), Imap.bytes(m, "BODY[TEXT]"), 500);
        check("Corps du premier message", body.equals("Bonjour,\nmerci de valider le devis ci-joint."));
        Map<String, Object> m2 = messages.get(1);
        check("Corps en chaîne entre guillemets", Mime.body(null, null, Imap.bytes(m2, "BODY[TEXT]"), 500).equals(text2));
        check("Drapeau lu", String.valueOf(m2.get("FLAGS")).contains("\\Seen"));
        String sent = new String(client.toByteArray(), StandardCharsets.UTF_8);
        check("Commandes envoyées (lecture seule)",
                sent.startsWith("Y1 LOGIN \"marie@exemple.fr\" {9}\r\npässword\r\nY2 EXAMINE \"INBOX\"\r\n")
                        && sent.contains("Y3 UID SEARCH SINCE 1-Dec-2026")
                        && sent.contains("Y4 UID FETCH 1040,1041 (UID FLAGS)\r\n")
                        && sent.endsWith("Y5 LOGOUT\r\n")
                        && !sent.contains("SELECT") && !sent.contains("STORE"));

        // Suppression : corbeille trouvée par l'attribut \Trash puis UID MOVE
        String gmailTrash =
                "* OK [CAPABILITY IMAP4rev1 MOVE UIDPLUS] ready\r\n"
                        + "* LIST (\\HasNoChildren) \"/\" \"INBOX\"\r\n"
                        + "* LIST (\\HasChildren \\Noselect) \"/\" \"[Gmail]\"\r\n"
                        + "* LIST (\\HasNoChildren \\Trash) \"/\" \"[Gmail]/Corbeille\"\r\n"
                        + "Y1 OK Success\r\n"
                        + "* OK [UIDVALIDITY 7] UIDs valid.\r\n* 42 EXISTS\r\n"
                        + "Y2 OK [READ-WRITE] INBOX selected.\r\n"
                        + "* OK [COPYUID 9 1040,1041 88:89]\r\n* 41 EXPUNGE\r\n* 40 EXPUNGE\r\n"
                        + "Y3 OK Done\r\n";
        ByteArrayOutputStream out3 = new ByteArrayOutputStream();
        Imap g = new Imap(null, new ByteArrayInputStream(bytes(gmailTrash)), out3);
        g.greeting();
        String trash = g.trashFolder();
        g.select("INBOX");
        g.moveToTrash(Arrays.asList(1040L, 1041L), trash);
        String sent3 = new String(out3.toByteArray(), StandardCharsets.UTF_8);
        check("Corbeille Gmail trouvée (" + trash + ")", "[Gmail]/Corbeille".equals(trash) && g.uidValidity == 7);
        check("Mails déplacés vers la corbeille",
                sent3.equals("Y1 LIST \"\" \"*\"\r\nY2 SELECT \"INBOX\"\r\nY3 UID MOVE 1040,1041 \"[Gmail]/Corbeille\"\r\n"));
        // Serveur sans MOVE : corbeille trouvée par son nom, COPY puis effacement
        String plain =
                "* OK [CAPABILITY IMAP4rev1 UIDPLUS] ready\r\n"
                        + "* LIST (\\HasNoChildren) \".\" INBOX\r\n"
                        + "* LIST (\\HasNoChildren) \".\" \"INBOX.Trash\"\r\n"
                        + "Y1 OK LIST done\r\nY2 OK COPY done\r\nY3 OK STORE done\r\nY4 OK EXPUNGE done\r\n";
        ByteArrayOutputStream out4 = new ByteArrayOutputStream();
        Imap o = new Imap(null, new ByteArrayInputStream(bytes(plain)), out4);
        o.greeting();
        String trash2 = o.trashFolder();
        o.moveToTrash(Collections.singletonList(77L), trash2);
        check("Corbeille par son nom, copie puis effacement",
                "INBOX.Trash".equals(trash2)
                        && new String(out4.toByteArray(), StandardCharsets.UTF_8).equals(
                                "Y1 LIST \"\" \"*\"\r\nY2 UID COPY 77 \"INBOX.Trash\"\r\n"
                                        + "Y3 UID STORE 77 +FLAGS.SILENT (\\Deleted)\r\nY4 UID EXPUNGE 77\r\n"));

        String refused =
                "* OK IMAP ready\r\nY1 OK [CAPABILITY IMAP4rev1 SASL-IR AUTH=XOAUTH2] Capability\r\n"
                        + "* CAPABILITY IMAP4rev1 SASL-IR AUTH=XOAUTH2\r\n"
                        + "Y2 OK CAPABILITY completed\r\n"
                        + "+ eyJzdGF0dXMiOiI0MDAiLCJzY2hlbWVzIjoiQmVhcmVyIn0=\r\n"
                        + "Y3 NO AUTHENTICATE failed.\r\n";
        ByteArrayOutputStream out2 = new ByteArrayOutputStream();
        Imap outlook = new Imap(null, new ByteArrayInputStream(bytes(refused)), out2);
        outlook.greeting();
        outlook.run("NOOP");
        outlook.capability();
        String error = "";
        try {
            outlook.xoauth2("marie@outlook.fr", "jeton");
        } catch (Imap.Refused e) {
            error = e.getMessage();
        }
        String sent2 = new String(out2.toByteArray(), StandardCharsets.UTF_8);
        check("XOAUTH2 refusé : erreur remontée (" + error + ")", error.contains("AUTHENTICATE failed"));
        check("XOAUTH2 : réponse initiale puis ligne vide après l'erreur",
                sent2.contains("Y3 AUTHENTICATE XOAUTH2 dXNlcj1tYXJpZUBvdXRsb29rLmZyAWF1dGg9QmVhcmVyIGpldG9uAQE=\r\n\r\n"));
    }

    static void relay() throws Exception {
        String code = "MFRG-GZDF-MZTW-Q2LK-NNWG-23TP-OBYX-E4ZT";
        byte[] secret = RelayCrypto.parse(code);
        check("Code de jumelage lu", secret != null && secret.length == 20);
        check("Code relu identique", RelayCrypto.code(secret).equals(code));
        check("Code en minuscules sans tirets accepté", RelayCrypto.parse("mfrggzdfmztwq2lknnwg23tpobyxe4zt") != null);
        check("Code mal recopié refusé", RelayCrypto.parse("MFRG-GZDF-MZTW-Q2LK-NNWG-23TP-OBYX-E4Z1") == null
                && RelayCrypto.parse("MFRG-GZDF") == null);
        check("Sujet ntfy identique à l'Expert Advisor",
                RelayCrypto.topic(secret).equals("yellow-22fc59baf5f806d5aeb9da294968a20f"));
        String fromEa =
                "YB2:6970d1a20bad5eed0001a7c300000000:0fe4d3f6586e0b45bb87046daa72868515d58b3e2f11d511c3558d123574b9f0f495"
                        + "be6ad302f6f5b20e067fa53355b9d5409e751ccef09307c88cafe25670e76af8176df29b002503a03d5852632e17e64e39"
                        + "b98f1f150eeb5c3be58e01b660c8313f2c533661797d9db1b4bc24f2363f6aaafe522ffa4a356c89626bb757d68a9126d6"
                        + "b19950:5ae12c6f1c9f150931dc5776ae90b5adb657c16b6c009bd5aaa22f87864d7b29";
        String plain = RelayCrypto.open(secret, fromEa);
        check("Bilan de l'Expert Advisor déchiffré",
                ("{\"v\":2,\"t\":1796380000,\"cur\":\"EUR\",\"bal\":10234.5,\"eq\":10220.25,\"day\":125.3,"
                                + "\"open\":-14.25,\"pos\":2,\"broker\":\"Société Générale Bourse\"}")
                        .equals(plain));
        String tampered = fromEa.substring(0, 60) + (fromEa.charAt(60) == '0' ? '1' : '0') + fromEa.substring(61);
        check("Bilan modifié rejeté", RelayCrypto.open(secret, tampered) == null);
        byte[] other = RelayCrypto.parse("ABCD-EFGH-IJKL-MNOP-QRST-UVWX-YZ23-4567");
        check("Autre code : rejeté", RelayCrypto.open(other, fromEa) == null);
        check("Format inattendu rejeté", RelayCrypto.open(secret, "YAB1|EUR|1|2|3|4") == null);
        byte[] nonce = new byte[16];
        nonce[3] = 9;
        String sealed = RelayCrypto.seal(secret, nonce, "{\"v\":2,\"t\":1}");
        check("Aller-retour", "{\"v\":2,\"t\":1}".equals(RelayCrypto.open(secret, sealed)));
    }

    static void scores() {
        int good = Scores.sleep(470, 85, 100, 500, true);
        int shortNight = Scores.sleep(300, 40, 50, 340, true);
        int restless = Scores.sleep(470, 85, 100, 680, true);
        check("Bonne nuit ≥ 90 (" + good + ")", good >= 90);
        check("Nuit courte plus basse (" + shortNight + ")", shortNight < good - 25);
        check("Nuit agitée plus basse (" + restless + ")", restless < good);
        check("Sans phases : durée et efficacité seules (" + Scores.sleep(470, 0, 0, 500, false) + ")",
                Scores.sleep(470, 0, 0, 500, false) >= 90);
        check("Pas de nuit : -1", Scores.sleep(0, 0, 0, 0, false) == -1);
        int fresh = Scores.form(good, 55, 57, 9000, 8000);
        int tired = Scores.form(shortNight, 63, 57, 2000, 8000);
        check("Forme : reposé > fatigué (" + fresh + " > " + tired + ")", fresh > tired + 30);
        check("Forme sans fréquence cardiaque", Scores.form(80, -1, -1, 8000, 8000) == 86);
        check("Forme sans aucune donnée : -1", Scores.form(-1, -1, -1, -1, 8000) == -1);
        check("Appréciations", Scores.label(90).equals("Excellent") && Scores.label(60).equals("Correct"));
    }

    static double num(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v instanceof Number ? ((Number) v).doubleValue() : Double.NaN;
    }

    static String fixture(String name) throws Exception {
        return new String(java.nio.file.Files.readAllBytes(Paths.get("tests", "fixtures", name)), StandardCharsets.UTF_8);
    }

    /** Lecture de la page « Trades » du tableau ClaudeV10 (rendue avec ses données d'exemple). */
    static void v10() throws Exception {
        Map<String, Object> r = V10.parse(fixture("v10_trades.html"));
        check("V10 : page reconnue", r != null);
        check("V10 : résultat du jour " + r.get("day") + " / " + r.get("dayText"), num(r, "day") == 958 && "+958 $".equals(r.get("dayText")));
        check("V10 : semaine " + r.get("week") + " depuis " + r.get("weekFrom"), num(r, "week") == 4251 && "05/10".equals(r.get("weekFrom")));
        check("V10 : latent et jour avec latent", num(r, "open") == 247 && num(r, "dayLive") == 1205);
        check("V10 : équité et solde " + r.get("eq") + " " + r.get("bal"), num(r, "eq") == 201235 && num(r, "bal") == 200988);
        check("V10 : positions " + r.get("pos"), num(r, "pos") == 2);
        check("V10 : gains et creux " + r.get("gainDay") + " " + r.get("gainWeek") + " " + r.get("dd"),
                "0,31 %".equals(r.get("gainDay")) && "0,62 %".equals(r.get("gainWeek")) && "0,12 %".equals(r.get("dd")));
        check("V10 : heartbeat " + r.get("hbAge") + " · " + r.get("hbTime") + " · " + r.get("broker"),
                "il y a 5 min".equals(r.get("hbAge")) && "09/10 18:00".equals(r.get("hbTime")) && "Broker fictif".equals(r.get("broker")));
        check("V10 : pas de pause", !r.containsKey("pause"));

        Map<String, Object> p = V10.parse(fixture("v10_trades_pause.html"));
        check("V10 variante : pertes " + p.get("day") + " / " + p.get("week"), num(p, "day") == -1234 && num(p, "week") == -87 && "−1 234 $".equals(p.get("dayText")));
        check("V10 variante : sans position ouverte", num(p, "pos") == 0 && num(p, "open") == 0 && !p.containsKey("dayLive"));
        check("V10 variante : pause et entité HTML", "spread trop large".equals(p.get("pause")) && "Broker & Co".equals(p.get("broker")));
        check("V10 : autre page refusée", V10.parse("<html><form class=\"connexion\"></form></html>") == null);
        check("V10 : tableau sans suivi du solde, pas de compte entier", !r.containsKey("acctDay") && !r.containsKey("basketDay") && !r.containsKey("acctTracked"));

        // Tableau qui suit le solde du compte (compte entier) : page rendue par le tableau.
        Map<String, Object> y = V10.parse(fixture("v10_trades_compte.html"));
        check("V10 + solde suivi : V10 inchangé " + y.get("day") + " / " + y.get("week"), num(y, "day") == 958 && num(y, "week") == 4251);
        check("V10 + solde suivi : compte entier " + y.get("acctDay") + " / " + y.get("acctWeek"), num(y, "acctDay") == 1180 && num(y, "acctWeek") == 4600);
        check("V10 + solde suivi : hors V10 (panier) " + y.get("basketDay") + " / " + y.get("basketWeek"), num(y, "basketDay") == 222 && num(y, "basketWeek") == 350);
        check("V10 + solde suivi : pas de note quand les chiffres sont là", Boolean.TRUE.equals(y.get("acctTracked")) && !y.containsKey("acctNote"));
        check("V10 + solde suivi : heartbeat toujours lu " + y.get("hbAge"), "il y a 5 min".equals(y.get("hbAge")) && num(y, "pos") == 2);
        // Suivi commencé dans la journée : tuiles « — », chiffres à partir de minuit (serveur).
        Map<String, Object> s0 = V10.parse(fixture("v10_trades_suivi.html"));
        check("V10 + suivi du jour : rien d'inventé, note lue " + s0.get("acctNote"),
                !s0.containsKey("acctDay") && !s0.containsKey("acctWeek") && !s0.containsKey("basketDay")
                        && Boolean.TRUE.equals(s0.get("acctTracked")) && "solde suivi depuis 09/10 18:00".equals(s0.get("acctNote"))
                        && num(s0, "day") == 958);

        check("V10 : nombres", V10.number("+1 205 $") == 1205 && V10.number("−42 $") == -42 && V10.number("0,31 %") == 0.31 && Double.isNaN(V10.number("—")));
        check("V10 : adresse Tailscale complétée", V10.normalize(" 100.101.102.103:8765 ").equals("http://100.101.102.103:8765"));
        check("V10 : adresse MagicDNS", V10.normalize("http://vps.tail1234.ts.net:8765/trades").equals("http://vps.tail1234.ts.net:8765"));
        check("V10 : https accepté partout", V10.normalize("https://tableau.exemple.fr").equals("https://tableau.exemple.fr"));
        boolean refused = false;
        try {
            V10.normalize("http://tableau.exemple.fr:8765");
        } catch (IllegalArgumentException e) {
            refused = true;
        }
        check("V10 : http public refusé", refused);
        check("V10 : plages privées", V10.privateHost("100.64.0.1") && V10.privateHost("100.127.255.255") && !V10.privateHost("100.128.0.1")
                && V10.privateHost("192.168.1.20") && !V10.privateHost("8.8.8.8"));
        Map<String, List<String>> headers = new HashMap<>();
        headers.put(null, Collections.singletonList("HTTP/1.1 302 FOUND"));
        headers.put("Set-Cookie", Arrays.asList("autre=1; Path=/", "session=eyJhYmMi.xyz; Expires=Sat, 04 Dec 2027 12:00:00 GMT; HttpOnly; Path=/; SameSite=Strict"));
        check("V10 : cookie de session", "session=eyJhYmMi.xyz".equals(V10.sessionCookie(headers)));

        // Météo : adresses du service (point décimal même en français) et libellés
        Locale previous = Locale.getDefault();
        Locale.setDefault(Locale.FRANCE);
        String forecast = Forecast.forecastUrl(45.758, 4.8351);
        Locale.setDefault(previous);
        check("Météo : adresse des prévisions",
                forecast.startsWith("https://api.open-meteo.com/v1/forecast?latitude=45.7580&longitude=4.8351&")
                        && forecast.contains("forecast_days=14") && forecast.contains("timezone=auto"));
        check("Météo : recherche encodée",
                Forecast.searchUrl(" Saint-Étienne ").endsWith("&name=Saint-%C3%89tienne")
                        && Forecast.searchUrl("Aix en Provence").endsWith("&name=Aix+en+Provence"));
        check("Météo : position arrondie à 0,01°", Forecast.coarse(45.76789) == 45.77 && Forecast.coarse(-4.8349) == -4.83);
        check("Météo : coordonnées", Forecast.validPlace(45.7, 4.8) && !Forecast.validPlace(91, 0)
                && !Forecast.validPlace(0, -181) && !Forecast.validPlace(Double.NaN, 0));
        check("Météo : libellés", "Pluie faible".equals(Forecast.label(61)) && "⛈️".equals(Forecast.emoji(95))
                && "Temps variable".equals(Forecast.label(42)));
        check("Météo : ligne du briefing " + Forecast.line("Lyon", 80, 3.6, 9.4, 70),
                "🌦️ Lyon : averses, 4° / 9°, risque de pluie 70 %".equals(Forecast.line("Lyon", 80, 3.6, 9.4, 70))
                        && "☀️ Météo : ciel dégagé, -2° / 6°".equals(Forecast.line("", 0, -2.4, 6, -1)));

        // Routine du matin : liens des podcasts et jours prévus
        check("Podcast : lien https accepté", Routine.httpsLink("https://open.spotify.com/show/2abc?si=x1"));
        check("Podcast : http, javascript, identifiants refusés",
                !Routine.httpsLink("http://open.spotify.com/show/2abc") && !Routine.httpsLink("javascript:alert(1)")
                        && !Routine.httpsLink("https://moi:mdp@exemple.fr/x") && !Routine.httpsLink("https://localhost/x")
                        && !Routine.httpsLink(null));
        check("Podcast : tous les jours sans jour choisi", Routine.scheduled(new int[0], 4));
        check("Podcast : en semaine, pas le dimanche",
                Routine.scheduled(new int[] {2, 3, 4, 5, 6}, 2) && !Routine.scheduled(new int[] {2, 3, 4, 5, 6}, 1));
        news();
        glance();
        morning();
        alarms();
    }

    /** Plusieurs réveils Yellow : le plus proche sonne ; répétition 1 à 60 min ; durée du minuteur. */
    static void alarms() {
        TimeZone saved = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"));
            long friday = 1796418000000L; // ven. 04/12/2026 22:00
            SimpleDateFormat f = new SimpleDateFormat("EEE dd/MM HH:mm", Locale.FRANCE);
            Alarms.Alarm week = new Alarms.Alarm(1, true, 6, 30, new int[] {2, 3, 4, 5, 6});
            Alarms.Alarm weekend = new Alarms.Alarm(2, true, 9, 0, new int[] {7, 1});
            Alarms.Alarm off = new Alarms.Alarm(3, false, 7, 0, new int[0]);
            long[] when = new long[1];
            int i = Alarms.next(new Alarms.Alarm[] {week, weekend, off}, friday, when);
            check("Réveils : vendredi soir, celui du week-end " + f.format(new Date(when[0])),
                    i == 1 && f.format(new Date(when[0])).equals("sam. 05/12 09:00"));
            long sunday = 1796583600000L; // dim. 06/12 20:00
            i = Alarms.next(new Alarms.Alarm[] {week, weekend, off}, sunday, when);
            check("Réveils : dimanche soir, celui de la semaine " + f.format(new Date(when[0])),
                    i == 0 && f.format(new Date(when[0])).equals("lun. 07/12 06:30"));
            check("Réveils : désactivés ou aucun, rien à programmer",
                    Alarms.next(new Alarms.Alarm[] {off}, friday, when) == -1 && when[0] == 0
                            && Alarms.next(new Alarms.Alarm[0], friday, when) == -1);
            Alarms.Alarm early = new Alarms.Alarm(4, true, 8, 0, new int[] {7});
            i = Alarms.next(new Alarms.Alarm[] {weekend, early}, friday, when);
            check("Réveils : le plus tôt le samedi", i == 1 && f.format(new Date(when[0])).equals("sam. 05/12 08:00"));
            // Sonnerie ignorée depuis l'annonce : un réveil répété sonne la fois suivante.
            long monday = 1796621400000L; // lun. 07/12 06:30
            Alarms.Alarm skipped = new Alarms.Alarm(1, true, 6, 30, new int[] {2, 3, 4, 5, 6}, monday);
            check("Réveils : lundi ignoré, mardi " + f.format(new Date(Alarms.when(skipped, sunday))),
                    f.format(new Date(Alarms.when(skipped, sunday))).equals("mar. 08/12 06:30")
                            && f.format(new Date(Alarms.when(week, sunday))).equals("lun. 07/12 06:30"));
            i = Alarms.next(new Alarms.Alarm[] {skipped, weekend}, sunday, when);
            check("Réveils : l'ignoré cède la place " + f.format(new Date(when[0])),
                    i == 0 && f.format(new Date(when[0])).equals("mar. 08/12 06:30"));
            long tuesday = 1796711400000L; // mar. 08/12 07:30, après la sonnerie suivante
            check("Réveils : sonnerie ignorée passée, plus d'effet",
                    f.format(new Date(Alarms.when(skipped, tuesday))).equals("mer. 09/12 06:30")
                            && Alarms.when(off, friday) == 0
                            && Alarms.SOON == 30 * 60000L);
        } finally {
            TimeZone.setDefault(saved);
        }
        check("Répétition : 1 à 60 minutes, sinon 9",
                Alarms.snooze(15) == 15 && Alarms.snooze(1) == 1 && Alarms.snooze(60) == 60
                        && Alarms.snooze(0) == 9 && Alarms.snooze(61) == 9 && Alarms.snooze(-5) == 9);
        check("Minuteur : durée lisible " + Alarms.duration(3900000) + " " + Alarms.duration(300000) + " " + Alarms.duration(8001),
                Alarms.duration(3900000).equals("1:05:00") && Alarms.duration(300000).equals("5:00")
                        && Alarms.duration(8001).equals("0:09") && Alarms.duration(0).equals("0:00")
                        && Alarms.duration(-50).equals("0:00"));
    }

    /** Lecture santé du matin : au réveil entre 3 h et 9 h, sinon 9 h, une fois par jour. */
    static void morning() {
        TimeZone saved = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"));
            long sun22 = 1796590800000L, mon0630 = 1796621400000L, mon09 = 1796630400000L;
            long mon07 = 1796623200000L, tue0630 = 1796707800000L;
            check("Matin : à l'heure du réveil", Scores.morningRead(sun22, mon0630, "") == mon0630);
            check("Matin : réveil après 9 h, lecture à 9 h", Scores.morningRead(sun22, 1796632200000L, "") == mon09);
            check("Matin : sans réveil, 9 h", Scores.morningRead(sun22, 0, "") == mon09);
            check("Matin : réveil de nuit (avant 3 h) ignoré",
                    Scores.morningRead(1796605200000L, 1796607000000L, "") == mon09);
            check("Matin : réveil passé, pas encore lu, 9 h", Scores.morningRead(mon07, tue0630, "") == mon09);
            check("Matin : déjà lu, réveil du lendemain", Scores.morningRead(mon07, tue0630, "20261207") == tue0630);
            check("Matin : après 9 h, lendemain 9 h sans réveil",
                    Scores.morningRead(mon09 + 60000L, 0, "") == mon09 + 24 * 3600 * 1000L);
        } finally {
            TimeZone.setDefault(saved);
        }
    }

    /** Widget : jour de bourse (UTC+2/+3), PNL total comme mt5Totals() de la page, formats. */
    static void glance() {
        double nan = Double.NaN;
        long fri = 1796414400L; // vendredi 4 décembre 2026, 22 h heure serveur MT5 (UTC+2 l'hiver)
        check("Widget : jour de bourse en heure serveur, UTC+2 l'hiver",
                Glance.tradingDay(fri).equals("2026-12-04")
                        && Glance.tradingDay(1796419800L).equals("2026-12-04")
                        && Glance.tradingDay(1796423400L).equals("2026-12-05"));
        check("Widget : jour de bourse UTC+3 l'été",
                Glance.tradingDay(1783110600L).equals("2026-07-03")
                        && Glance.tradingDay(1783114200L).equals("2026-07-04"));
        check("Widget : heure d'été américaine (8 mars 7 h UTC → 1er novembre 6 h UTC)",
                Glance.serverOffset(1772953140000L) == 2
                        && Glance.serverOffset(1772953200000L) == 3
                        && Glance.serverOffset(1793512740000L) == 3
                        && Glance.serverOffset(1793512800000L) == 2);
        Glance.Live l = Glance.live(247, 2, fri, "$", nan, 0, 0, "", false);
        check("Widget : positions en cours du tableau", l.open == 247 && l.pos == 2 && l.cur.equals("$") && l.t == fri);
        String lt = Glance.liveText(l).replaceAll("[\u00a0\u202f]", " ");
        check("Widget : positions en cours en dollars " + lt, lt.equals("+247,00 $"));
        l = Glance.live(-1247.4, 3, fri, "$", nan, 0, 0, "", false);
        lt = Glance.liveText(l).replaceAll("[\u00a0\u202f]", " ");
        check("Widget : perte latente sans centimes dès 1 000 " + lt, lt.equals("\u22121 247 $"));
        check("Widget : aucune position", Glance.liveText(Glance.live(0, 0, fri, "$", nan, 0, 0, "", false)).equals("aucune"));
        check("Widget : positions inconnues", Glance.liveText(Glance.live(nan, 0, 0, "", nan, 0, 0, "", false)).equals("\u2013"));
        l = Glance.live(247, 2, fri, "$", 30, 1, fri + 60, "USD", false);
        check("Widget : même compte, bilan le plus récent", l.open == 30 && l.pos == 1 && l.cur.equals("USD"));
        l = Glance.live(247, 2, fri + 60, "$", 30, 1, fri, "USD", false);
        check("Widget : même compte, tableau plus récent", l.open == 247 && l.t == fri + 60);
        l = Glance.live(247, 2, fri, "$", 30, 1, fri + 60, "USD", true);
        check("Widget : panier sur un autre compte, positions additionnées", l.open == 277 && l.pos == 3 && l.t == fri);
        l = Glance.live(nan, 0, 0, "", -12.5, 1, fri, "USD", false);
        check("Widget : YellowBrief seul", l.open == -12.5 && l.cur.equals("USD"));
        check("Widget : heure à la taille du widget " + Glance.clockSize(340, 160) + " / " + Glance.clockSize(250, 100) + " / " + Glance.clockSize(400, 400),
                Glance.clockSize(0, 0) == 56f
                        && Glance.clockSize(340, 160) > 55 && Glance.clockSize(340, 160) < 66
                        && Glance.clockSize(250, 100) == 28f
                        && Glance.clockSize(400, 400) == 72f);
        check("Widget : heure avec la ligne météo " + Glance.clockSize(340, 160, true) + " / " + Glance.clockSize(340, 130, true),
                Glance.clockSize(340, 160, true) == Glance.clockSize(340, 160)
                        && Glance.clockSize(340, 130, true) < Glance.clockSize(340, 130)
                        && Glance.clockSize(250, 100, true) == 28f
                        && Glance.clockSize(0, 0, true) == 52f);
        check("Widget : ligne météo « " + Glance.weatherLine("Lyon", 61, 4.4, 1.6, 9.2, 70) + " »",
                Glance.weatherLine("Lyon", 61, 4.4, 1.6, 9.2, 70).equals("🌦️ 4° · 2°/9° · 💧70 % · Lyon"));
        check("Widget : météo sans ville, température actuelle ni pluie « " + Glance.weatherLine("", 0, Double.NaN, -3.6, 2.2, 10) + " »",
                Glance.weatherLine("", 0, Double.NaN, -3.6, 2.2, 10).equals("☀️ −4°/2°")
                        && Glance.weatherLine(null, 3, -0.4, -1, 1, -1).equals("☁️ 0° · −1°/1°")
                        && Glance.weatherLine("Lyon", 3, 5, Double.NaN, 9, 50).isEmpty());
        check("Widget : ligne météo seulement s'il y a la hauteur",
                Glance.weatherFits(0) && Glance.weatherFits(160) && Glance.weatherFits(122) && !Glance.weatherFits(121) && !Glance.weatherFits(90));
        String m = Glance.money(200988, "$").replaceAll("[\u00a0\u202f]", " ");
        String n = Glance.signed(-12, "$").replaceAll("[\u00a0\u202f]", " ");
        check("Widget : montants à la française " + m + " / " + n,
                m.equals("200 988,00 $") && n.equals("\u221212,00 $") && Glance.signed(45.2, "").equals("+45,20"));
        check("Widget : bilan d'un autre jour daté",
                Glance.staleDay(fri, 1796630400000L).equals("ven.")
                        && Glance.staleDay(fri, fri * 1000L + 1800000L).isEmpty());
        String whole = Glance.balanceText(200988.4, "$").replaceAll("[\u00a0\u202f]", " ");
        check("Widget : solde sans centimes " + whole,
                whole.equals("200 988 $") && Glance.balanceText(512.5, "USD").equals("512,50 USD"));
        check("Widget : solde du bilan le plus récent, ou des deux comptes",
                Glance.balance(200988, fri, 10250.5, fri + 60, false) == 10250.5
                        && Glance.balance(200988, fri + 60, 10250.5, fri, false) == 200988
                        && Glance.balance(200988, fri, 10250.5, fri, true) == 211238.5
                        && Glance.balance(nan, 0, 10250.5, fri, false) == 10250.5
                        && Double.isNaN(Glance.balance(nan, 0, nan, 0, false)));
        check("Widget : score saisi à la main",
                Glance.score("84") == 84 && Glance.score(" 72/100") == 72 && Glance.score("") == -1
                        && Glance.score("140") == -1 && Glance.score(null) == -1);
        TimeZone saved = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"));
            check("Widget : prochaine alarme " + Glance.alarm(1796621400000L),
                    Glance.alarm(1796621400000L).equals("lun. 06:30") && Glance.alarm(0).isEmpty());
            check("Widget : positions en cours datées après 20 min " + Glance.liveLabel(fri, fri * 1000L + 1800000L),
                    Glance.liveLabel(fri, fri * 1000L + 300000L).equals("En cours")
                            && Glance.liveLabel(fri, fri * 1000L + 1800000L).equals("En cours 21:00")
                            && Glance.liveLabel(fri, 1796630400000L).equals("En cours ven."));
        } finally {
            TimeZone.setDefault(saved);
        }
    }

    /** Réveil Yellow : flux de podcast, annuaire Apple Podcasts, heure du prochain réveil. */
    static void news() {
        String rss = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<rss version=\"2.0\"><channel>"
                + "<title><![CDATA[Le journal Europe 1]]></title><image><title>Logo</title></image>"
                + "<item><title>Le journal de 6h</title><pubDate>Fri, 4 Dec 2026 06:10:00 +0100</pubDate>"
                + "<enclosure type=\"audio/mpeg\" length=\"1\" url=\"https://cdn.exemple.fr/j6.mp3?a=1&amp;b=2\"/></item>"
                + "<item><title><![CDATA[Le journal de 8h : l'essentiel]]></title>"
                + "<pubDate>Fri, 04 Dec 2026 08:12:00 +0100</pubDate>"
                + "<enclosure url='https://cdn.exemple.fr/j8.mp3' length='2' type='audio/mpeg' /></item>"
                + "<item><title>Vidéo</title><pubDate>Fri, 04 Dec 2026 09:00:00 +0100</pubDate>"
                + "<enclosure url=\"https://cdn.exemple.fr/v.mp4\" type=\"video/mp4\"/></item>"
                + "<item><title>Sans fichier</title><pubDate>Fri, 04 Dec 2026 10:00:00 +0100</pubDate></item>"
                + "<item><title>Le journal de 7h &amp; la météo</title><pubDate>Fri, 04 Dec 2026 07:11:00 GMT</pubDate>"
                + "<enclosure url=\"javascript:alert(1)\" type=\"audio/mpeg\"/></item>"
                + "</channel></rss>";
        News.Episode e = News.latest(rss);
        check("Actualités : épisode le plus récent avec fichier audio " + (e == null ? null : e.title + " " + e.url),
                e != null && e.url.equals("https://cdn.exemple.fr/j8.mp3") && e.title.equals("Le journal de 8h : l'essentiel")
                        && e.show.equals("Le journal Europe 1") && e.date == 1796368320000L);
        String noDates = "<rss><channel><title>Radio &#233;t&#xE9;</title>"
                + "<item><title>Premier</title><enclosure url=\"https://a.fr/1.mp3\"/></item>"
                + "<item><title>Second</title><enclosure url=\"https://a.fr/2.mp3\"/></item></channel></rss>";
        News.Episode first = News.latest(noDates);
        check("Actualités : sans date, le premier du flux ; entités décodées",
                first != null && first.url.equals("https://a.fr/1.mp3") && first.show.equals("Radio été"));
        check("Actualités : page HTML ou flux sans audio refusés",
                News.latest("<html><body>Spotify</body></html>") == null
                        && News.latest("<rss><channel><item><title>x</title></item></channel></rss>") == null
                        && News.latest(null) == null);
        check("Actualités : lien Apple Podcasts",
                "1234567890".equals(News.appleId("https://podcasts.apple.com/fr/podcast/le-journal-europe-1/id1234567890?i=1000"))
                        && "".equals(News.appleId("https://open.spotify.com/show/2abc"))
                        && "".equals(News.appleId("https://podcasts.apple.com.evil.fr/id1234567")));
        check("Actualités : recherche encodée " + News.searchUrl("Europe 1 journal"),
                News.searchUrl(" Europe 1 journal&x ").equals(
                        "https://itunes.apple.com/search?media=podcast&entity=podcast&country=FR&limit=12&term=Europe+1+journal%26x"));
        check("Actualités : flux audio direct",
                News.audioType("audio/mpeg") && News.audioType("Audio/AAC; charset=x")
                        && News.audioType("application/vnd.apple.mpegurl") && !News.audioType("text/xml")
                        && !News.audioType(null));
        check("Actualités : liens refusés",
                !News.webLink("javascript:alert(1)") && !News.webLink("file:///sdcard/x.mp3")
                        && !News.webLink("https://moi:mdp@exemple.fr/f") && !News.webLink("https://localhost/f")
                        && News.webLink("http://radio.exemple.fr/direct.mp3"));
        check("Actualités : dates RSS",
                News.date("Fri, 4 Dec 2026 06:10:00 +0100") == 1796361000000L
                        && News.date("Sat, 05 Dec 2026 07:00:00 GMT") == 1796454000000L
                        && News.date("hier") == 0 && News.date("") == 0);

        // Prochain réveil (heure de Paris) : vendredi 4 décembre 2026, 22 h
        TimeZone saved = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"));
        try {
            SimpleDateFormat f = new SimpleDateFormat("EEE dd/MM HH:mm", Locale.FRANCE);
            long friday = 1796418000000L; // ven. 04/12 22:00
            int[] week = {2, 3, 4, 5, 6};
            String once = f.format(new Date(News.nextWake(friday, 6, 30, new int[0])));
            String weekday = f.format(new Date(News.nextWake(friday, 6, 30, week)));
            String sameDay = f.format(new Date(News.nextWake(friday, 23, 15, new int[0])));
            String weekend = f.format(new Date(News.nextWake(friday, 9, 0, new int[] {7, 1})));
            check("Réveil : unique, en semaine, le soir même, week-end " + once + " / " + weekday + " / " + sameDay + " / " + weekend,
                    once.equals("sam. 05/12 06:30") && weekday.equals("lun. 07/12 06:30")
                            && sameDay.equals("ven. 04/12 23:15") && weekend.equals("sam. 05/12 09:00"));
            long exact = News.nextWake(1796448600000L, 6, 30, new int[0]); // sam. 05/12 06:30 pile
            check("Réveil : l’heure exacte passée vise le lendemain " + f.format(new Date(exact)),
                    f.format(new Date(exact)).equals("dim. 06/12 06:30"));
            long march = News.nextWake(1806181200000L, 6, 30, new int[0]); // sam. 27/03/2027 22 h, la nuit du passage à l'heure d'été
            check("Réveil : passage à l’heure d’été " + f.format(new Date(march)), march == 1806208200000L);
        } finally {
            TimeZone.setDefault(saved);
        }
    }
}
