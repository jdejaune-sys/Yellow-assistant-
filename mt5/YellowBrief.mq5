#property strict
#property version "1.00"
// Publie un bilan en lecture seule vers les MetaQuotes ID configurés dans MT5.
input int IntervalleMinutes=60;
bool Publier()
{
   if(!TerminalInfoInteger(TERMINAL_CONNECTED) || !TerminalInfoInteger(TERMINAL_NOTIFICATIONS_ENABLED))
      return false;
   datetime fin=TimeTradeServer();
   MqlDateTime jour={};
   if(!TimeToStruct(fin,jour)) return false;
   jour.hour=0; jour.min=0; jour.sec=0;
   if(!HistorySelect(StructToTime(jour),fin)) return false;
   double realise=0;
   for(int i=0;i<HistoryDealsTotal();i++)
   {
      ulong deal=HistoryDealGetTicket(i);
      if(deal==0) return false;
      long type=HistoryDealGetInteger(deal,DEAL_TYPE);
      if(type!=DEAL_TYPE_BUY && type!=DEAL_TYPE_SELL) continue;
      realise+=HistoryDealGetDouble(deal,DEAL_PROFIT)+HistoryDealGetDouble(deal,DEAL_SWAP)
               +HistoryDealGetDouble(deal,DEAL_COMMISSION)+HistoryDealGetDouble(deal,DEAL_FEE);
   }
   string bilan=StringFormat("YAB1|%s|%.2f|%.2f|%.2f|%d",AccountInfoString(ACCOUNT_CURRENCY),
                AccountInfoDouble(ACCOUNT_BALANCE),realise,AccountInfoDouble(ACCOUNT_PROFIT),PositionsTotal());
   if(!SendNotification(bilan)){Print("YellowBrief : notification impossible, erreur ",GetLastError());return false;}
   return true;
}
int OnInit(){if(IntervalleMinutes<1 || IntervalleMinutes>1440) return INIT_PARAMETERS_INCORRECT;
   if(!EventSetTimer(IntervalleMinutes*60)) return INIT_FAILED;
   Publier();return INIT_SUCCEEDED;}
void OnTimer(){Publier();}
void OnDeinit(const int raison){EventKillTimer();}
