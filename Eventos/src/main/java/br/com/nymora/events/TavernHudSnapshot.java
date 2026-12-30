package br.com.nymora.events;

/** Public duel status, never the secret cup values or the NPC's hidden card. */
public record TavernHudSnapshot(boolean active,int playerScore,int npcScore,int playerDrinks,int npcDrinks,
                                int charges,int card,int flags,int cups,int selected,int oracleIndex,int oracleValue,int phase,int difficulty) {
    public static final int BUSY=0,PLAYER=1,NPC=2,TARGET=3,SELECTED=4;
    public static final int PLAYER_SHIELD=1,NPC_SHIELD=2,PLAYER_CURSE=4,NPC_CURSE=8;
    public static final int WIDTH=300,HEIGHT=80;
    public static final String[] CARD_NAMES={"Escudo","Oráculo","Brisa","Troca","Maldição","Trapaça"};
    public static final String[] CARD_IDS={"escudo","oraculo","brisa","troca","maldicao","trapaca"};
    public static final String[] CARD_HINTS={"Protege -2 no próximo gole","Revela uma taça","Reduz sua embriaguez em 2","Embaralha taças cheias","+1 no próximo gole do rival","Descarta uma taça sem beber"};
    public TavernHudSnapshot {
        playerScore=clamp(playerScore,0,10);npcScore=clamp(npcScore,0,10);
        playerDrinks=clamp(playerDrinks,0,999);npcDrinks=clamp(npcDrinks,0,999);
        charges=clamp(charges,0,4);card=clamp(card,-1,5);flags&=15;cups&=7;
        selected=clamp(selected,-1,2);oracleIndex=clamp(oracleIndex,-1,2);
        oracleValue=oracleIndex<0?0:clamp(oracleValue,1,4);
        phase=clamp(phase,0,4);difficulty=clamp(difficulty,0,2);
    }
    private static int clamp(int n,int low,int high){return Math.max(low,Math.min(high,n));}
    public static TavernHudSnapshot closed(){return new TavernHudSnapshot(false,0,0,0,0,0,-1,0,0,-1,-1,0,0,0);}
    static TavernHudSnapshot fromRules(TabernaRules r,int selected,boolean busy,boolean targeting){
        int phase=busy?BUSY:r.npcTurn?NPC:targeting?TARGET:selected>=0?SELECTED:PLAYER;
        int mask=0;for(int i=0;i<TabernaRules.CUPS;i++)if(r.cups[i]>0)mask|=1<<i;
        int flags=(r.shield[0]?1:0)|(r.shield[1]?2:0)|(r.curse[0]?4:0)|(r.curse[1]?8:0);
        int known=r.reveal[0];
        return new TavernHudSnapshot(true,r.score[0],r.score[1],r.drinks[0],r.drinks[1],r.cardsRemaining[0],r.card[0]==null?-1:r.card[0].ordinal(),flags,mask,selected,known,known>=0?r.cups[known]:0,phase,r.difficulty.ordinal());
    }
    public String turn(){return switch(phase){case PLAYER,SELECTED,TARGET->"Sua vez";case NPC->"Vez da Demônia";default->"Aguarde...";};}
    public String hint(){return switch(phase){case TARGET->"Escolha uma taça | Carta cancela";case SELECTED->"Clique: beber | Demônia: oferecer";case PLAYER->"Clique nas taças ou no baralho";case NPC->"O rival está decidindo";default->"Movimento em andamento";};}
    public static float scale(int width,int height){return Math.max(0,Math.min(1f,Math.min(Math.min((width-12f)/WIDTH,(width*.42f)/WIDTH),(height*.30f)/HEIGHT)));}
}
