#property strict
#property version     "2.00"
#property description "Yellow Assistant : bilan du compte envoyé automatiquement et chiffré vers le téléphone."
#property description "Lecture seule : aucun ordre n'est passé, aucun identifiant n'est transmis."

// Installation :
// 1. Outils > Options > Expert Advisors : cocher « Autoriser WebRequest pour les URL listées »
//    et ajouter https://ntfy.sh
// 2. Glisser YellowBrief sur un seul graphique du compte à suivre.
// 3. Coller dans CodeJumelage le code affiché par Yellow (Comptes > MT5).

input string CodeJumelage      = "";    // Code de jumelage (Yellow > Comptes > MT5)
input int    IntervalleMinutes = 30;    // Fréquence d'envoi (minutes)
input bool   NotificationMT5   = false; // Envoyer aussi le bilan YAB1 en notification MetaQuotes

const string RELAIS = "https://ntfy.sh/";
uchar  g_enc[];
uchar  g_mac[];
string g_sujet = "";
ulong  g_compteur = 0;
datetime g_dernier = 0;

// ---- Primitives -------------------------------------------------------------------------

bool Sha256(const uchar &donnees[], uchar &resultat[])
{
   uchar vide[];
   return CryptEncode(CRYPT_HASH_SHA256, donnees, vide, resultat) == 32;
}

void Ajouter(uchar &dest[], const uchar &src[])
{
   int n = ArraySize(dest);
   ArrayResize(dest, n + ArraySize(src));
   for(int i = 0; i < ArraySize(src); i++)
      dest[n + i] = src[i];
}

void Texte(const string s, uchar &dest[])
{
   ArrayResize(dest, 0);
   uchar tmp[];
   int n = StringToCharArray(s, tmp, 0, WHOLE_ARRAY, CP_UTF8);
   if(n > 0)
      ArrayResize(tmp, n - 1); // sans le zéro final
   Ajouter(dest, tmp);
}

string Hex(const uchar &a[])
{
   string s = "";
   for(int i = 0; i < ArraySize(a); i++)
      s += StringFormat("%02x", a[i]);
   return s;
}

// HMAC-SHA256 (RFC 2104) construit à partir de SHA-256.
bool Hmac(const uchar &cle[], const uchar &message[], uchar &resultat[])
{
   uchar k[64];
   ArrayInitialize(k, 0);
   for(int i = 0; i < ArraySize(cle) && i < 64; i++)
      k[i] = cle[i];
   uchar interne[];
   ArrayResize(interne, 64);
   for(int i = 0; i < 64; i++)
      interne[i] = (uchar)(k[i] ^ 0x36);
   Ajouter(interne, message);
   uchar hi[];
   if(!Sha256(interne, hi))
      return false;
   uchar externe[];
   ArrayResize(externe, 64);
   for(int i = 0; i < 64; i++)
      externe[i] = (uchar)(k[i] ^ 0x5c);
   Ajouter(externe, hi);
   return Sha256(externe, resultat);
}

// AES-256 en mode compteur : bloc i = AES(clé, nonce[0..11] || i sur 4 octets big-endian).
bool Ctr(const uchar &cle[], const uchar &nonce[], const uchar &clair[], uchar &chiffre[])
{
   int n = ArraySize(clair);
   ArrayResize(chiffre, n);
   uchar bloc[16];
   uchar flux[];
   for(int b = 0; b * 16 < n; b++)
   {
      for(int i = 0; i < 12; i++)
         bloc[i] = nonce[i];
      bloc[12] = (uchar)((b >> 24) & 0xFF);
      bloc[13] = (uchar)((b >> 16) & 0xFF);
      bloc[14] = (uchar)((b >> 8) & 0xFF);
      bloc[15] = (uchar)(b & 0xFF);
      if(CryptEncode(CRYPT_AES256, bloc, cle, flux) != 16)
         return false;
      for(int i = 0; i < 16 && b * 16 + i < n; i++)
         chiffre[b * 16 + i] = (uchar)(clair[b * 16 + i] ^ flux[i]);
   }
   return true;
}

