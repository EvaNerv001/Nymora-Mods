package br.com.nymora.events;

/** Public duel status, never the secret cup values or the NPC's hidden card. */
public record TavernHudSnapshot(boolean active,int playerScore,int npcScore,int playerDrinks,int npcDrinks,
                                int charges,int card,int flags,int cups,int selected,int oracleIndex,int oracleValue,int phase,int difficulty,int hand,long deadline,int playerLimit,int npcLimit,int rule,String challenge,int rounds) {
    public static final String[] RULE_NAMES={"","Brinde Duplo","Dose Forte","Mesa Limpa","Cada Um o Seu","Areia Rápida"};
    public static final String[] RULE_HINTS={"","Os dois bebem cada taça","Toda taça vale +1","Sem cartas","Quem escolhe, bebe","Ampulheta em dobro"};
    /** Turn length under a house rule (Areia Rápida halves it). */
    public static int turnTicks(int rule){return rule==5?TURN_TICKS/2:TURN_TICKS;}
    public TavernHudSnapshot(boolean active,int playerScore,int npcScore,int playerDrinks,int npcDrinks,int charges,int card,int flags,int cups,int selected,int oracleIndex,int oracleValue,int phase,int difficulty,int hand,long deadline){
        this(active,playerScore,npcScore,playerDrinks,npcDrinks,charges,card,flags,cups,selected,oracleIndex,oracleValue,phase,difficulty,hand,deadline,10,10,0,"",0);
    }
    public TavernHudSnapshot(boolean active,int playerScore,int npcScore,int playerDrinks,int npcDrinks,int charges,int card,int flags,int cups,int selected,int oracleIndex,int oracleValue,int phase,int difficulty,int hand,long deadline,int playerLimit,int npcLimit,int rule){
        this(active,playerScore,npcScore,playerDrinks,npcDrinks,charges,card,flags,cups,selected,oracleIndex,oracleValue,phase,difficulty,hand,deadline,playerLimit,npcLimit,rule,"",0);
    }
    public TavernHudSnapshot(boolean active,int playerScore,int npcScore,int playerDrinks,int npcDrinks,int charges,int card,int flags,int cups,int selected,int oracleIndex,int oracleValue,int phase,int difficulty,int hand,long deadline,int playerLimit,int npcLimit,int rule,String challenge){
        this(active,playerScore,npcScore,playerDrinks,npcDrinks,charges,card,flags,cups,selected,oracleIndex,oracleValue,phase,difficulty,hand,deadline,playerLimit,npcLimit,rule,challenge,0);
    }
    /** Rounds needed to win the match (best of five). */
    public static final int ROUNDS=3;
    /** Rounds won so far (the other side's lost rounds), 0..3. */
    public int playerRounds(){return rounds&3;}
    public int npcRounds(){return (rounds>>2)&3;}
    /** Time a player has to choose on each turn; the hourglass shows it running out. */
    public static final int TURN_TICKS=20*20;
    public TavernHudSnapshot(boolean active,int playerScore,int npcScore,int playerDrinks,int npcDrinks,int charges,int card,int flags,int cups,int selected,int oracleIndex,int oracleValue,int phase,int difficulty,int hand){
        this(active,playerScore,npcScore,playerDrinks,npcDrinks,charges,card,flags,cups,selected,oracleIndex,oracleValue,phase,difficulty,hand,0,10,10,0,"",0);
    }
    public static final int BUSY=0,PLAYER=1,NPC=2,TARGET=3,SELECTED=4,SHUFFLE=5;
    public static final int PLAYER_SHIELD=1,NPC_SHIELD=2,PLAYER_CURSE=4,NPC_CURSE=8;
    public static final int WIDTH=300,HEIGHT=80;
    public static final String[] CARD_NAMES={"Escudo","Oráculo","Brisa","Troca","Maldição","Trapaça","Bênção Demoníaca","Beijo Amargo","Calma","Estimulante"};
    public static final String[] CARD_IDS={"escudo","oraculo","brisa","troca","maldicao","trapaca","bencao","beijo","calma","estimulante"};
    public static final String[] CARD_HINTS={"Protege -2 no próximo gole","Revela uma taça","Reduz sua embriaguez em 2","Embaralha taças cheias","+1 no próximo gole do rival","Descarta uma taça sem beber","Dobra a próxima taça","Passa 3 da sua embriaguez pra ela","-4 embriaguez, limite -1","Seu limite +2"};
    public TavernHudSnapshot {
        playerScore=clamp(playerScore,0,99);npcScore=clamp(npcScore,0,99);
        playerLimit=clamp(playerLimit,1,20);npcLimit=clamp(npcLimit,1,20);rule=clamp(rule,0,RULE_NAMES.length-1);
        playerDrinks=clamp(playerDrinks,0,999);npcDrinks=clamp(npcDrinks,0,999);
        charges=clamp(charges,0,4);card=clamp(card,-1,CARD_NAMES.length-1);flags&=15;cups&=7;
        selected=clamp(selected,-1,2);oracleIndex=clamp(oracleIndex,-1,2);
        oracleValue=oracleIndex<0?0:clamp(oracleValue,1,4);
        phase=clamp(phase,0,5);difficulty=clamp(difficulty,0,2);hand&=0xFFF;deadline=Math.max(0,deadline);
        rounds&=15;
        challenge=challenge==null?"":challenge.length()>90?challenge.substring(0,90):challenge;
    }
    /** Card held in table slot 0..2 (Card ordinal), or -1 when that slot is empty. */
    public int handCard(int slot){int n=(hand>>(slot*4))&15;return slot<0||slot>2||n==0||n>CARD_NAMES.length?-1:n-1;}
    public int handSize(){int n=0;for(int k=0;k<3;k++)if(handCard(k)>=0)n++;return n;}
    private static int handBits(TabernaRules r){
        int bits=0;for(int k=0;k<Math.min(3,r.hand.size());k++)bits|=(r.hand.get(k).ordinal()+1)<<(k*4);return bits;
    }
    private static int clamp(int n,int low,int high){return Math.max(low,Math.min(high,n));}
    public static TavernHudSnapshot closed(){return new TavernHudSnapshot(false,0,0,0,0,0,-1,0,0,-1,-1,0,0,0,0);}
    static TavernHudSnapshot fromRules(TabernaRules r,int selected,boolean busy,boolean targeting){return fromRules(r,selected,busy,targeting,false);}
    static TavernHudSnapshot fromRules(TabernaRules r,int selected,boolean busy,boolean targeting,boolean presenting){return fromRules(r,selected,busy,targeting,presenting,0);}
    static TavernHudSnapshot fromRules(TabernaRules r,int selected,boolean busy,boolean targeting,boolean presenting,long deadline){return fromRules(r,selected,busy,targeting,presenting,deadline,"");}
    static TavernHudSnapshot fromRules(TabernaRules r,int selected,boolean busy,boolean targeting,boolean presenting,long deadline,String challenge){
        int phase=presenting?SHUFFLE:busy?BUSY:r.npcTurn?NPC:targeting?TARGET:selected>=0?SELECTED:PLAYER;
        int mask=0;for(int i=0;i<TabernaRules.CUPS;i++)if(r.cups[i]>0)mask|=1<<i;
        int flags=(r.shield[0]?1:0)|(r.shield[1]?2:0)|(r.curse[0]?4:0)|(r.curse[1]?8:0);
        int known=r.reveal[0];
        return new TavernHudSnapshot(true,r.score[0],r.score[1],r.drinks[0],r.drinks[1],r.cardsRemaining[0],r.card[0]==null?-1:r.card[0].ordinal(),flags,mask,selected,known,known>=0?r.cups[known]:0,phase,r.difficulty.ordinal(),handBits(r),deadline,r.limit[0],r.limit[1],r.rule.ordinal(),challenge,Math.min(3,r.roundsLost[1])|Math.min(3,r.roundsLost[0])<<2);
    }
    public String turn(){return switch(phase){case PLAYER,SELECTED,TARGET->"Sua vez";case NPC->"Vez da Demônia";case SHUFFLE->"Embaralhando";default->"Aguarde...";};}
    public String hint(){return switch(phase){case TARGET->"Escolha uma taça | Carta cancela";case SELECTED->"Clique: beber | Demônia: oferecer";case PLAYER->"Clique nas taças ou no baralho";case NPC->"O rival está decidindo";case SHUFFLE->"Memorize as doses";default->"Movimento em andamento";};}
    public static float scale(int width,int height){return Math.max(0,Math.min(1f,Math.min(Math.min((width-12f)/WIDTH,(width*.42f)/WIDTH),(height*.30f)/HEIGHT)));}
}
