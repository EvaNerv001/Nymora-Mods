package br.com.nymora.events;

import java.util.*;

/** Authoritative, Minecraft-independent duel. 0 = player; 1 = NPC. */
final class TabernaRules {
    enum Card {
        ESCUDO("Escudo","Protege contra 2 pontos da próxima bebida."),
        ORACULO("Oráculo","Revela em segredo a intensidade de uma taça escolhida."),
        BRISA("Brisa","Reduz sua embriaguez em 2 pontos."),
        TROCA("Troca","Embaralha o conteúdo das taças restantes."),
        MALDICAO("Maldição","Acrescenta 1 ponto à próxima bebida do adversário."),
        TRAPACA("Trapaça","Esvazia uma taça sem beber; deve restar pelo menos uma."),
        BENCAO("Bênção Demoníaca","Dobra a dose da próxima taça bebida, por qualquer um. Acumula."),
        BEIJO("Beijo Amargo","Passa 3 pontos da sua embriaguez para a Demônia."),
        CALMA("Calma","Tira 4 da sua embriaguez, mas seu limite cai 1."),
        ESTIMULANTE("Estimulante","Seu limite de embriaguez sobe 2 (até 14).");
        final String label, description;
        Card(String label,String description){this.label=label;this.description=description;}
        boolean targeted(){return this==ORACULO||this==TRAPACA;}
    }
    enum Difficulty { FACIL, NORMAL, DIFICIL }
    /** House rules the Demônia imposes every few drinks; each lasts until she changes it again. */
    enum Rule {
        NENHUMA("Sem regra","Regras normais."),
        BRINDE_DUPLO("Brinde Duplo","Toda taça é bebida pelos dois."),
        DOSE_FORTE("Dose Forte","Toda taça vale 1 a mais."),
        MESA_LIMPA("Mesa Limpa","Ninguém compra nem usa cartas."),
        CADA_UM("Cada Um o Seu","Ninguém oferece taça: quem escolhe, bebe."),
        AREIA_RAPIDA("Areia Rápida","A ampulheta corre o dobro.");
        final String label,description;
        Rule(String label,String description){this.label=label;this.description=description;}
    }
    /** {@code echo} is what the other side takes too under Brinde Duplo (0 otherwise). */
    record Drink(int actor,int cup,int target,int raw,int increase,boolean shielded,boolean cursed,int echo,int affected,int fx){}
    /**
     * Extension point for the duel challenges (DuelDirector). The rules stay authoritative: a hook
     * only reshapes what the rules already do (dose, who takes it, offers, cards, extra drinks).
     */
    interface Hook {
        Hook NONE=new Hook(){};
        default int raw(int actor,int cup,int target,int raw){return raw;}
        default int affected(int actor,int target){return target;}
        default boolean offer(int side){return true;}
        default boolean cards(int side){return true;}
        /** True when the side that just drank must drink once more before the turn passes. */
        default boolean again(int side){return false;}
    }
    /** Hidden per-cup effects placed by challenges; they travel with the cup when cups move. */
    static final int FX_NONE=0,FX_GHOST=1,FX_WATER=2,FX_FIRE=3,FX_ANTIDOTE=4,FX_POISON=5,FX_SPIKE=6;
    final int[] cupFx=new int[3],fxValue=new int[3];
    Hook hook=Hook.NONE;
    record Decision(int cup,int target){}
    static final int LIMIT=10,CUPS=3,MAX_CARDS=4,HAND=3,RULE_EVERY=3,MAX_LIMIT=14,MIN_LIMIT=7;
    /** Best of five: whoever loses ROUNDS_TO_LOSE rounds loses the match. */
    static final int ROUNDS_TO_LOSE=3;
    /** Rounds each side has lost (0 = player, 1 = Demônia). */
    final int[] roundsLost=new int[2];
    /** Each side's limit: start at LIMIT, moved by Calma and Estimulante. */
    final int[] limit={LIMIT,LIMIT};
    /** Pending Bênção doublings for the next cup drunk. */
    int blessing;
    Rule rule=Rule.NENHUMA;
    /** Drinks served this duel; the rule changes every RULE_EVERY. Set when it just changed. */
    int served,ruleChanges,ties;boolean ruleChanged;
    final Random random;
    final Difficulty difficulty;
    final int[] cups=new int[CUPS],score=new int[2],drinks=new int[2],intensity=new int[2];
    final boolean[] shield=new boolean[2],curse=new boolean[2],drew=new boolean[2],played=new boolean[2];
    final int[] cardsRemaining={MAX_CARDS,MAX_CARDS},reveal={-1,-1};
    /** The card about to be used: the player picks it from the hand; the Demônia holds only this one. */
    final Card[] card=new Card[2];
    /** Cards the player keeps on the table (up to HAND); the Demônia never holds more than one. */
    final List<Card> hand=new ArrayList<>();
    private final List<List<Card>> decks=List.of(new ArrayList<>(),new ArrayList<>());
    private Drink pending;
    boolean npcTurn;
    int round;
    TabernaRules(Random random){this(random,Difficulty.NORMAL);}
    TabernaRules(Random random,Difficulty difficulty){this.random=random;this.difficulty=difficulty;refill();}
    int actor(){return npcTurn?1:0;}
    private boolean valid(int side){return side==actor()&&pending==null&&winner()==-1;}
    private boolean live(int index){return index>=0&&index<CUPS&&cups[index]>0;}
    int cupsLeft(){return (int)Arrays.stream(cups).filter(v->v>0).count();}
    private void refill(){
        for(int i=0;i<CUPS;i++){cups[i]=1+random.nextInt(4);cupFx[i]=FX_NONE;fxValue[i]=0;}
        Arrays.fill(reveal,-1);round++;
    }
    /**
     * Secretly permutes the drinks among the occupied slots after the public presentation.
     * The values and their distribution are unchanged; only which slot holds which drink.
     */
    void shuffleCups(){
        if(pending!=null)return;
        int[] slots=java.util.stream.IntStream.range(0,CUPS).filter(this::live).toArray();
        for(int i=slots.length-1;i>0;i--){
            int j=random.nextInt(i+1);swapContents(slots[i],slots[j]);
        }
        Arrays.fill(reveal,-1);
    }
    private void swapContents(int a,int b){
        int v=cups[a];cups[a]=cups[b];cups[b]=v;
        v=cupFx[a];cupFx[a]=cupFx[b];cupFx[b]=v;
        v=fxValue[a];fxValue[a]=fxValue[b];fxValue[b]=v;
    }
    /** A visible swap of two cups: contents, hidden effects and known reveals follow the cups. */
    boolean swap(int a,int b){
        if(pending!=null||a==b||a<0||b<0||a>=CUPS||b>=CUPS)return false;
        swapContents(a,b);
        for(int s=0;s<2;s++){if(reveal[s]==a)reveal[s]=b;else if(reveal[s]==b)reveal[s]=a;}
        return true;
    }
    /** The doses as they appear on the table: a ghost cup shows its illusion. */
    int[] shownDoses(){int[] out=cups.clone();for(int i=0;i<CUPS;i++)if(cups[i]>0&&cupFx[i]==FX_GHOST)out[i]=fxValue[i];return out;}
    /** Direct change to a meter (challenge drinks, pacts, accusations). Never negative, never absurd. */
    void addScore(int side,int amount){if(pending==null)score[side]=Math.max(0,Math.min(99,score[side]+amount));}
    /** Adds a card to the player's hand if there is room. */
    boolean giveCard(Card c){if(hand.size()>=HAND)return false;hand.add(c);return true;}
    boolean refillIfNeeded(){
        if(pending!=null||winner()!=-1||cupsLeft()!=0)return false;
        refill();return true;
    }
    Card draw(int side){
        // Only the player uses cards; the Demônia plays with the cups alone.
        if(side!=0||rule==Rule.MESA_LIMPA||!hook.cards(side))return null;
        if(!valid(side)||played[side]||drew[side]||cardsRemaining[side]==0)return null;
        if(side==0?hand.size()>=HAND:card[side]!=null)return null;
        List<Card> deck=decks.get(side);
        if(deck.isEmpty()){deck.addAll(List.of(Card.values()));Collections.shuffle(deck,random);}
        cardsRemaining[side]--;drew[side]=true;
        Card drawn=deck.removeLast();
        if(side==0)hand.add(drawn);
        return card[side]=drawn;
    }
    boolean play(int side){
        if(!valid(side)||played[side]||card[side]==null||card[side].targeted()||rule==Rule.MESA_LIMPA||!hook.cards(side))return false;
        switch(card[side]){
            case BENCAO -> {if(blessing>=3)return false;blessing++;}
            case BEIJO -> {if(score[side]==0)return false;int moved=Math.min(3,score[side]);score[side]-=moved;score[1-side]+=moved;}
            case CALMA -> {if(score[side]==0||limit[side]<=MIN_LIMIT)return false;score[side]=Math.max(0,score[side]-4);limit[side]--;}
            case ESTIMULANTE -> {if(limit[side]>=MAX_LIMIT)return false;limit[side]=Math.min(MAX_LIMIT,limit[side]+2);}
            case ESCUDO -> {if(shield[side])return false;shield[side]=true;}
            case BRISA -> {if(score[side]==0)return false;score[side]=Math.max(0,score[side]-2);}
            case MALDICAO -> {if(curse[1-side])return false;curse[1-side]=true;}
            case TROCA -> {
                if(cupsLeft()<2)return false;
                int[] slots=java.util.stream.IntStream.range(0,CUPS).filter(this::live).toArray();
                for(int i=slots.length-1;i>0;i--){int j=random.nextInt(i+1);swapContents(slots[i],slots[j]);}
                Arrays.fill(reveal,-1);
            }
            default -> {return false;}
        }
        used(side);return true;
    }
    int peek(int side,int index){
        if(!valid(side)||played[side]||card[side]!=Card.ORACULO||!live(index)||rule==Rule.MESA_LIMPA||!hook.cards(side))return -1;
        reveal[side]=index;used(side);return cups[index];
    }
    boolean discard(int side,int index){
        if(!valid(side)||played[side]||card[side]!=Card.TRAPACA||!live(index)||cupsLeft()<2||rule==Rule.MESA_LIMPA||!hook.cards(side))return false;
        cups[index]=0;forget(index);used(side);return true;
    }
    /** Picks which held card the player is about to use (index into the hand). */
    boolean choose(int side,int index){
        if(side!=0||!valid(side)||played[side]||index<0||index>=hand.size())return false;
        card[0]=hand.get(index);return true;
    }
    private void used(int side){
        played[side]=true;
        if(side==0)hand.remove(card[0]);
        card[side]=null;
    }
    private void forget(int index){for(int a=0;a<2;a++)if(reveal[a]==index)reveal[a]=-1;}
    /** Reserve immediately, but count only at the actual sip animation frame. */
    Drink reserveDrink(int side,int index,int target){
        if(!valid(side)||!live(index)||target<0||target>1)return null;
        if((rule==Rule.CADA_UM||!hook.offer(side))&&target!=side)return null;
        int fx=cupFx[index];
        int base=switch(fx){case FX_WATER->0;case FX_FIRE->cups[index]*2;case FX_SPIKE,FX_POISON->cups[index]+2;case FX_ANTIDOTE->0;default->cups[index];};
        // Bênção doubles per stack; scores are not capped, so a big final dose can overshoot.
        int raw=Math.max(0,Math.min(40,hook.raw(side,index,target,(base+(rule==Rule.DOSE_FORTE?1:0))<<Math.min(3,blessing))));
        blessing=0;cups[index]=0;cupFx[index]=FX_NONE;forget(index);
        int affected=hook.affected(side,target);affected=affected==1?1:0;
        int other=1-affected;
        int echo=rule==Rule.BRINDE_DUPLO?Math.max(0,raw+(curse[other]?1:0)-(shield[other]?2:0)):0;
        return pending=new Drink(side,index,target,raw,impact(affected,raw),shield[affected],curse[affected],echo,affected,fx);
    }
    Drink finishDrink(){
        if(pending==null)return null;
        Drink d=pending;pending=null;
        int target=d.affected();
        shield[target]=false;curse[target]=false;
        drinks[d.target()]++;intensity[target]+=d.raw();score[target]+=d.increase();
        if(d.fx()==FX_ANTIDOTE)score[target]=Math.max(0,score[target]-2);
        if(d.fx()==FX_POISON)curse[target]=true;
        if(d.echo()>0||rule==Rule.BRINDE_DUPLO){
            int o=1-target;shield[o]=false;curse[o]=false;drinks[o]++;intensity[o]+=d.raw();score[o]+=d.echo();
        }
        // Taking a low-intensity drink yourself rewards a card charge (both players).
        if(d.actor()==target&&d.raw()<=2)cardsRemaining[target]=Math.min(MAX_CARDS,cardsRemaining[target]+1);
        // Dose Dupla and similar: the same side drinks again before the turn passes.
        if(!hook.again(d.actor()))npcTurn=!npcTurn;
        drew[actor()]=played[actor()]=false;
        ruleChanged=false;served++;
        return d;
    }
    /** The strongest dose still on the table (the worst cup to drink), or -1. */
    int worstCup(){int best=-1;for(int i=0;i<CUPS;i++)if(cups[i]>0&&(best<0||cups[i]>cups[best]))best=i;return best;}
    private int impact(int target,int raw){return Math.max(0,raw+(curse[target]?1:0)-(shield[target]?2:0));}
    /** The Demônia picks a different house rule (or lifts the current one). */
    void changeRule(){
        Rule[] all=Rule.values();Rule next;
        do next=all[random.nextInt(all.length)];while(next==rule);
        rule=next;ruleChanges++;ruleChanged=true;
        if(rule==Rule.MESA_LIMPA&&card[0]!=null)card[0]=null;
    }
    /** How far the side that broke its limit went past it (0 if nobody did). */
    int overshoot(){int w=winner();return w<0?0:score[w]-limit[w];}
    /**
     * Both over their limits at once (only possible under Brinde Duplo): the duel starts over with
     * clean meters and full cups. Cards in hand, limits and the current rule are kept.
     */
    boolean tieIfBoth(){
        if(pending!=null||score[0]<limit[0]||score[1]<limit[1])return false;
        score[0]=score[1]=0;ties++;
        Arrays.fill(shield,false);Arrays.fill(curse,false);blessing=0;
        refill();return true;
    }
    /**
     * Closes the round the side {@link #winner()} just lost. Returns true when that was its last
     * round (the match is over; meters stay as they are for the final screen). Otherwise the meters,
     * limits and table effects start fresh, the cups are refilled and the loser opens the next round.
     * Cards in hand and the cards left to draw carry over.
     */
    boolean closeRound(){
        int loser=winner();
        if(loser<0||pending!=null)return false;
        roundsLost[loser]=Math.min(ROUNDS_TO_LOSE,roundsLost[loser]+1);
        if(roundsLost[loser]>=ROUNDS_TO_LOSE)return true;
        score[0]=score[1]=0;limit[0]=limit[1]=LIMIT;
        Arrays.fill(shield,false);Arrays.fill(curse,false);Arrays.fill(drew,false);Arrays.fill(played,false);
        blessing=0;card[0]=card[1]=null;rule=Rule.NENHUMA;
        npcTurn=loser==1;
        refill();
        return false;
    }
    /** The side that lost the match (three rounds), or -1 while it goes on. */
    int matchLoser(){return roundsLost[0]>=ROUNDS_TO_LOSE?0:roundsLost[1]>=ROUNDS_TO_LOSE?1:-1;}
    /** Index of the side that reached its limit (that side loses), or -1. */
    int winner(){return score[0]>=limit[0]?0:score[1]>=limit[1]?1:-1;}
    /** NPC policy sees only occupied slots, public meters and its own oracle revelation. */
    int npcCup(){
        int[] available=java.util.stream.IntStream.range(0,CUPS).filter(this::live).toArray();
        return available.length==0?-1:available[random.nextInt(available.length)];
    }
    boolean npcShouldPlay(){
        if(!valid(1)||card[1]==null)return false;
        return switch(card[1]){
            case ESCUDO -> !shield[1]&&(difficulty!=Difficulty.DIFICIL||score[1]>=3||curse[1]);
            case BRISA -> score[1]>=(difficulty==Difficulty.FACIL?1:2);
            case MALDICAO -> !curse[0];
            case TROCA -> cupsLeft()>1&&(reveal[0]>=0||round>=2||difficulty==Difficulty.FACIL);
            case ORACULO -> reveal[1]<0;
            case TRAPACA -> cupsLeft()>1&&(shield[0]||score[1]>score[0]||difficulty==Difficulty.FACIL);
            default -> false;
        };
    }
    Decision npcDecision(){
        Decision d=decide();
        // Under a crossing effect she offers what she would drink, and drinks what she would offer.
        if(d!=null&&hook.affected(1,0)==1&&hook.offer(1)&&rule!=Rule.CADA_UM)return new Decision(d.cup(),1-d.target());
        return d;
    }
    private Decision decide(){
        if(!valid(1)||cupsLeft()==0)return null;
        int chosen=npcCup();
        int known=reveal[1];
        if(difficulty!=Difficulty.FACIL&&live(known)){
            int knownValue=cups[known]; // sole intensity the NPC is permitted to know
            int selfImpact=Math.max(0,knownValue+(curse[1]?1:0)-(shield[1]?2:0));
            int rivalImpact=Math.max(0,knownValue+(curse[0]?1:0)-(shield[0]?2:0));
            if(rule==Rule.CADA_UM||!hook.offer(1))return new Decision(knownValue<=2?known:chosen,1);
            if(score[0]+rivalImpact>=limit[0])return new Decision(known,0);
            if(knownValue<=2&&selfImpact<=1&&score[1]+selfImpact<limit[1]&&cardsRemaining[1]<MAX_CARDS)
                return new Decision(known,1);
            if(knownValue>=3)return new Decision(known,0);
            if(cupsLeft()>1&&chosen==known){for(int i=0;i<CUPS;i++)if(i!=known&&live(i)){chosen=i;break;}}
        }
        int selfChance=switch(difficulty){case FACIL->40;case NORMAL->23;case DIFICIL->12;};
        if(shield[1])selfChance+=20;
        if(shield[0])selfChance+=12;
        if(cardsRemaining[1]==0)selfChance+=10;
        if(score[1]>=limit[1]-4||curse[1])selfChance=0;
        if(rule==Rule.CADA_UM||!hook.offer(1))return new Decision(chosen,1);
        return new Decision(chosen,random.nextInt(100)<selfChance?1:0);
    }
}