// Vérifie que les primitives de ce terminal correspondent aux standards attendus par Yellow.
bool AutoTest()
{
   uchar abc[];
   Texte("abc", abc);
   uchar h[];
   if(!Sha256(abc, h) || Hex(h) != "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
      return false;
   uchar cle[32];
   for(int i = 0; i < 32; i++)
      cle[i] = (uchar)i;
   uchar bloc[16];
   for(int i = 0; i < 16; i++)
      bloc[i] = (uchar)(i * 17); // 00112233445566778899aabbccddeeff
   uchar sortie[];
   if(CryptEncode(CRYPT_AES256, bloc, cle, sortie) != 16)
      return false;
   return Hex(sortie) == "8ea2b7ca516745bfeafc49904b496089"; // FIPS-197, annexe C.3
}

// Code de jumelage (base 32, 20 octets) → secret.
bool Base32(const string code, uchar &secret[])
{
   string alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
   string s = code;
   StringToUpper(s);
   ArrayResize(secret, 0);
   uint tampon = 0;
   int bits = 0;
   for(int i = 0; i < StringLen(s); i++)
   {
      ushort c = StringGetCharacter(s, i);
      if(c == '-' || c == ' ')
         continue;
      int v = StringFind(alphabet, ShortToString(c));
      if(v < 0)
         return false;
      tampon = (tampon << 5) | (uint)v;
      bits += 5;
      if(bits >= 8)
      {
         bits -= 8;
         int n = ArraySize(secret);
         ArrayResize(secret, n + 1);
         secret[n] = (uchar)((tampon >> bits) & 0xFF);
      }
   }
   return ArraySize(secret) == 20;
}

bool Deriver(const string etiquette, const uchar &secret[], uchar &cle[])
{
   uchar d[];
   Texte(etiquette, d);
   Ajouter(d, secret);
   return Sha256(d, cle);
}

// ---- Bilan ------------------------------------------------------------------------------

string Nettoyer(string s)
{
   StringReplace(s, "\\", " ");
   StringReplace(s, "\"", "'");
   return s;
}

bool ResultatDuJour(double &realise)
{
   realise = 0;
   datetime fin = TimeTradeServer();
   MqlDateTime jour = {};
   if(!TimeToStruct(fin, jour))
      return false;
   jour.hour = 0;
   jour.min = 0;
   jour.sec = 0;
   if(!HistorySelect(StructToTime(jour), fin))
      return false;
   for(int i = 0; i < HistoryDealsTotal(); i++)
   {
      ulong deal = HistoryDealGetTicket(i);
      if(deal == 0)
         return false;
      long type = HistoryDealGetInteger(deal, DEAL_TYPE);
      if(type != DEAL_TYPE_BUY && type != DEAL_TYPE_SELL)
         continue;
      realise += HistoryDealGetDouble(deal, DEAL_PROFIT) + HistoryDealGetDouble(deal, DEAL_SWAP)
                 + HistoryDealGetDouble(deal, DEAL_COMMISSION) + HistoryDealGetDouble(deal, DEAL_FEE);
   }
   return true;
}

bool Publier()
{
   if(!TerminalInfoInteger(TERMINAL_CONNECTED))
      return false;
   double realise;
   if(!ResultatDuJour(realise))
      return false;
   string devise = AccountInfoString(ACCOUNT_CURRENCY);
   string json = "{\"v\":2,\"t\":" + IntegerToString((long)TimeGMT())
                 + ",\"cur\":\"" + Nettoyer(devise) + "\""
                 + ",\"bal\":" + DoubleToString(AccountInfoDouble(ACCOUNT_BALANCE), 2)
                 + ",\"eq\":" + DoubleToString(AccountInfoDouble(ACCOUNT_EQUITY), 2)
                 + ",\"day\":" + DoubleToString(realise, 2)
                 + ",\"open\":" + DoubleToString(AccountInfoDouble(ACCOUNT_PROFIT), 2)
                 + ",\"pos\":" + IntegerToString(PositionsTotal())
                 + ",\"broker\":\"" + Nettoyer(AccountInfoString(ACCOUNT_COMPANY)) + "\"}";

   // Nonce unique : heure, microsecondes, compteur ; les 4 derniers octets servent de compteur CTR.
   uchar nonce[16];
   ArrayInitialize(nonce, 0);
   ulong t = (ulong)TimeGMT();
   ulong us = GetMicrosecondCount();
   g_compteur++;
   for(int i = 0; i < 4; i++)
   {
      nonce[i] = (uchar)((t >> (8 * (3 - i))) & 0xFF);
      nonce[4 + i] = (uchar)((us >> (8 * (3 - i))) & 0xFF);
   }
   nonce[8] = (uchar)((g_compteur >> 8) & 0xFF);
   nonce[9] = (uchar)(g_compteur & 0xFF);
   nonce[10] = (uchar)(MathRand() & 0xFF);
   nonce[11] = (uchar)(MathRand() & 0xFF);

   uchar clair[], chiffre[], aMac[], mac[];
   Texte(json, clair);
   if(!Ctr(g_enc, nonce, clair, chiffre))
      return false;
   Texte("YB2", aMac);
   Ajouter(aMac, nonce);
   Ajouter(aMac, chiffre);
   if(!Hmac(g_mac, aMac, mac))
      return false;
   string message = "YB2:" + Hex(nonce) + ":" + Hex(chiffre) + ":" + Hex(mac);

   uchar octets[];
   Texte(message, octets);
   char corps[];
   ArrayResize(corps, ArraySize(octets));
   for(int i = 0; i < ArraySize(octets); i++)
      corps[i] = (char)octets[i];
   char reponse[];
   string entetes;
   ResetLastError();
   int code = WebRequest("POST", RELAIS + g_sujet, "Content-Type: text/plain\r\n", 10000, corps, reponse, entetes);
   if(code == -1)
   {
      int err = GetLastError();
      if(err == 4014)
         Print("YellowBrief : ajoute https://ntfy.sh dans Outils > Options > Expert Advisors (WebRequest).");
      else
         Print("YellowBrief : envoi impossible, erreur ", err);
      return false;
   }
   if(code != 200)
   {
      Print("YellowBrief : le relais a répondu ", code);
      return false;
   }
   g_dernier = TimeLocal();

   if(NotificationMT5 && TerminalInfoInteger(TERMINAL_NOTIFICATIONS_ENABLED))
   {
      string bilan = StringFormat("YAB1|%s|%.2f|%.2f|%.2f|%d", devise, AccountInfoDouble(ACCOUNT_BALANCE),
                                  realise, AccountInfoDouble(ACCOUNT_PROFIT), PositionsTotal());
      SendNotification(bilan);
   }
   return true;
}

// ---- Cycle de vie -----------------------------------------------------------------------

int OnInit()
{
   if(IntervalleMinutes < 5 || IntervalleMinutes > 1440)
   {
      Print("YellowBrief : choisis un intervalle entre 5 et 1440 minutes.");
      return INIT_PARAMETERS_INCORRECT;
   }
   if(!AutoTest())
   {
      Print("YellowBrief : chiffrement de ce terminal incompatible, envoi désactivé.");
      return INIT_FAILED;
   }
   uchar secret[];
   if(!Base32(CodeJumelage, secret))
   {
      Print("YellowBrief : code de jumelage invalide. Recopie celui affiché dans Yellow > Comptes > MT5.");
      return INIT_PARAMETERS_INCORRECT;
   }
   uchar s[];
   if(!Deriver("yellow-enc", secret, g_enc) || !Deriver("yellow-mac", secret, g_mac) || !Deriver("yellow-topic", secret, s))
      return INIT_FAILED;
   g_sujet = "yellow-" + StringSubstr(Hex(s), 0, 32);
   MathSrand((uint)GetTickCount());
   if(!EventSetTimer(IntervalleMinutes * 60))
      return INIT_FAILED;
   if(Publier())
      Print("YellowBrief : bilan envoyé à Yellow.");
   return INIT_SUCCEEDED;
}

void OnTimer()
{
   Publier();
}

// Après une opération, un nouveau bilan part au plus toutes les 5 minutes.
void OnTrade()
{
   if(TimeLocal() - g_dernier >= 300)
      Publier();
}

void OnDeinit(const int raison)
{
   EventKillTimer();
}
